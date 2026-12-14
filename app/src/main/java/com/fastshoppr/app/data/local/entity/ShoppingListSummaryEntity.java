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
package com.fastshoppr.app.data.local.entity;

import androidx.room.Embedded;

public final class ShoppingListSummaryEntity {

  @Embedded public final ShoppingListEntity list;

  public final int itemCount;

  public final int storeCount;

  public ShoppingListSummaryEntity(ShoppingListEntity list, int itemCount, int storeCount) {
    this.list = list;
    this.itemCount = itemCount;
    this.storeCount = storeCount;
  }
}
