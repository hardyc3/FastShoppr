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

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Public retailer locator pages that may be shown in the branch picker WebView. */
public final class StoreLocatorPages {

  private static final List<StoreBrand> ORDER = List.of(StoreBrand.WALMART, StoreBrand.SMITHS);
  private static final String HTTPS_SCHEME = "https";
  private static final String ABOUT_BLANK = "about:blank";

  private static final Set<StoreBrand> SUPPORTED = Set.copyOf(ORDER);
  private static final Map<StoreBrand, String> LOCATOR_URLS =
      Map.of(
          StoreBrand.WALMART, "https://www.walmart.com/store/finder",
          StoreBrand.SMITHS, "https://www.smithsfoodanddrug.com/stores/search");
  private static final Map<StoreBrand, String> HOST_SUFFIXES =
      Map.of(
          StoreBrand.WALMART, "walmart.com",
          StoreBrand.SMITHS, "smithsfoodanddrug.com");

  private StoreLocatorPages() {}

  public static Set<StoreBrand> supportedBrands() {
    return SUPPORTED;
  }

  public static List<StoreBrand> brandOrder() {
    return ORDER;
  }

  public static boolean supports(StoreBrand brand) {
    return brand != null && SUPPORTED.contains(brand);
  }

  public static String locatorUrl(StoreBrand brand) {
    if (!supports(brand)) {
      throw new IllegalArgumentException("No public locator page for brand: " + brand);
    }
    String url = LOCATOR_URLS.get(brand);
    if (url == null) {
      throw new IllegalArgumentException("No public locator page for brand: " + brand);
    }
    return url;
  }

  /** Only HTTPS navigation on the selected retailer's own hosts may remain in the WebView. */
  public static boolean isAllowedNavigation(StoreBrand brand, String url) {
    if (!supports(brand) || url == null) {
      return false;
    }
    if (ABOUT_BLANK.equals(url)) {
      return true;
    }
    try {
      URI uri = URI.create(url);
      if (!HTTPS_SCHEME.equalsIgnoreCase(uri.getScheme())) {
        return false;
      }
      String host = uri.getHost();
      if (host == null) {
        return false;
      }
      host = host.toLowerCase(Locale.US);
      String suffix = HOST_SUFFIXES.get(brand);
      return suffix != null && (host.equals(suffix) || host.endsWith("." + suffix));
    } catch (IllegalArgumentException malformed) {
      return false;
    }
  }

  /** Detects retailer bot walls so the picker never asks the user to confirm a challenge page. */
  public static boolean isChallengePage(String title, String bodyText) {
    String text =
        ((title == null ? "" : title) + " " + (bodyText == null ? "" : bodyText))
            .toLowerCase(Locale.US);
    return text.contains("robot or human")
        || text.contains("are you a human")
        || text.contains("bot check")
        || text.contains("access denied")
        || text.contains("request blocked");
  }
}
