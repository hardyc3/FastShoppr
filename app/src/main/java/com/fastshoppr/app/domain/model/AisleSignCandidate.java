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
import java.util.Objects;

/**
 * A single detected aisle sign awaiting user confirmation. Holds the raw OCR text and a proposed
 * aisle/category split before it is persisted as an {@link AisleSign}.
 */
public final class AisleSignCandidate {

  private final String rawOcrText;
  private final String categoryText;
  private final String aisle;
  private final String bay;
  private final float confidence;

  public AisleSignCandidate(String rawOcrText, String categoryText, String aisle, String bay) {
    this(rawOcrText, categoryText, aisle, bay, 1.0f);
  }

  public AisleSignCandidate(
      String rawOcrText, String categoryText, String aisle, String bay, float confidence) {
    this.rawOcrText = requireText(rawOcrText, "raw OCR text");
    this.categoryText = TextNormalizer.trimToNull(categoryText);
    this.aisle = TextNormalizer.trimToNull(aisle);
    this.bay = TextNormalizer.trimToNull(bay);
    if (!Float.isFinite(confidence) || confidence < 0.0f || confidence > 1.0f) {
      throw new IllegalArgumentException("confidence must be between 0 and 1");
    }
    this.confidence = confidence;
  }

  private static String requireText(String value, String field) {
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalArgumentException(field + " must not be blank");
    }
    return value.trim();
  }

  public String getRawOcrText() {
    return rawOcrText;
  }

  public String getCategoryText() {
    return categoryText;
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

  public boolean canSave() {
    return aisle != null;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof AisleSignCandidate)) {
      return false;
    }
    AisleSignCandidate that = (AisleSignCandidate) o;
    return Float.compare(confidence, that.confidence) == 0
        && rawOcrText.equals(that.rawOcrText)
        && Objects.equals(categoryText, that.categoryText)
        && Objects.equals(aisle, that.aisle)
        && Objects.equals(bay, that.bay);
  }

  @Override
  public int hashCode() {
    return Objects.hash(rawOcrText, categoryText, aisle, bay, confidence);
  }
}
