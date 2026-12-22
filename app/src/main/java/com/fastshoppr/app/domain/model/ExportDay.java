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
import java.util.ArrayList;
import java.util.List;

/** Transient one-day payload. Store groups contain only export-safe item fields. */
public final class ExportDay {

  private static final int MAX_STORES = 64;
  private static final int MAX_ITEMS = 2000;

  public String date;
  public List<Store> stores;

  public ExportDay() {}

  public ExportDay(String date, List<Store> stores) {
    this.date = date;
    this.stores = stores;
  }

  public static ExportDay of(LocalDate date, List<Store> stores) {
    return new ExportDay(date.toString(), new ArrayList<>(stores));
  }

  public LocalDate sourceDate() {
    return ExchangeDates.parse(date);
  }

  public int itemCount() {
    if (stores == null) {
      return 0;
    }
    int count = 0;
    for (Store store : stores) {
      if (store != null && store.items != null) {
        count += store.items.size();
      }
    }
    return count;
  }

  public void validate() {
    ExchangeDates.parse(date);
    if (stores == null) {
      throw new IllegalArgumentException("stores must not be null");
    }
    if (stores.size() > MAX_STORES) {
      throw new IllegalArgumentException("Too many stores");
    }
    int itemCount = 0;
    for (Store store : stores) {
      if (store == null) {
        throw new IllegalArgumentException("store must not be null");
      }
      if (store.storeId == null || store.storeId.trim().isEmpty()) {
        throw new IllegalArgumentException("storeId must not be blank");
      }
      if (store.items == null) {
        throw new IllegalArgumentException("items must not be null");
      }
      itemCount += store.items.size();
      if (itemCount > MAX_ITEMS) {
        throw new IllegalArgumentException("Too many items");
      }
      for (ExportListItem item : store.items) {
        if (item == null) {
          throw new IllegalArgumentException("item must not be null");
        }
        item.validate(store.storeId);
      }
    }
  }

  public static final class Store {

    public String storeId;
    public List<ExportListItem> items;

    public Store() {}

    public Store(String storeId, List<ExportListItem> items) {
      this.storeId = storeId;
      this.items = items;
    }
  }
}
