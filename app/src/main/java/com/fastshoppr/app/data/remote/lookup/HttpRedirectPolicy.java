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

import java.util.Locale;
import okhttp3.HttpUrl;

/** Keeps public retailer lookups on HTTPS within the original host family. */
public final class HttpRedirectPolicy {

  /** Reverse proxies commonly add one hop; more than this is treated as a lookup failure. */
  public static final int MAX_REDIRECTS = 3;

  private static final String HTTPS_SCHEME = "https";

  private HttpRedirectPolicy() {}

  /**
   * Returns true when {@code redirected} stays on HTTPS and within {@code original}'s host family.
   */
  public static boolean isAllowed(HttpUrl original, HttpUrl redirected) {
    if (original == null || redirected == null || !HTTPS_SCHEME.equals(redirected.scheme())) {
      return false;
    }
    String originalHost = original.host().toLowerCase(Locale.US);
    String redirectedHost = redirected.host().toLowerCase(Locale.US);
    return originalHost.equals(redirectedHost)
        || redirectedHost.endsWith("." + originalHost)
        || originalHost.endsWith("." + redirectedHost);
  }
}
