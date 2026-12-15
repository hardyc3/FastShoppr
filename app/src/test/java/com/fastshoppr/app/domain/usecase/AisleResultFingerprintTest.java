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
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

public final class AisleResultFingerprintTest {

  @Test
  public void excludesSourceAndNormalizesNulls() {
    String a = AisleResultFingerprint.of("s1", "milk", "A1", null, "Whole Milk");
    String b = AisleResultFingerprint.of("s1", "milk", "A1", "", "Whole Milk");
    String c = AisleResultFingerprint.of("s1", "milk", "A1", "3", "Whole Milk");

    assertEquals(a, b);
    assertNotEquals(a, c);
  }
}
