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

public record ImportResult(
    int addedCount,
    int conflictCount,
    boolean listCreated,
    int skippedStoreCount,
    int signsAdded,
    int signsKeptLocal,
    int manualCacheAdded,
    int manualCacheKeptLocal) {
  public ImportResult(
      int addedCount, int conflictCount, boolean listCreated, int skippedStoreCount) {
    this(addedCount, conflictCount, listCreated, skippedStoreCount, 0, 0, 0, 0);
  }
}
