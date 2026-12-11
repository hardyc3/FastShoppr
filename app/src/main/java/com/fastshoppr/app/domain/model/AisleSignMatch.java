/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.model;

/** Result of matching an item against a store's confirmed aisle-sign corpus. */
public sealed interface AisleSignMatch
    permits AisleSignMatch.Matched, AisleSignMatch.NoMatch, AisleSignMatch.Unavailable {

  /**
   * A confident sign match: {@code signId}, resolved {@code aisle}, optional {@code bay},
   * confidence.
   */
  record Matched(String signId, String aisle, String bay, float confidence, boolean aiGenerated)
      implements AisleSignMatch {

    public Matched(String signId, String aisle, String bay, float confidence) {
      this(signId, aisle, bay, confidence, false);
    }
  }

  /** No sign matched the item; aisle is unresolved. */
  record NoMatch() implements AisleSignMatch {}

  /** Sign matching could not run (AI unavailable/disabled, backgrounded, or cancelled). */
  record Unavailable() implements AisleSignMatch {}
}
