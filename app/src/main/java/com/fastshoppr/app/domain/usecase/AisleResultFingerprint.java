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

import java.util.Objects;

/** Deterministic fingerprint for a reported aisle result. Excludes source by design (D-058). */
public final class AisleResultFingerprint {

  private AisleResultFingerprint() {}

  public static String of(
      String storeId, String normalizedQuery, String aisle, String bay, String matchedProductName) {
    String s = require(storeId, "storeId");
    String q = require(normalizedQuery, "normalizedQuery");
    String a = norm(aisle);
    String b = norm(bay);
    String p = norm(matchedProductName);
    // Stable delimiter-safe encoding.
    return s + "\n" + q + "\n" + a + "\n" + b + "\n" + p;
  }

  private static String require(String value, String field) {
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalArgumentException(field + " must not be blank");
    }
    return value.trim();
  }

  private static String norm(String value) {
    if (value == null) {
      return "";
    }
    String t = value.trim();
    return t;
  }

  public static boolean same(String a, String b) {
    return Objects.equals(a, b);
  }
}
