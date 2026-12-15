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
import java.util.Objects;

/** User-approved text from the review screen, ready to become a {@link ListItem}. */
public record ReviewedItem(String text, String displayName, String storeId, LocalDate targetDate) {

  public ReviewedItem {
    Objects.requireNonNull(text, "text must not be null");
    Objects.requireNonNull(storeId, "storeId must not be null");
    Objects.requireNonNull(targetDate, "targetDate must not be null");
    if (displayName == null || displayName.isBlank()) {
      displayName = text;
    }
  }

  public ReviewedItem(String text, String storeId, LocalDate targetDate) {
    this(text, text, storeId, targetDate);
  }
}
