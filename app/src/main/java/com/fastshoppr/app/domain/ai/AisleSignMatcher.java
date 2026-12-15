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
package com.fastshoppr.app.domain.ai;

import com.fastshoppr.app.domain.model.AiAvailability;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.AisleSignMatch;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Bounded on-device AI port for matching an item to a store's confirmed aisle signs.
 * Implementations run only while a foreground screen owns the caller and must be cancellable.
 */
public interface AisleSignMatcher {

  CompletableFuture<AiAvailability> availability();

  /**
   * Matches {@code itemText} against the supplied {@code signs}. Returns a confident match or
   * {@code NoMatch}. Falls back to deterministic matching when AI is disabled, unavailable, or
   * cancelled.
   */
  CompletableFuture<AisleSignMatch> match(String itemText, List<AisleSign> signs);

  void close();
}
