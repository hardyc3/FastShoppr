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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.fastshoppr.app.domain.model.AisleCache;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.testing.FixedClock;
import org.junit.Test;

public final class AisleCacheTtlTest {

  @Test
  public void expiresAtIsFetchedAtPlusNinetyDays() {
    long fetchedAt = 1_700_000_000_000L;
    long expiresAt = AisleCache.expiresAt(fetchedAt);
    assertEquals(fetchedAt + 90L * 24L * 60L * 60L * 1000L, expiresAt);
  }

  @Test
  public void notExpiredBeforeTtlAndExpiredAfterTtl() {
    long fetchedAt = 1_700_000_000_000L;
    AisleCache cache =
        new AisleCache(
            "c1",
            "store-1",
            "milk",
            "A1",
            null,
            "Milk",
            null,
            0.9f,
            LookupSource.WALMART_WEBVIEW,
            fetchedAt,
            AisleCache.expiresAt(fetchedAt));

    assertFalse(cache.isExpired(cache.getExpiresAt() - 1));
    assertFalse(cache.isExpired(cache.getExpiresAt()));
    assertTrue(cache.isExpired(cache.getExpiresAt() + 1));
  }

  @Test
  public void writeResetsClockToNewFetchedAt() {
    long first = 1_700_000_000_000L;
    long second = first + 10_000L;
    AisleCache cache =
        new AisleCache(
            "c1",
            "store-1",
            "milk",
            "A1",
            null,
            "Milk",
            null,
            0.9f,
            LookupSource.WALMART_WEBVIEW,
            second,
            AisleCache.expiresAt(second));

    assertEquals(second + 90L * 24L * 60L * 60L * 1000L, cache.getExpiresAt());
    assertFalse(cache.isExpired(second + 89L * 24L * 60L * 60L * 1000L));
    assertTrue(cache.isExpired(second + 91L * 24L * 60L * 60L * 1000L));
  }

  @Test
  public void staleRowRemainsUsableOfflineIndicatorUnchanged() {
    long fetchedAt = 1_700_000_000_000L;
    AisleCache cache =
        new AisleCache(
            "c1",
            "store-1",
            "milk",
            "A1",
            null,
            "Milk",
            null,
            0.9f,
            LookupSource.WALMART_WEBVIEW,
            fetchedAt,
            fetchedAt + 1_000L); // expired

    assertTrue(cache.isExpired(fetchedAt + 2_000L));
    // Stale rows keep their data; only expiry flag changes.
    assertEquals("A1", cache.getAisle());
    assertEquals(LookupSource.WALMART_WEBVIEW, cache.getSource());
  }
}
