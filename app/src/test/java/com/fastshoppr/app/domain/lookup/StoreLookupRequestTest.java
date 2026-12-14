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
package com.fastshoppr.app.domain.lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import org.junit.Test;

public class StoreLookupRequestTest {

  @Test
  public void storesAllFields() {
    Store store =
        new Store(
            "s1",
            StoreBrand.WALMART,
            "Walmart",
            null,
            null,
            null,
            null,
            null,
            null,
            false,
            true,
            false,
            0L,
            0L);
    StoreLookupRequest request = new StoreLookupRequest("milk", "Milk", "milk", store);
    assertEquals("milk", request.getRawText());
    assertEquals("Milk", request.getDisplayName());
    assertEquals("milk", request.getNormalizedText());
    assertEquals(store, request.getStore());
  }

  @Test
  public void trimsFields() {
    Store store =
        new Store(
            "s1",
            StoreBrand.WALMART,
            "Walmart",
            null,
            null,
            null,
            null,
            null,
            null,
            false,
            true,
            false,
            0L,
            0L);
    StoreLookupRequest request = new StoreLookupRequest("  milk  ", "  Milk  ", "  milk  ", store);
    assertEquals("milk", request.getRawText());
    assertEquals("Milk", request.getDisplayName());
    assertEquals("milk", request.getNormalizedText());
  }

  @Test
  public void rejectsBlankRawText() {
    Store store =
        new Store(
            "s1",
            StoreBrand.WALMART,
            "Walmart",
            null,
            null,
            null,
            null,
            null,
            null,
            false,
            true,
            false,
            0L,
            0L);
    assertThrows(
        IllegalArgumentException.class, () -> new StoreLookupRequest("", "Milk", "milk", store));
    assertThrows(
        IllegalArgumentException.class, () -> new StoreLookupRequest("   ", "Milk", "milk", store));
  }

  @Test
  public void rejectsBlankDisplayName() {
    Store store =
        new Store(
            "s1",
            StoreBrand.WALMART,
            "Walmart",
            null,
            null,
            null,
            null,
            null,
            null,
            false,
            true,
            false,
            0L,
            0L);
    assertThrows(
        IllegalArgumentException.class, () -> new StoreLookupRequest("milk", "", "milk", store));
  }

  @Test
  public void rejectsBlankNormalizedText() {
    Store store =
        new Store(
            "s1",
            StoreBrand.WALMART,
            "Walmart",
            null,
            null,
            null,
            null,
            null,
            null,
            false,
            true,
            false,
            0L,
            0L);
    assertThrows(
        IllegalArgumentException.class, () -> new StoreLookupRequest("milk", "Milk", "   ", store));
  }

  @Test
  public void rejectsNullStore() {
    assertThrows(
        NullPointerException.class, () -> new StoreLookupRequest("milk", "Milk", "milk", null));
  }
}
