/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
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
