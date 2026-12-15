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

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Runtime gates for store lookup integrations.
 *
 * <p>Smiths uses the shared search-first HTTP path (D-055). Walmart lookups remain user-initiated
 * and foreground-only; this config only gates automated integrations.
 */
@Singleton
public class LookupConfig {

  @Inject
  public LookupConfig() {}

  /** The search-first retail path is enabled; 403/429 and challenge pages still stop the run. */
  public boolean isRetailHttpEnabled() {
    return true;
  }
}
