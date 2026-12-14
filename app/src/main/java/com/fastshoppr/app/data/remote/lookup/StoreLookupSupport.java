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

import com.fastshoppr.app.domain.model.StoreBrand;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Verified lookup capability for each supported brand.
 *
 * <p>Walmart keeps its foreground WebView path. Smiths uses the shared search-first HTTP path:
 * search the public site, open the first matching product, then parse the visible aisle. Target,
 * Home Depot, and Lowe's were removed after live verification (D-056 and D-059). Custom stores
 * remain manual-only.
 */
@Singleton
public final class StoreLookupSupport {

  private static final Map<StoreBrand, Mode> MODES =
      Map.of(
          StoreBrand.WALMART, Mode.ENABLED,
          StoreBrand.SMITHS, Mode.ENABLED,
          StoreBrand.CUSTOM, Mode.MANUAL_ONLY);

  public enum Mode {
    ENABLED,
    MANUAL_ONLY
  }

  public static final class Decision {
    public final Mode mode;

    private Decision(Mode mode) {
      this.mode = mode;
    }
  }

  @Inject
  public StoreLookupSupport() {}

  public Decision forBrand(StoreBrand brand) {
    if (brand == null) {
      return new Decision(Mode.MANUAL_ONLY);
    }
    Mode mode = MODES.get(brand);
    return new Decision(mode == null ? Mode.MANUAL_ONLY : mode);
  }
}
