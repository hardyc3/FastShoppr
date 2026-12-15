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
package com.fastshoppr.app.data.local;

import com.fastshoppr.app.domain.model.StoreBrand;
import java.util.List;
import java.util.Map;

public final class SeedStores {

  public static final String WALMART_ID = "0f8fad5b-d9cb-469f-a165-70867728950e";
  public static final String SMITHS_ID = "c5c6e3d4-5e6f-4a7b-8c1d-2e3f4a5b6c7d";

  private static final List<StoreBrand> BRANDS = List.of(StoreBrand.WALMART, StoreBrand.SMITHS);
  private static final Map<StoreBrand, String> IDS =
      Map.of(StoreBrand.WALMART, WALMART_ID, StoreBrand.SMITHS, SMITHS_ID);
  private static final Map<StoreBrand, String> NAMES =
      Map.of(StoreBrand.WALMART, "Walmart", StoreBrand.SMITHS, "Smiths");

  private SeedStores() {}

  public static List<StoreBrand> brands() {
    return BRANDS;
  }

  public static String idFor(StoreBrand brand) {
    String id = IDS.get(brand);
    if (id == null) {
      throw new IllegalArgumentException("Custom stores are not seeded");
    }
    return id;
  }

  public static String nameFor(StoreBrand brand) {
    String name = NAMES.get(brand);
    if (name == null) {
      throw new IllegalArgumentException("Custom stores are not seeded");
    }
    return name;
  }
}
