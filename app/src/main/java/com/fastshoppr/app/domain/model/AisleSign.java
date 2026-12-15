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

import com.fastshoppr.app.domain.text.TextNormalizer;
import java.util.List;
import java.util.Objects;

/**
 * A user-confirmed aisle sign captured from a store. One row per sign, linked to a store. The raw
 * OCR text is preserved and never overwritten by normalization or AI output.
 */
public final class AisleSign {

  private final String id;
  private final String storeId;
  private final String rawOcrText;
  private final List<String> normalizedTokens;
  private final String aisle;
  private final String bay;
  private final float confidence;
  private final long createdAt;
  private final long updatedAt;
  private final Long deletedAt;

  public AisleSign(
      String id,
      String storeId,
      String rawOcrText,
      List<String> normalizedTokens,
      String aisle,
      String bay,
      float confidence,
      long createdAt,
      long updatedAt,
      Long deletedAt) {
    this.id = requireId(id, "sign id");
    this.storeId = requireId(storeId, "store id");
    this.rawOcrText = requireText(rawOcrText, "raw OCR text");
    this.normalizedTokens = normalizedTokens == null ? List.of() : List.copyOf(normalizedTokens);
    this.aisle = requireText(aisle, "aisle");
    this.bay = TextNormalizer.trimToNull(bay);
    this.confidence = validateConfidence(confidence);
    this.createdAt = requireTimestamp(createdAt, "createdAt");
    this.updatedAt = requireTimestamp(updatedAt, "updatedAt");
    this.deletedAt = validateNullableTimestamp(deletedAt, "deletedAt");
  }

  private static String requireId(String value, String field) {
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalArgumentException(field + " must not be blank");
    }
    return value.trim();
  }

  private static String requireText(String value, String field) {
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalArgumentException(field + " must not be blank");
    }
    return value.trim();
  }

  private static float validateConfidence(float value) {
    if (!Float.isFinite(value) || value < 0.0f || value > 1.0f) {
      throw new IllegalArgumentException("confidence must be between 0 and 1");
    }
    return value;
  }

  private static long requireTimestamp(long value, String field) {
    if (value < 0) {
      throw new IllegalArgumentException(field + " must not be negative");
    }
    return value;
  }

  private static Long validateNullableTimestamp(Long value, String field) {
    if (value != null && value < 0) {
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

  public String getRawOcrText() {
    return rawOcrText;
  }

  public List<String> getNormalizedTokens() {
    return normalizedTokens;
  }

  public String getAisle() {
    return aisle;
  }

  public String getBay() {
    return bay;
  }

  public float getConfidence() {
    return confidence;
  }

  public long getCreatedAt() {
    return createdAt;
  }

  public long getUpdatedAt() {
    return updatedAt;
  }

  public Long getDeletedAt() {
    return deletedAt;
  }

  public boolean isDeleted() {
    return deletedAt != null;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof AisleSign)) {
      return false;
    }
    AisleSign that = (AisleSign) o;
    return id.equals(that.id);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id);
  }
}
