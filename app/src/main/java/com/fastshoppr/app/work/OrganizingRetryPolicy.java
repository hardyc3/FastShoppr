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
package com.fastshoppr.app.work;

/** Bounds how many times a transient organizing failure may be retried. */
public final class OrganizingRetryPolicy {

  /** A run may be attempted this many times before the worker gives up. */
  public static final int MAX_RUN_ATTEMPTS = 3;

  private OrganizingRetryPolicy() {}

  /**
   * Returns true when a worker that has already run {@code runAttemptCount} times may run again.
   * WorkManager reports the number of completed attempts, so the first run sees zero.
   */
  public static boolean shouldRetry(int runAttemptCount) {
    return runAttemptCount < MAX_RUN_ATTEMPTS;
  }
}
