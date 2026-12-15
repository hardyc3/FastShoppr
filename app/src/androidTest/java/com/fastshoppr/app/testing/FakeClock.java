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
import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public final class FakeClock implements Clock {

  public static final long NOW = 1_767_225_600_000L;

  @Inject
  public FakeClock() {}

  @Override
  public long nowMillis() {
    return NOW;
  }
}
