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
package com.fastshoppr.app.domain.model;

/**
 * Stable, locale-independent reason stored in {@code ListItem.lookupError}. The UI maps it to
 * localized copy; retailer-supplied detail may follow a {@code |} separator.
 */
public enum LookupErrorCode {
  BLOCKED,
  NETWORK_UNAVAILABLE,
  RATE_LIMITED,
  STORE_GONE,
  LOOKUP_NOT_AVAILABLE,
  MULTIPLE_MATCHES,
  LOW_CONFIDENCE,
  STALE_CACHE,
  PARSER_FAILED,
  NOT_FOUND,
  LOOKUP_FAILED,
  MANUAL_AISLE_REQUIRED;

  private static final char DETAIL_SEPARATOR = '|';

  public String store(String detail) {
    if (detail == null || detail.isBlank()) {
      return name();
    }
    String cleaned = detail.replace(DETAIL_SEPARATOR, ' ').trim();
    return cleaned.isEmpty() ? name() : name() + DETAIL_SEPARATOR + cleaned;
  }

  public static LookupErrorCode parse(String stored) {
    if (stored == null || stored.isBlank()) {
      return null;
    }
    int separator = stored.indexOf(DETAIL_SEPARATOR);
    String token = separator < 0 ? stored : stored.substring(0, separator);
    try {
      return valueOf(token.trim());
    } catch (IllegalArgumentException legacyOrUnknown) {
      return null;
    }
  }

  public static String detailOf(String stored) {
    if (stored == null) {
      return null;
    }
    int separator = stored.indexOf(DETAIL_SEPARATOR);
    if (separator < 0 || separator == stored.length() - 1) {
      return null;
    }
    String detail = stored.substring(separator + 1).trim();
    return detail.isEmpty() ? null : detail;
  }
}
