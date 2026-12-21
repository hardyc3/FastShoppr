/*
 * FastShoppr
 *
 * Copyright (c) 2026 Hardy Cherry. All rights reserved.
 *
 * This source code is made available for viewing only.
 * No permission is granted to use, copy, modify, merge, publish,
 * distribute, sublicense, sell, or create derivative works from this
 * software, in whole or in part, for any purpose.
 */
package com.fastshoppr.app.work;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.core.content.ContextCompat;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.model.OrganizingProgress;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.observation.Observable;
import com.fastshoppr.app.domain.port.OrganizingRuntime;
import com.fastshoppr.app.domain.port.OrganizingWorkCanceller;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.time.Clock;
import dagger.hilt.android.qualifiers.ApplicationContext;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import javax.inject.Provider;
import javax.inject.Singleton;

@Singleton
public final class OrganizingScheduler implements OrganizingWorkCanceller, OrganizingRuntime {

  private final Context context;
  private final ListItemRepository itemRepository;
  private final Provider<ShoppingListRepository> listRepositoryProvider;
  private final StoreRepository storeRepository;
  private final Clock clock;
  private final ExecutorService executor;
  private final NotificationHelper notificationHelper;
  private final OrganizingProgressStore progressStore;

  @Inject
  public OrganizingScheduler(
      @ApplicationContext Context context,
      ListItemRepository itemRepository,
      Provider<ShoppingListRepository> listRepositoryProvider,
      StoreRepository storeRepository,
      Clock clock,
      ExecutorService executor,
      NotificationHelper notificationHelper,
      OrganizingProgressStore progressStore) {
    this.context = context;
    this.itemRepository = itemRepository;
    this.listRepositoryProvider = listRepositoryProvider;
    this.storeRepository = storeRepository;
    this.clock = clock;
    this.executor = executor;
    this.notificationHelper = notificationHelper;
    this.progressStore = progressStore;
  }

  @Override
  public void scheduleAfterSave(String listId) {
    enqueue(listId, false, ExistingWorkPolicy.KEEP);
  }

  @Override
  public void organizeNow(String listId) {
    enqueue(listId, false, ExistingWorkPolicy.REPLACE);
  }

  @Override
  public void retryFailed(String listId) {
    executor.execute(() -> retryFailedInBackground(listId));
  }

  private void retryFailedInBackground(String listId) {
    long now = clock.nowMillis();
    itemRepository.setLookupStatuses(
        listId,
        List.of(LookupStatus.ERROR, LookupStatus.NOT_FOUND, LookupStatus.NEEDS_REVIEW),
        LookupStatus.QUEUED,
        now);
    enqueue(listId, false, ExistingWorkPolicy.REPLACE);
  }

  private void enqueue(String listId, boolean forceRefresh, ExistingWorkPolicy policy) {
    if (listId == null) {
      return;
    }
    executor.execute(() -> enqueueInBackground(listId, forceRefresh, policy));
  }

  private void enqueueInBackground(String listId, boolean forceRefresh, ExistingWorkPolicy policy) {
    long now = clock.nowMillis();
    // reset interrupted in-progress items so process death doesn't lose them
    itemRepository.setLookupStatuses(
        listId, List.of(LookupStatus.IN_PROGRESS), LookupStatus.QUEUED, now);
    itemRepository.setLookupStatuses(
        listId, List.of(LookupStatus.PENDING), LookupStatus.QUEUED, now);

    Constraints constraints =
        new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    Data data =
        new Data.Builder()
            .putString(OrganizingContracts.KEY_LIST_ID, listId)
            .putBoolean(OrganizingContracts.KEY_FORCE_REFRESH, forceRefresh)
            .build();
    OneTimeWorkRequest request =
        new OneTimeWorkRequest.Builder(OrganizeListWorker.class)
            .setInputData(data)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(OrganizingContracts.organizeWorkName(listId))
            .build();
    WorkManager.getInstance(context)
        .enqueueUniqueWork(OrganizingContracts.organizeWorkName(listId), policy, request);
  }

  @Override
  public void cancel(String listId) {
    if (listId == null) {
      return;
    }
    WorkManager.getInstance(context).cancelUniqueWork(OrganizingContracts.organizeWorkName(listId));
    // stop foreground service if running for this list
    Intent stop = new Intent(context, WalmartLookupForegroundService.class);
    stop.setAction(OrganizingContracts.ACTION_CANCEL);
    stop.putExtra(OrganizingContracts.EXTRA_LIST_ID, listId);
    context.stopService(stop);
    notificationHelper.cancel(listId);
    progressStore.clear(listId);
    // Keep completed results; return remaining in-flight items to pending for a later run.
    executor.execute(() -> restorePendingItems(listId));
  }

  private void restorePendingItems(String listId) {
    try {
      long now = clock.nowMillis();
      itemRepository.setLookupStatuses(
          listId,
          List.of(LookupStatus.IN_PROGRESS, LookupStatus.QUEUED),
          LookupStatus.PENDING,
          now);
    } catch (Exception ignored) {
    }
  }

  @Override
  public boolean canPostNotifications() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
      return true;
    }
    return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        == PackageManager.PERMISSION_GRANTED;
  }

  @Override
  public Observable<OrganizingProgress> observeProgress(String listId) {
    return progressStore.observe(listId);
  }

  @Override
  public void resumeQueuedWalmartLookups() {
    executor.execute(this::resumeQueuedWalmartLookupsInBackground);
  }

  private void resumeQueuedWalmartLookupsInBackground() {
    try {
      for (ShoppingList list : listRepositoryProvider.get().getActive()) {
        if (list == null || list.getId() == null) {
          continue;
        }
        if (hasQueuedWalmartItems(list.getId())) {
          startWalmartService(list.getId());
        }
      }
    } catch (Exception ignored) {
      // Resume is best effort; the lookup screen still offers a manual retry.
    }
  }

  private boolean hasQueuedWalmartItems(String listId) {
    for (ListItem item :
        itemRepository.getByListAndLookupStatuses(listId, List.of(LookupStatus.QUEUED))) {
      try {
        Store store = item.getStoreId() == null ? null : storeRepository.getById(item.getStoreId());
        if (store != null && store.getBrand() == StoreBrand.WALMART) {
          return true;
        }
      } catch (Exception ignored) {
        // Missing store: leave the item untouched.
      }
    }
    return false;
  }

  private void startWalmartService(String listId) {
    try {
      Intent service = new Intent(context, WalmartLookupForegroundService.class);
      service.putExtra(OrganizingContracts.EXTRA_LIST_ID, listId);
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(service);
      } else {
        context.startService(service);
      }
    } catch (Exception ignored) {
      // If the platform blocks the start, the lookup screen still reports queued items.
    }
  }
}
