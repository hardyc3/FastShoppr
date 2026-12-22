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

/** Transient export field set. IDs, timestamps, candidates, and lookup metadata are excluded. */
public final class ExportListItem {

  private static final int MAX_TEXT_LENGTH = 200;

  public String rawText;
  public String displayName;
  public String normalizedText;
  public String storeId;
  public String targetDate;
  public String quantity;
  public String aisle;
  public String bay;
  public String matchedProductName;
  public boolean isChecked;

  public ExportListItem() {}

  public ExportListItem(
      String rawText,
      String displayName,
      String normalizedText,
      String storeId,
      String targetDate,
      String quantity,
      String aisle,
      String bay,
      String matchedProductName,
      boolean isChecked) {
    this.rawText = rawText;
    this.displayName = displayName;
    this.normalizedText = normalizedText;
    this.storeId = storeId;
    this.targetDate = targetDate;
    this.quantity = quantity;
    this.aisle = aisle;
    this.bay = bay;
    this.matchedProductName = matchedProductName;
    this.isChecked = isChecked;
  }

  public static ExportListItem from(ListItem item) {
    return new ExportListItem(
        item.getRawText(),
        item.getDisplayName(),
        item.getNormalizedText(),
        item.getStoreId(),
        item.getTargetDate().toString(),
        item.getQuantity(),
        item.getAisle(),
        item.getBay(),
        item.getMatchedProductName(),
        item.isChecked());
  }

  public void validate(String expectedStoreId) {
    requireText(rawText, "rawText", MAX_TEXT_LENGTH);
    requireText(displayName, "displayName", MAX_TEXT_LENGTH);
    requirePresentText(normalizedText, "normalizedText", MAX_TEXT_LENGTH);
    requireText(storeId, "storeId", 200);
    requireText(targetDate, "targetDate", 32);
    quantity = normalizeOptional(quantity, "quantity", 64);
    aisle = normalizeOptional(aisle, "aisle", 32);
    bay = normalizeOptional(bay, "bay", 32);
    matchedProductName =
        normalizeOptional(matchedProductName, "matchedProductName", MAX_TEXT_LENGTH);
    if (!storeId.equals(expectedStoreId)) {
      throw new IllegalArgumentException("Item storeId does not match its store group");
    }
    ExchangeDates.parse(targetDate);
  }

  private static void requireText(String value, String field, int maxLength) {
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalArgumentException(field + " must not be blank");
    }
    if (value.length() > maxLength) {
      throw new IllegalArgumentException(field + " is too long");
    }
  }

  private static void requirePresentText(String value, String field, int maxLength) {
    if (value == null) {
      throw new IllegalArgumentException(field + " must not be null");
    }
    if (value.length() > maxLength) {
      throw new IllegalArgumentException(field + " is too long");
    }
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
