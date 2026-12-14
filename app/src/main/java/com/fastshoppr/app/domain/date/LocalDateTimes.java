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
package com.fastshoppr.app.domain.date;

import com.fastshoppr.app.domain.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Converts clock instants to the calendar date used by schedule and list logic. */
public final class LocalDateTimes {

  public static LocalDate today(Clock clock) {
    return today(clock, ZoneId.systemDefault());
  }

  public static LocalDate today(Clock clock, ZoneId zone) {
    return Instant.ofEpochMilli(clock.nowMillis()).atZone(zone).toLocalDate();
  }

  private LocalDateTimes() {}
}
