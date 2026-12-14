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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class OrganizingRetryPolicyTest {

  @Test
  public void allowsRunsBeforeTheAttemptCap() {
    assertTrue(OrganizingRetryPolicy.shouldRetry(0));
    assertTrue(OrganizingRetryPolicy.shouldRetry(1));
    assertTrue(OrganizingRetryPolicy.shouldRetry(2));
  }

  @Test
  public void stopsAtTheAttemptCap() {
    assertFalse(OrganizingRetryPolicy.shouldRetry(3));
    assertFalse(OrganizingRetryPolicy.shouldRetry(4));
  }
}
