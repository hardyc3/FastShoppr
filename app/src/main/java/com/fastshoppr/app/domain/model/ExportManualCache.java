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

/** Transient manual aisle-cache row for exchange. Excludes IDs, source, timestamps. */
public final class ExportManualCache {

  private static final int MAX_TEXT = 500;

  public String normalizedQuery;
  public String aisle;
  public String bay;
  public String matchedProductName;
  public String matchedProductUrl;
  public Float confidence;

  public ExportManualCache() {}

  public ExportManualCache(
      String normalizedQuery,
      String aisle,
      String bay,
      String matchedProductName,
      String matchedProductUrl,
      Float confidence) {
    this.normalizedQuery = normalizedQuery;
    this.aisle = aisle;
    this.bay = bay;
    this.matchedProductName = matchedProductName;
    this.matchedProductUrl = matchedProductUrl;
    this.confidence = confidence;
  }

  public void validate() {
    normalizedQuery = requireText(normalizedQuery, "normalizedQuery", MAX_TEXT);
    aisle = normalizeOptional(aisle, "aisle", 32);
    bay = normalizeOptional(bay, "bay", 32);
    matchedProductName = normalizeOptional(matchedProductName, "matchedProductName", MAX_TEXT);
    matchedProductUrl = normalizeOptional(matchedProductUrl, "matchedProductUrl", MAX_TEXT);
    if (matchedProductUrl != null && !matchedProductUrl.startsWith("https://")) {
      throw new IllegalArgumentException("matchedProductUrl must be https");
    }
    if (confidence != null && (confidence < 0f || confidence > 1f)) {
      throw new IllegalArgumentException("confidence must be between 0 and 1");
    }
  }

  private static String requireText(String value, String field, int maxLength) {
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalArgumentException(field + " must not be blank");
    }
    String trimmed = value.trim();
    if (trimmed.length() > maxLength) {
      throw new IllegalArgumentException(field + " is too long");
    }
    return trimmed;
  }

  private static String normalizeOptional(String value, String field, int maxLength) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    if (trimmed.isEmpty()) {
      return null;
    }
    if (trimmed.length() > maxLength) {
      throw new IllegalArgumentException(field + " is too long");
    }
    return trimmed;
  }
}
