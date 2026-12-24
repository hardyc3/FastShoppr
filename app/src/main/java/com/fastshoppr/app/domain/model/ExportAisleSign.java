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

/** Transient active confirmed sign for exchange. Excludes IDs and timestamps. */
public final class ExportAisleSign {

  private static final int MAX_TEXT = 2000;
  private static final int MAX_AISLE = 32;

  public String aisle;
  public String bay;
  public String rawOcrText;
  public String normalizedTokensJson;
  public Float confidence;

  public ExportAisleSign() {}

  public ExportAisleSign(
      String aisle, String bay, String rawOcrText, String normalizedTokensJson, Float confidence) {
    this.aisle = aisle;
    this.bay = bay;
    this.rawOcrText = rawOcrText;
    this.normalizedTokensJson = normalizedTokensJson;
    this.confidence = confidence;
  }

  public void validate() {
    aisle = requireText(aisle, "aisle", MAX_AISLE);
    bay = normalizeOptional(bay, "bay", MAX_AISLE);
    rawOcrText = requireText(rawOcrText, "rawOcrText", MAX_TEXT);
    normalizedTokensJson = requireText(normalizedTokensJson, "normalizedTokensJson", MAX_TEXT);
    if (!normalizedTokensJson.startsWith("[") || !normalizedTokensJson.endsWith("]")) {
      throw new IllegalArgumentException("normalizedTokensJson must be a JSON array");
    }
    try {
      com.google.gson.JsonElement parsed =
          com.google.gson.JsonParser.parseString(normalizedTokensJson);
      if (!parsed.isJsonArray()) {
        throw new IllegalArgumentException("normalizedTokensJson must be a JSON array");
      }
      for (com.google.gson.JsonElement element : parsed.getAsJsonArray()) {
        if (element == null
            || !element.isJsonPrimitive()
            || !element.getAsJsonPrimitive().isString()) {
          throw new IllegalArgumentException("normalizedTokensJson must contain strings");
        }
      }
    } catch (IllegalArgumentException e) {
      throw e;
    } catch (RuntimeException e) {
      throw new IllegalArgumentException("normalizedTokensJson must be a JSON array");
    }
    if (confidence == null || confidence < 0f || confidence > 1f) {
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
