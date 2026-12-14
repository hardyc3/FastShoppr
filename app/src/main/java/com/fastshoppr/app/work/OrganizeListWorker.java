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
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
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
import java.util.ArrayList;
import java.util.List;

public class OrganizeListWorker extends Worker {

  public OrganizeListWorker(@NonNull Context context, @NonNull WorkerParameters params) {
    super(context, params);
  }

  @NonNull
  @Override
  public Result doWork() {
    String listId = getInputData().getString(OrganizingContracts.KEY_LIST_ID);
    if (listId == null || listId.isBlank()) {
      return Result.failure();
    }
    OrganizingWorkerDeps.Deps deps = OrganizingWorkerDeps.get(getApplicationContext());
    ListItemRepository itemRepo = deps.listItemRepository();
    StoreRepository storeRepo = deps.storeRepository();
    AisleLookupRepository lookupRepo = deps.aisleLookupRepository();
    Clock clock = deps.clock();
    NotificationHelper notifications = deps.notificationHelper();
    OrganizingProgressStore progressStore = deps.progressStore();

    if (!OrganizingRetryPolicy.shouldRetry(getRunAttemptCount())) {
      // Bound retries so a persistent failure cannot keep an ongoing notification forever.
      OrganizingRetryCleanup.resetUnfinishedItems(itemRepo, listId, clock);
      String title =
          getApplicationContext().getString(R.string.notification_organizing_failed_title);
      String body = getApplicationContext().getString(R.string.lookup_retry_exhausted);
      notifications.notifyTerminal(listId, title, body);
      progressStore.update(new OrganizingProgress(listId, 0, 0, body, false, false));
      return Result.failure();
    }

    try {
      List<ListItem> all = itemRepo.getByList(listId);
      List<ListItem> eligible = new ArrayList<>();
      for (ListItem item : all) {
        if (item == null || item.isDeleted()) continue;
        if (item.getLookupSource() == LookupSource.MANUAL) continue; // never overwrite manual
        LookupStatus s = item.getLookupStatus();
        if (s == LookupStatus.QUEUED
            || s == LookupStatus.PENDING
            || s == LookupStatus.IN_PROGRESS) {
          eligible.add(item);
        }
      }

      if (eligible.isEmpty()) {
        List<ListItem> latest = itemRepo.getByList(listId);
        OrganizingCounts counts = OrganizingCounts.from(latest);
        notifications.notifyCompletion(listId, notifications.formatCounts(counts));
        progressStore.clear(listId);
        return Result.success();
      }

      // Mark queued items as queued (idempotent) already done by scheduler; mark in-progress
      // handled per item
      List<ListItem> walmartItems = new ArrayList<>();
      List<ListItem> nonWalmartItems = new ArrayList<>();
      for (ListItem item : eligible) {
        Store store = null;
        try {
          if (item.getStoreId() != null) store = storeRepo.getById(item.getStoreId());
        } catch (Exception ignored) {
        }
        if (store != null && store.getBrand() == StoreBrand.WALMART) {
          walmartItems.add(item);
        } else {
          // HTTP brands (Smiths) and manual-only stores go through the lookup repository.
          nonWalmartItems.add(item);
        }
      }

      int total = eligible.size();
      int done = 0;
      progressStore.update(
          new OrganizingProgress(
              listId,
              done,
              total,
              getApplicationContext().getString(R.string.lookup_run_started),
              true,
              false));
      notifications.notifyProgress(
          listId,
          getApplicationContext().getString(R.string.notification_organizing_title),
          done,
          total,
          false);

      // Process HTTP items first (can run in WorkManager); Smiths uses the shared repository path.
      boolean blocked = false;
      for (ListItem item : nonWalmartItems) {
        try {
          ListItem cur = itemRepo.getById(item.getId());
          if (cur == null || cur.isDeleted() || LookupSource.MANUAL.equals(cur.getLookupSource())) {
            done++;
            continue;
          }
          ListItem ip =
              ListItem.builderFrom(cur)
                  .lookupStatus(LookupStatus.IN_PROGRESS)
                  .lookupError(null)
                  .updatedAt(clock.nowMillis())
                  .build();
          itemRepo.update(ip);
        } catch (Exception ignored) {
        }
        AisleLookupRepository.LookupOutcome outcome = null;
        try {
          outcome = lookupRepo.lookupItem(item.getId(), false);
        } catch (Exception ignored) {
        }
        done++;
        String status =
            blocked
                ? getApplicationContext().getString(R.string.lookup_run_stopped_blocked)
                : getApplicationContext()
                    .getString(R.string.notification_organizing_progress, done, total);
        progressStore.update(new OrganizingProgress(listId, done, total, status, true, false));
        notifications.notifyProgress(
            listId,
            getApplicationContext().getString(R.string.notification_organizing_title),
            done,
            total,
            false);
        if (outcome != null && outcome.blocked) {
          blocked = true;
          // Stop run on blocked; leave remaining items queued for later user action.
          break;
        }
      }

      // Handle Walmart items
      if (!walmartItems.isEmpty() && !blocked) {
        boolean permOk = true;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          permOk =
              ContextCompat.checkSelfPermission(
                      getApplicationContext(), Manifest.permission.POST_NOTIFICATIONS)
                  == PackageManager.PERMISSION_GRANTED;
        }
        if (!permOk) {
          // queue for foreground; keep Walmart items queued and inform user in-app via progress
          progressStore.update(
              new OrganizingProgress(
                  listId,
                  done,
                  total,
                  getApplicationContext().getString(R.string.lookup_walmart_queued_foreground),
                  false,
                  true));
          notifications.cancel(listId);
          // Schedule? no: items remain QUEUED until user opens app/organizes with permission.
        } else if (blocked) {
          for (ListItem item : itemRepo.getByList(listId)) {
            if (item == null || item.isDeleted() || item.getLookupSource() == LookupSource.MANUAL) {
              continue;
            }
            LookupStatus status = item.getLookupStatus();
            if (status == LookupStatus.PENDING
                || status == LookupStatus.QUEUED
                || status == LookupStatus.IN_PROGRESS) {
              itemRepo.update(
                  ListItem.builderFrom(item)
                      .lookupStatus(LookupStatus.PENDING)
                      .lookupError(null)
                      .updatedAt(clock.nowMillis())
                      .build());
            }
          }
          String title =
              getApplicationContext().getString(R.string.notification_organizing_blocked_title);
          String body = getApplicationContext().getString(R.string.lookup_run_blocked_guidance);
          notifications.notifyTerminal(listId, title, body);
          progressStore.update(new OrganizingProgress(listId, done, total, body, false, false));
        } else {
          try {
            Intent svc = new Intent(getApplicationContext(), WalmartLookupForegroundService.class);
            svc.putExtra(OrganizingContracts.EXTRA_LIST_ID, listId);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
              getApplicationContext().startForegroundService(svc);
            } else {
              getApplicationContext().startService(svc);
            }
            progressStore.update(
                new OrganizingProgress(
                    listId,
                    done,
                    total,
                    getApplicationContext().getString(R.string.lookup_walmart_running),
                    true,
                    true));
          } catch (Exception e) {
            // FGS start failed: leave Walmart items queued and show in-app message
            progressStore.update(
                new OrganizingProgress(
                    listId,
                    done,
                    total,
                    getApplicationContext().getString(R.string.lookup_walmart_queued_foreground),
                    false,
                    true));
            notifications.cancel(listId);
          }
        }
      } else {
        // finish if no walmart work delegated to service
        List<ListItem> latest = itemRepo.getByList(listId);
        OrganizingCounts counts = OrganizingCounts.from(latest);
        notifications.notifyCompletion(listId, notifications.formatCounts(counts));
        progressStore.update(
            new OrganizingProgress(
                listId, total, total, notifications.formatCounts(counts), false, false));
        progressStore.clear(listId);
      }

      // If items remain pending/queued (e.g. added during run, blocked, or Walmart queued for
      // foreground), ensure a follow-up run can pick them up when conditions allow.
      try {
        List<ListItem> latest = itemRepo.getByList(listId);
        boolean hasPending = false;
        for (ListItem item : latest) {
          if (item == null || item.isDeleted()) continue;
          LookupStatus s = item.getLookupStatus();
          if ((s == LookupStatus.PENDING || s == LookupStatus.QUEUED)
              && item.getLookupSource() != LookupSource.MANUAL) {
            hasPending = true;
            break;
          }
        }
        if (hasPending && !blocked && walmartItems.isEmpty()) {
          deps.scheduler().scheduleAfterSave(listId);
        }
      } catch (Exception ignored) {
      }

      return Result.success();
    } catch (Exception e) {
      return Result.retry();
    }
  }
}
