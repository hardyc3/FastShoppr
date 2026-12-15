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
package com.fastshoppr.app.domain.usecase;

import com.fastshoppr.app.domain.port.ScheduleCheckTrigger;
import javax.inject.Inject;

/** Checks due schedules when the app opens. */
public final class ScheduleCheckUseCase {

  private final ScheduleCheckTrigger trigger;

  @Inject
  public ScheduleCheckUseCase(ScheduleCheckTrigger trigger) {
    this.trigger = trigger;
  }

  public void checkOnAppOpen() {
    trigger.checkOnAppOpen();
  }
}
