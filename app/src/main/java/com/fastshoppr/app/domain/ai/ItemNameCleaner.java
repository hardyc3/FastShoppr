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
import com.fastshoppr.app.domain.model.CleanItemRequest;
import com.fastshoppr.app.domain.model.CleanItemResult;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Produces optional, user-confirmed suggestions for a shopping-list item name. */
public interface ItemNameCleaner {

  CompletableFuture<AiAvailability> availability();

  CompletableFuture<CleanItemResult> clean(CleanItemRequest request);

  /** Downloads the on-device model after an explicit user action. */
  default CompletableFuture<Void> downloadModel(Consumer<Long> progressBytes) {
    CompletableFuture<Void> unsupported = new CompletableFuture<>();
    unsupported.completeExceptionally(
        new UnsupportedOperationException("This cleaner has no downloadable model"));
    return unsupported;
  }

  void close();
}
