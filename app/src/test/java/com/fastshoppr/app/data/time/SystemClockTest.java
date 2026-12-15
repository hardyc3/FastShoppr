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
package com.fastshoppr.app.data.time;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class SystemClockTest {

  @Test
  public void nowMillisReturnsCurrentEpochTime() {
    long before = System.currentTimeMillis();

    long now = new SystemClock().nowMillis();

    long after = System.currentTimeMillis();
    assertTrue(now >= before);
    assertTrue(now <= after);
  }
}
