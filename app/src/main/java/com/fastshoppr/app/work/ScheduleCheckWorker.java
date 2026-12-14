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
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

public final class ScheduleCheckWorker extends Worker {

  public ScheduleCheckWorker(@NonNull Context context, @NonNull WorkerParameters params) {
    super(context, params);
  }

  @NonNull
  @Override
  public Result doWork() {
    try {
      ScheduleWorkerDeps.Deps deps = ScheduleWorkerDeps.get(getApplicationContext());
      deps.cleanUpExpiredDataUseCase().run().join();
      deps.createScheduledListUseCase().runIfDue().join();
      return Result.success();
    } catch (Exception e) {
      return Result.retry();
    }
  }
}
