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
package com.fastshoppr.app;

import android.os.SystemClock;

/** Shared polling helper for instrumentation tests. */
public final class TestWait {

  private TestWait() {}

  public static void waitFor(Runnable assertion) {
    waitFor(assertion, 5_000L);
  }

  public static void waitFor(Runnable assertion, long timeoutMillis) {
    long deadline = SystemClock.uptimeMillis() + timeoutMillis;
    while (SystemClock.uptimeMillis() < deadline) {
      try {
        assertion.run();
        return;
      } catch (AssertionError | RuntimeException exception) {
        SystemClock.sleep(50L);
      }
    }
    assertion.run();
  }
}
