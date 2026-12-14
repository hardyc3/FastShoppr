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
package com.fastshoppr.app.ui.settings;

import com.fastshoppr.app.domain.model.IntervalUnit;
import java.time.LocalDate;

public final class ScheduleUiState {
  public final boolean enabled;
  public final int intervalValue;
  public final IntervalUnit intervalUnit;
  public final LocalDate nextShoppingDate;
  public final boolean notifyOnCreate;
  public final String message;

  public ScheduleUiState(
      boolean enabled,
      int intervalValue,
      IntervalUnit intervalUnit,
      LocalDate nextShoppingDate,
      boolean notifyOnCreate,
      String message) {
    this.enabled = enabled;
    this.intervalValue = intervalValue;
    this.intervalUnit = intervalUnit;
    this.nextShoppingDate = nextShoppingDate;
    this.notifyOnCreate = notifyOnCreate;
    this.message = message;
  }
}
