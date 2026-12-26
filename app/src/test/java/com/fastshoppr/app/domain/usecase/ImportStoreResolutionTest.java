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
package com.fastshoppr.app.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.fastshoppr.app.domain.format.ExchangeGzipCodec;
import com.fastshoppr.app.domain.format.ExchangeJsonCodec;
import com.fastshoppr.app.domain.model.ExportAisleSign;
import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ExportListItem;
import com.fastshoppr.app.domain.model.ExportManualCache;
import com.fastshoppr.app.domain.model.ExportStore;
import java.time.LocalDate;
import java.util.List;
import org.junit.Test;

public final class ImportStoreResolutionTest {

  @Test
  public void payloadRoundTripKeepsStoreDescriptorAndCounts() throws Exception {
    ExportDay payload =
        ExportDay.of(
            LocalDate.of(2026, 12, 21),
            List.of(
                new ExportDay.Store(
                    List.of(
                        new ExportListItem(
                            "milk", "Milk", "milk", "2026-12-21", null, null, null, null, false)),
                    new ExportStore(
                        "Corner", "CUSTOM", true, false, false, "1 Main", null, null, null),
                    List.of(new ExportAisleSign("A1", "B", "A1 B", "[\"milk\"]", 0.8f)),
                    List.of(new ExportManualCache("milk", "A1", "B", "Milk", null, 1.0f)))));

    byte[] bytes = ExchangeGzipCodec.compress(ExchangeJsonCodec.toJson(payload));
    ExportDay parsed = ExchangeJsonCodec.fromJson(ExchangeGzipCodec.decompress(bytes));

    assertEquals("Corner", parsed.stores.get(0).store.name);
    assertEquals("CUSTOM", parsed.stores.get(0).store.brand);
    assertEquals(1, parsed.stores.get(0).signs.size());
    assertEquals(1, parsed.stores.get(0).manualCache.size());
    assertTrue(parsed.stores.get(0).store.isCustom);
  }
}
