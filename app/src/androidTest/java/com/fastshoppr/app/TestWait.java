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
import android.view.View;
import androidx.test.espresso.Espresso;
import java.util.concurrent.atomic.AtomicBoolean;
import org.hamcrest.Matcher;

/** Shared polling helper for instrumentation tests. */
public final class TestWait {

  private static final AtomicBoolean FAILURE_HANDLER_INSTALLED = new AtomicBoolean();

  private TestWait() {}

  public static void waitFor(Runnable assertion) {
    waitFor(assertion, 5_000L);
  }

  public static void waitFor(Runnable assertion, long timeoutMillis) {
    installPollingFailureHandler();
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

  /**
   * Avoid Espresso's default failure handler reading the view hierarchy on the instrumentation
   * thread. That can call focusSearch on a RecyclerView with pending updates and corrupt layout.
   */
  private static void installPollingFailureHandler() {
    if (!FAILURE_HANDLER_INSTALLED.compareAndSet(false, true)) {
      return;
    }
    Espresso.setFailureHandler(TestWait::handleFailure);
  }

  private static void handleFailure(Throwable error, Matcher<View> viewMatcher) {
    if (error instanceof AssertionError assertionError) {
      throw assertionError;
    }
    throw new AssertionError(
        error.getClass().getSimpleName()
            + " for matcher "
            + viewMatcher
            + ": "
            + error.getMessage(),
        error);
  }
}
