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

/** Lookup counts for one store section; formatted by the UI layer. */
public final class StoreLookupCounts {

  public final String storeName;
  public final OrganizingCounts counts;

  public StoreLookupCounts(String storeName, OrganizingCounts counts) {
    this.storeName = storeName;
    this.counts = counts;
  }
}
