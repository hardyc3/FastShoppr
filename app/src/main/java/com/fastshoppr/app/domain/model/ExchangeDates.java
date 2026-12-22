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
package com.fastshoppr.app.domain.model;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

final class ExchangeDates {

  private static final DateTimeFormatter FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;

  private ExchangeDates() {}

  static LocalDate parse(String value) {
    if (value == null) {
      throw new IllegalArgumentException("Date is required");
    }
    try {
      LocalDate date = LocalDate.parse(value, FORMAT);
      if (!FORMAT.format(date).equals(value)) {
        throw new IllegalArgumentException("Date must use yyyy-MM-dd");
      }
      return date;
    } catch (DateTimeParseException error) {
      throw new IllegalArgumentException("Date must use yyyy-MM-dd", error);
    }
  }
}
