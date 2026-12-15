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
import com.fastshoppr.app.domain.usecase.CleanUpExpiredDataUseCase;
import com.fastshoppr.app.domain.usecase.CreateScheduledListUseCase;
import dagger.hilt.EntryPoint;
import dagger.hilt.InstallIn;
import dagger.hilt.android.EntryPointAccessors;
import dagger.hilt.components.SingletonComponent;

public final class ScheduleWorkerDeps {

  @EntryPoint
  @InstallIn(SingletonComponent.class)
  public interface Deps {
    CreateScheduledListUseCase createScheduledListUseCase();

    CleanUpExpiredDataUseCase cleanUpExpiredDataUseCase();

    ScheduleWorkerScheduler scheduleWorkerScheduler();
  }

  public static Deps get(Context context) {
    return EntryPointAccessors.fromApplication(context.getApplicationContext(), Deps.class);
  }

  private ScheduleWorkerDeps() {}
}
