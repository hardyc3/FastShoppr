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

/** Transient store descriptor for exchange. Excludes IDs and timestamps. */
public final class ExportStore {

  private static final int MAX_NAME = 200;
  private static final int MAX_FIELD = 200;

  public String name;
  public String brand;
  public Boolean isCustom;
  public Boolean isDefault;
  public Boolean isArchived;
  public String addressLine;
  public String city;
  public String state;
  public String postalCode;

  public ExportStore() {}

  public ExportStore(
      String name,
      String brand,
      Boolean isCustom,
      Boolean isDefault,
      Boolean isArchived,
      String addressLine,
      String city,
      String state,
      String postalCode) {
    this.name = name;
    this.brand = brand;
    this.isCustom = isCustom;
    this.isDefault = isDefault;
    this.isArchived = isArchived;
    this.addressLine = addressLine;
    this.city = city;
    this.state = state;
    this.postalCode = postalCode;
  }

  public static ExportStore from(Store store) {
    return new ExportStore(
        store.getName(),
        store.getBrand().name(),
        store.isCustom(),
        store.isDefault(),
        store.isArchived(),
        store.getAddressLine(),
        store.getCity(),
        store.getState(),
        store.getPostalCode());
  }

  public void validate() {
    requireText(name, "name", MAX_NAME);
    requireText(brand, "brand", 64);
    StoreBrand.valueOf(brand);
    if (isCustom == null || isDefault == null || isArchived == null) {
      throw new IllegalArgumentException("Store flags must not be null");
    }
    addressLine = normalizeOptional(addressLine, "addressLine", MAX_FIELD);
    city = normalizeOptional(city, "city", MAX_FIELD);
    state = normalizeOptional(state, "state", MAX_FIELD);
    postalCode = normalizeOptional(postalCode, "postalCode", MAX_FIELD);
  }

  private static void requireText(String value, String field, int maxLength) {
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalArgumentException(field + " must not be blank");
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
