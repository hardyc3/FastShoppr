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

import android.content.Context;
import android.content.Intent;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import com.fastshoppr.app.domain.port.AppRuntimeResetter;
import dagger.hilt.android.qualifiers.ApplicationContext;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import javax.inject.Singleton;

/** Owns WorkManager/service teardown for the "Delete all data" action. */
@Singleton
public final class AppRuntimeResetterImpl implements AppRuntimeResetter {

  private final Context context;
  private final NotificationHelper notificationHelper;
  private final OrganizingProgressStore progressStore;

  @Inject
  public AppRuntimeResetterImpl(
      @ApplicationContext Context context,
      NotificationHelper notificationHelper,
      OrganizingProgressStore progressStore) {
    this.context = context;
    this.notificationHelper = notificationHelper;
    this.progressStore = progressStore;
  }

  @Override
  public void resetForDataDeletion() {
    try {
      WorkManager.getInstance(context).cancelAllWork();
      // cancelAllWork also removes the daily schedule check; re-arm it so schedules
      // created later in this process are still picked up in the background.
      PeriodicWorkRequest scheduleCheck =
          new PeriodicWorkRequest.Builder(ScheduleCheckWorker.class, 1, TimeUnit.DAYS).build();
      WorkManager.getInstance(context)
          .enqueueUniquePeriodicWork(
              ScheduleContracts.UNIQUE_WORK_SCHEDULE_CHECK,
              ExistingPeriodicWorkPolicy.KEEP,
              scheduleCheck);
    } catch (IllegalStateException notInitialized) {
      // WorkManager is initialized by FastShopprApplication in the app process.
      // Instrumented repository tests can run under a bare test Application, where there
      // is no work to cancel; data clearing must still succeed.
    }
    stopOrganizing();
  }

  private void stopOrganizing() {
    // Set the shared flag directly so suppression holds even if the service intent cannot be
    // delivered (e.g. Android blocks a foreground-service start). stopService() only resolves the
    // component and never reaches onStartCommand, so startService() is required to carry the
    // action; the fallback still stops the service via onDestroy.
    progressStore.setSuppressCompletion(true);
    Intent stop = new Intent(context, WalmartLookupForegroundService.class);
    stop.setAction(OrganizingContracts.ACTION_CANCEL_ALL);
    try {
      context.startService(stop);
    } catch (IllegalStateException backgroundStartRestricted) {
      context.stopService(stop);
    }
    notificationHelper.cancelAll();
    progressStore.clearAll();
  }
}
