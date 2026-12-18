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

import java.util.Objects;

public final class RejectedAisleResult {

  public static final long TTL_MILLIS = 90L * 24L * 60L * 60L * 1000L;
  public static final int MAX_PER_KEY = 5;

  private final String id;
  private final String storeId;
  private final String normalizedQuery;
  private final String fingerprint;
  private final long rejectedAt;
  private final long expiresAt;
  private final Long deletedAt;

  public RejectedAisleResult(
      String id,
      String storeId,
      String normalizedQuery,
      String fingerprint,
      long rejectedAt,
      long expiresAt,
      Long deletedAt) {
    this.id = requireId(id, "id");
    this.storeId = requireId(storeId, "storeId");
    this.normalizedQuery = requireId(normalizedQuery, "normalizedQuery");
    this.fingerprint = requireId(fingerprint, "fingerprint");
    this.rejectedAt = requireTimestamp(rejectedAt, "rejectedAt");
    this.expiresAt = requireTimestamp(expiresAt, "expiresAt");
    this.deletedAt = deletedAt;
  }

  private static String requireId(String value, String field) {
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalArgumentException(field + " must not be blank");
    }
    return value.trim();
  }

  private static long requireTimestamp(long value, String field) {
    if (value < 0) {
      throw new IllegalArgumentException(field + " must not be negative");
    }
    return value;
  }

  public String getId() {
    return id;
  }

  public String getStoreId() {
    return storeId;
  }

  public String getNormalizedQuery() {
    return normalizedQuery;
  }

  public String getFingerprint() {
    return fingerprint;
  }

  public long getRejectedAt() {
    return rejectedAt;
  }

  public long getExpiresAt() {
    return expiresAt;
  }

  public Long getDeletedAt() {
    return deletedAt;
  }

  public boolean isExpired(long nowMillis) {
    return nowMillis > expiresAt;
  }

  public static long expiresAt(long rejectedAtMillis) {
    return rejectedAtMillis + TTL_MILLIS;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof RejectedAisleResult that)) {
      return false;
    }
    return rejectedAt == that.rejectedAt
        && expiresAt == that.expiresAt
        && Objects.equals(id, that.id)
        && Objects.equals(storeId, that.storeId)
        && Objects.equals(normalizedQuery, that.normalizedQuery)
        && Objects.equals(fingerprint, that.fingerprint)
        && Objects.equals(deletedAt, that.deletedAt);
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        id, storeId, normalizedQuery, fingerprint, rejectedAt, expiresAt, deletedAt);
  }
}
