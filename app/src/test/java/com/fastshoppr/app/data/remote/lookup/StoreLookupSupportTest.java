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
package com.fastshoppr.app.data.remote.lookup;

import static org.junit.Assert.assertEquals;

import com.fastshoppr.app.domain.model.StoreBrand;
import java.util.List;
import org.junit.Test;

public class StoreLookupSupportTest {

  private final StoreLookupSupport support = new StoreLookupSupport();

  @Test
  public void supportedLookupBrandsAreEnabled() {
    for (StoreBrand brand : List.of(StoreBrand.WALMART, StoreBrand.SMITHS)) {
      assertEquals(StoreLookupSupport.Mode.ENABLED, support.forBrand(brand).mode);
    }
  }

  @Test
  public void customStoresStayManualOnly() {
    assertEquals(StoreLookupSupport.Mode.MANUAL_ONLY, support.forBrand(StoreBrand.CUSTOM).mode);
    assertEquals(StoreLookupSupport.Mode.MANUAL_ONLY, support.forBrand(null).mode);
  }
}
