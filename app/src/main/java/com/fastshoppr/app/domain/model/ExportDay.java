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

/** Transient one-day payload. Store groups contain export-safe item and optional store data. */
public final class ExportDay {

  public static final int MAX_STORES = 64;
  public static final int MAX_ITEMS = 2000;
  public static final int MAX_SIGNS_PER_STORE = 500;
  public static final int MAX_MANUAL_CACHE_PER_STORE = 500;
  public static final int MAX_SIGNS = 4000;
  public static final int MAX_MANUAL_CACHE = 4000;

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
    int signCount = 0;
    int cacheCount = 0;
    for (Store store : stores) {
      if (store == null) {
        throw new IllegalArgumentException("store must not be null");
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
        item.validate();
      }
      if (store.store == null) {
        throw new IllegalArgumentException("store must not be null");
      }
      store.store.validate();
      if (store.signs != null) {
        if (store.signs.size() > MAX_SIGNS_PER_STORE) {
          throw new IllegalArgumentException("Too many aisle signs");
        }
        signCount += store.signs.size();
        if (signCount > MAX_SIGNS) {
          throw new IllegalArgumentException("Too many aisle signs");
        }
        for (ExportAisleSign sign : store.signs) {
          if (sign == null) {
            throw new IllegalArgumentException("sign must not be null");
          }
          sign.validate();
        }
      }
      if (store.manualCache != null) {
        if (store.manualCache.size() > MAX_MANUAL_CACHE_PER_STORE) {
          throw new IllegalArgumentException("Too many manual cache rows");
        }
        cacheCount += store.manualCache.size();
        if (cacheCount > MAX_MANUAL_CACHE) {
          throw new IllegalArgumentException("Too many manual cache rows");
        }
        for (ExportManualCache row : store.manualCache) {
          if (row == null) {
            throw new IllegalArgumentException("manual cache row must not be null");
          }
          row.validate();
        }
      }
    }
  }

  public static final class Store {

    public List<ExportListItem> items;
    public ExportStore store;
    public List<ExportAisleSign> signs;
    public List<ExportManualCache> manualCache;

    public Store() {}

    public Store(List<ExportListItem> items) {
      this(items, null, null, null);
    }

    public Store(
        List<ExportListItem> items,
        ExportStore store,
        List<ExportAisleSign> signs,
        List<ExportManualCache> manualCache) {
      this.items = items;
      this.store = store;
      this.signs = signs;
      this.manualCache = manualCache;
    }
  }
}
