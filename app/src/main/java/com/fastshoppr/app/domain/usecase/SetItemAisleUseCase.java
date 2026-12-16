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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import javax.inject.Inject;

public final class SetItemAisleUseCase {

  private final ApplyManualAisleUseCase applyManualAisleUseCase;
  private final ExecutorService executor;

  @Inject
  public SetItemAisleUseCase(
      ApplyManualAisleUseCase applyManualAisleUseCase, ExecutorService executor) {
    this.applyManualAisleUseCase = applyManualAisleUseCase;
    this.executor = executor;
  }

  public CompletableFuture<ListItem> setAisle(String itemId, String aisle, String bay) {
    return CompletableFuture.supplyAsync(
        () -> applyManualAisleUseCase.apply(itemId, aisle, bay), executor);
  }
}
