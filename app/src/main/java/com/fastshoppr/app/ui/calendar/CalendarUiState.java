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
package com.fastshoppr.app.ui.calendar;

import com.fastshoppr.app.domain.model.ShoppingListSummary;
import java.time.YearMonth;
import java.util.List;

public final class CalendarUiState {
  public final YearMonth month;
  public final List<CalendarDay> days;
  public final List<ShoppingListSummary> upcoming;

  public CalendarUiState(
      YearMonth month, List<CalendarDay> days, List<ShoppingListSummary> upcoming) {
    this.month = month;
    this.days = List.copyOf(days == null ? List.of() : days);
    this.upcoming = List.copyOf(upcoming == null ? List.of() : upcoming);
  }
}
