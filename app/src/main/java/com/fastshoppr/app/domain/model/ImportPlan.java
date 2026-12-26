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
import java.util.List;

/** User-facing review of one pending import. */
public record ImportPlan(
    LocalDate sourceDate,
    LocalDate targetDate,
    List<StoreGroup> groups,
    int incomingCount,
    int conflictCount,
    int addedCount,
    int skippedStoreCount) {

  public ImportPlan {
    groups = List.copyOf(groups);
  }

  public record StoreGroup(
      String storeKey,
      String storeName,
      List<ItemPreview> items,
      boolean available,
      boolean selected,
      boolean newStore,
      int signCount,
      int manualCacheCount) {
    public StoreGroup {
      items = List.copyOf(items);
    }

    public StoreGroup(String storeKey, String storeName, List<ItemPreview> items) {
      this(storeKey, storeName, items, true, true, false, 0, 0);
    }
  }

  public record ItemPreview(
      String rawText,
      String displayName,
      String aisle,
      String bay,
      boolean conflict,
      boolean excluded) {
    public ItemPreview(
        String rawText, String displayName, String aisle, String bay, boolean conflict) {
      this(rawText, displayName, aisle, bay, conflict, false);
    }
  }
}
