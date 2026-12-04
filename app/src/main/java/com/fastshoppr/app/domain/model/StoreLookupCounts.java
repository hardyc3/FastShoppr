/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.model;

/** Lookup counts for one store section; formatted by the UI layer. */
public final class StoreLookupCounts {

  public final String storeName;
  public final OrganizingCounts counts;

  public StoreLookupCounts(String storeName, OrganizingCounts counts) {
    this.storeName = storeName;
    this.counts = counts;
  }
}
