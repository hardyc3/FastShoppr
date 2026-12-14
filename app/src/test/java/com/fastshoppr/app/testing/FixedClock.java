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
package com.fastshoppr.app.testing;

import com.fastshoppr.app.domain.time.Clock;

public final class FixedClock implements Clock {

  private long now;

  public FixedClock(long now) {
    this.now = now;
  }

  public void setNow(long now) {
    this.now = now;
  }

  public void advance(long millis) {
    now += millis;
  }

  @Override
  public long nowMillis() {
    return now;
  }
}
