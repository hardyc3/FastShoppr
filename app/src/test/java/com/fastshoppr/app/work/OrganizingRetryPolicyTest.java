/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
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
