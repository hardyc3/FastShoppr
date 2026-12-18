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
package com.fastshoppr.app.domain.usecase;

import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.text.TextNormalizer;

/** Single query-key resolver for cache/rejection lookups. */
public final class LookupAisleQuery {

  private LookupAisleQuery() {}

  public static String normalize(ListItem item) {
    if (item == null) {
      return "";
    }
    String q = item.getNormalizedText();
    if (q == null || q.trim().isEmpty()) {
      q = TextNormalizer.normalizeForLookup(item.getDisplayName());
    }
    return q == null ? "" : q.trim();
  }
}
