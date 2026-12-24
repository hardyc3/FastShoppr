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
package com.fastshoppr.app.domain.format;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.fastshoppr.app.domain.model.ExportAisleSign;
import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ExportListItem;
import com.fastshoppr.app.domain.model.ExportManualCache;
import com.fastshoppr.app.domain.model.ExportStore;
import java.time.LocalDate;
import java.util.List;
import org.junit.Test;

public final class ExportDayStoreDataTest {

  @Test
  public void storeDataIncludedWhenPresent() {
    ExportDay.Store store =
        new ExportDay.Store(
            List.of(item("milk")),
            new ExportStore(
                "My Store", "CUSTOM", true, false, false, "1 Main", "Town", "UT", "84000"),
            List.of(new ExportAisleSign("A1", "B2", "A1 B2 MILK", "[\"milk\"]", 0.9f)),
            List.of(new ExportManualCache("milk", "A1", "B2", "Milk", null, 1.0f)));
    String json = ExchangeJsonCodec.toJson(ExportDay.of(LocalDate.of(2026, 1, 1), List.of(store)));
    assertTrue(json.contains("\"store\""));
    assertTrue(json.contains("\"signs\""));
    assertTrue(json.contains("\"manualCache\""));
    assertTrue(json.contains("\"My Store\""));
    assertFalse(json.contains("\"latitude\""));
    assertFalse(json.contains("\"createdAt\""));
    assertFalse(json.contains("\"storeId\""));
  }

  @Test
  public void itemOnlyPayloadHasNoAisleData() {
    ExportDay.Store store =
        new ExportDay.Store(
            List.of(item("milk")),
            new ExportStore("My Store", "CUSTOM", true, false, false, null, null, null, null),
            null,
            null);
    String json = ExchangeJsonCodec.toJson(ExportDay.of(LocalDate.of(2026, 1, 1), List.of(store)));
    assertTrue(json.contains("\"store\""));
    assertFalse(json.contains("\"signs\""));
    assertFalse(json.contains("\"manualCache\""));
  }

  private static ExportListItem item(String raw) {
    return new ExportListItem(raw, raw, raw, "2026-01-01", null, null, null, null, false);
  }
}
