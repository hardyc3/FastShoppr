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
package com.fastshoppr.app.domain.repository;

import com.fastshoppr.app.domain.lookup.StoreLookupResult;
import com.fastshoppr.app.domain.model.AisleCache;
import com.fastshoppr.app.domain.model.ListItem;

/** Cache-first lookup orchestration for a single item. */
public interface AisleLookupRepository {

  LookupOutcome lookupItem(String itemId, boolean forceRefresh);

  /** Foreground lookup variant may use opt-in on-device sign inference. */
  default LookupOutcome lookupItem(String itemId, boolean forceRefresh, boolean foreground) {
    return lookupItem(itemId, forceRefresh);
  }

  /** Applies a sign-only foreground preflight; returns true when a confirmed sign resolved it. */
  default boolean matchAisleSign(String itemId, boolean foreground) {
    return false;
  }

  /** Cancels any opt-in foreground sign inference owned by the current UI flow. */
  default void cancelAisleSignMatching() {}

  /**
   * Applies a user-confirmed candidate selected from a {@code Multiple} result. Enforces the
   * manual-override invariant: a value the user entered manually is never overwritten.
   *
   * @return the updated item, or the unchanged item when the item is manual or missing
   */
  ListItem applyCandidate(String itemId, StoreLookupResult.Found candidate);

  final class LookupOutcome {
    public final ListItem item;
    public final AisleCache cacheEntry; // may be stale when offline/expired
    public final boolean fromCache;
    public final boolean stale;
    public final boolean blocked;
    public final StoreLookupResult result;

    public LookupOutcome(
        ListItem item,
        AisleCache cacheEntry,
        boolean fromCache,
        boolean stale,
        boolean blocked,
        StoreLookupResult result) {
      this.item = item;
      this.cacheEntry = cacheEntry;
      this.fromCache = fromCache;
      this.stale = stale;
      this.blocked = blocked;
      this.result = result;
    }

    public static LookupOutcome fromCache(
        ListItem item, AisleCache cacheEntry, StoreLookupResult result) {
      return new LookupOutcome(item, cacheEntry, true, false, false, result);
    }

    public static LookupOutcome fromStaleCache(
        ListItem item, AisleCache cacheEntry, StoreLookupResult result) {
      return new LookupOutcome(item, cacheEntry, true, true, false, result);
    }

    public static LookupOutcome fromNetwork(
        ListItem item, AisleCache cacheEntry, StoreLookupResult result) {
      return new LookupOutcome(item, cacheEntry, false, false, false, result);
    }

    public static LookupOutcome blocked(ListItem item, StoreLookupResult result) {
      return new LookupOutcome(item, null, false, false, true, result);
    }

    public static LookupOutcome unchanged(ListItem item, StoreLookupResult result) {
      return new LookupOutcome(item, null, false, false, false, result);
    }
  }
}
