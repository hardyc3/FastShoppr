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

import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import javax.inject.Inject;

public final class CreateListUseCase {

  private final ShoppingListRepository listRepository;
  private final ExecutorService executor;

  @Inject
  public CreateListUseCase(ShoppingListRepository listRepository, ExecutorService executor) {
    this.listRepository = listRepository;
    this.executor = executor;
  }

  public CompletableFuture<ShoppingList> create(
      LocalDate shoppingDate, String name, String scheduleId, boolean isAutoCreated) {
    return CompletableFuture.supplyAsync(
        () -> listRepository.getOrCreate(shoppingDate, name, scheduleId, isAutoCreated), executor);
  }
}
