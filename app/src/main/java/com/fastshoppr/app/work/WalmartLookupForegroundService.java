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

import android.app.Notification;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import androidx.annotation.Nullable;
import com.fastshoppr.app.R;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.model.OrganizingCounts;
import com.fastshoppr.app.domain.model.OrganizingProgress;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.AisleLookupRepository;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.time.Clock;
import dagger.hilt.android.AndroidEntryPoint;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.inject.Inject;

@AndroidEntryPoint
public class WalmartLookupForegroundService extends Service {

  @Inject ListItemRepository itemRepository;
  @Inject StoreRepository storeRepository;
  @Inject AisleLookupRepository lookupRepository;
  @Inject NotificationHelper notificationHelper;
  @Inject OrganizingProgressStore progressStore;
  @Inject ExecutorService executor;
  @Inject Clock clock;

  private final AtomicBoolean cancelled = new AtomicBoolean(false);
  private final AtomicBoolean stopped = new AtomicBoolean(false);
  private volatile String currentListId;

  @Override
  public int onStartCommand(Intent intent, int flags, int startId) {
    if (intent != null && OrganizingContracts.ACTION_CANCEL_ALL.equals(intent.getAction())) {
      // Delete-all-data cancels every run and must not post a completion notification afterwards.
      progressStore.setSuppressCompletion(true);
      cancelled.set(true);
      stopForeground(STOP_FOREGROUND_REMOVE);
      stopSelf();
      return START_NOT_STICKY;
    }
    if (intent != null && OrganizingContracts.ACTION_CANCEL.equals(intent.getAction())) {
      String listId = intent.getStringExtra(OrganizingContracts.EXTRA_LIST_ID);
      if (listId != null && listId.equals(currentListId)) {
        cancelled.set(true);
      }
      stopForeground(STOP_FOREGROUND_REMOVE);
      stopSelf();
      return START_NOT_STICKY;
    }

    String listId =
        intent == null ? null : intent.getStringExtra(OrganizingContracts.EXTRA_LIST_ID);
    if (listId == null) {
      stopSelf();
      return START_NOT_STICKY;
    }
    currentListId = listId;
    cancelled.set(false);
    progressStore.setSuppressCompletion(false);

    Notification notification =
        notificationHelper.buildProgress(
            listId, getString(R.string.notification_organizing_walmart_title), 0, 0, true, true);
    try {
      startForeground(notificationHelper.notificationId(listId), notification);
    } catch (RuntimeException error) {
      // cannot start foreground service (restrictions); leave items queued
      progressStore.update(
          new OrganizingProgress(
              listId, 0, 0, getString(R.string.lookup_walmart_queued_foreground), false, true));
      stopSelf();
      return START_NOT_STICKY;
    }

    executor.execute(() -> run(listId));
    return START_NOT_STICKY;
  }

  private void run(String listId) {
    boolean wasCancelled = false;
    boolean blocked = false;
    try {
      List<ListItem> all = itemRepository.getByList(listId);
      List<ListItem> walmart = new ArrayList<>();
      Map<String, Store> storesById = new HashMap<>();
      for (ListItem item : all) {
        if (item == null || item.isDeleted()) {
          continue;
        }
        if (LookupSource.MANUAL.equals(item.getLookupSource())) {
          continue;
        }
        LookupStatus s = item.getLookupStatus();
        if (s != LookupStatus.QUEUED
            && s != LookupStatus.PENDING
            && s != LookupStatus.IN_PROGRESS) {
          continue;
        }
        Store store = resolveStore(item.getStoreId(), storesById);
        if (store != null && store.getBrand() == StoreBrand.WALMART) {
          walmart.add(item);
        }
      }

      int total = walmart.size();
      int done = 0;
      if (total == 0) {
        finish(listId);
        return;
      }

      for (ListItem item : walmart) {
        if (cancelled.get() || stopped.get()) {
          wasCancelled = true;
          break;
        }
        ListItem cur = null;
        try {
          cur = itemRepository.getById(item.getId());
        } catch (RuntimeException ignored) {
          // Current state is rechecked from the repository before each lookup.
        }
        if (cur == null || cur.isDeleted() || LookupSource.MANUAL.equals(cur.getLookupSource())) {
          done++;
          continue;
        }
        if (cur.getLookupStatus() != LookupStatus.IN_PROGRESS) {
          try {
            ListItem ip =
                com.fastshoppr.app.domain.model.ListItem.builderFrom(cur)
                    .lookupStatus(LookupStatus.IN_PROGRESS)
                    .lookupError(null)
                    .updatedAt(clock.nowMillis())
                    .build();
            itemRepository.update(ip);
          } catch (RuntimeException ignored) {
            // Item changed or was deleted; leave current state intact.
          }
        }
        updateProgress(listId, done, total);
        try {
          AisleLookupRepository.LookupOutcome outcome =
              lookupRepository.lookupItem(item.getId(), false);
          if (outcome != null && outcome.blocked) {
            // Stop on blocked; remaining items stay queued/pending for later user action.
            blocked = true;
            wasCancelled = cancelled.get();
            break;
          }
        } catch (RuntimeException error) {
          OrganizingRetryCleanup.markLookupFailed(itemRepository, item.getId(), clock);
        }
        done++;
        updateProgress(listId, done, total);
      }

      if (cancelled.get() || wasCancelled) {
        handleCancelled(listId);
      } else if (blocked) {
        handleBlocked(listId, done, total);
      } else {
        finish(listId);
      }
    } catch (RuntimeException error) {
      notificationHelper.cancel(listId);
      progressStore.clear(listId);
    } finally {
      stopForeground(STOP_FOREGROUND_REMOVE);
      stopSelf();
    }
  }

  private boolean suppressCompletion(String listId) {
    if (!progressStore.shouldSuppressCompletion()) {
      return false;
    }
    notificationHelper.cancel(listId);
    progressStore.clear(listId);
    return true;
  }

  private void handleCancelled(String listId) {
    if (suppressCompletion(listId)) {
      return;
    }
    try {
      long now = clock.nowMillis();
      List<ListItem> latest = itemRepository.getByList(listId);
      for (ListItem item : latest) {
        if (item == null || item.isDeleted()) {
          continue;
        }
        if (LookupSource.MANUAL.equals(item.getLookupSource())) {
          continue;
        }
        LookupStatus s = item.getLookupStatus();
        if (s == LookupStatus.IN_PROGRESS || s == LookupStatus.QUEUED) {
          try {
            ListItem updated =
                com.fastshoppr.app.domain.model.ListItem.builderFrom(item)
                    .lookupStatus(LookupStatus.PENDING)
                    .updatedAt(now)
                    .build();
            itemRepository.update(updated);
          } catch (RuntimeException ignored) {
            // Best effort; one bad row must not block cancellation of the rest.
          }
        }
      }
      List<ListItem> after = itemRepository.getByList(listId);
      OrganizingCounts counts = OrganizingCounts.from(after);
      String summary = notificationHelper.formatCounts(counts);
      notificationHelper.notifyCompletion(listId, summary);
      progressStore.update(
          new OrganizingProgress(listId, after.size(), after.size(), summary, false, false));
      progressStore.clear(listId);
    } catch (RuntimeException error) {
      notificationHelper.cancel(listId);
      progressStore.clear(listId);
    }
  }

  private void handleBlocked(String listId, int done, int total) {
    if (suppressCompletion(listId)) {
      return;
    }
    String title = getString(R.string.notification_organizing_blocked_title);
    String body = getString(R.string.lookup_run_blocked_guidance);
    notificationHelper.notifyTerminal(listId, title, body);
    progressStore.update(new OrganizingProgress(listId, done, total, body, false, false));
  }

  private void updateProgress(String listId, int done, int total) {
    String status =
        getString(R.string.notification_organizing_progress, Math.max(0, done), Math.max(1, total));
    progressStore.update(new OrganizingProgress(listId, done, total, status, true, false));
    try {
      startForeground(
          notificationHelper.notificationId(listId),
          notificationHelper.buildProgress(
              listId,
              getString(R.string.notification_organizing_walmart_title),
              done,
              total,
              false,
              true));
    } catch (RuntimeException ignored) {
      // Foreground update is best effort; the in-process progress still advances.
    }
  }

  private void finish(String listId) {
    if (suppressCompletion(listId)) {
      return;
    }
    try {
      List<ListItem> latest = itemRepository.getByList(listId);
      OrganizingCounts counts = OrganizingCounts.from(latest);
      String summary = notificationHelper.formatCounts(counts);
      notificationHelper.notifyCompletion(listId, summary);
      progressStore.update(
          new OrganizingProgress(listId, latest.size(), latest.size(), summary, false, false));
      progressStore.clear(listId);
    } catch (RuntimeException error) {
      notificationHelper.cancel(listId);
      progressStore.clear(listId);
    }
  }

  private Store resolveStore(String storeId, Map<String, Store> cache) {
    if (storeId == null) {
      return null;
    }
    if (cache.containsKey(storeId)) {
      return cache.get(storeId);
    }
    Store store = null;
    try {
      store = storeRepository.getById(storeId);
    } catch (RuntimeException ignored) {
      // Missing store row is treated as non-Walmart; no lookup is changed by this best effort read.
    }
    cache.put(storeId, store);
    return store;
  }

  @Override
  public void onDestroy() {
    stopped.set(true);
    super.onDestroy();
  }

  @Nullable
  @Override
  public IBinder onBind(Intent intent) {
    return null;
  }
}
