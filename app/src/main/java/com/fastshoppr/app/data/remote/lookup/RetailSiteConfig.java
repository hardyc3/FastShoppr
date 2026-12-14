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
package com.fastshoppr.app.data.remote.lookup;

import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.StoreBrand;

/** Immutable per-retailer configuration for the shared search-first HTTP lookup. */
public final class RetailSiteConfig {

  public static final RetailSiteConfig SMITHS =
      new RetailSiteConfig(
          StoreBrand.SMITHS,
          "https://www.smithsfoodanddrug.com/search?query=",
          "smithsfoodanddrug.com",
          "/p/",
          LookupSource.SMITHS_HTTP);

  public final StoreBrand brand;
  public final String searchBaseUrl;
  public final String host;
  public final String productPathToken;
  public final LookupSource source;

  private RetailSiteConfig(
      StoreBrand brand,
      String searchBaseUrl,
      String host,
      String productPathToken,
      LookupSource source) {
    this.brand = brand;
    this.searchBaseUrl = searchBaseUrl;
    this.host = host;
    this.productPathToken = productPathToken;
    this.source = source;
  }
}
