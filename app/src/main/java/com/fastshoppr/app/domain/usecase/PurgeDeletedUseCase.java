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

import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.time.Clock;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import javax.inject.Inject;

public final class PurgeDeletedUseCase {

  public static final Duration RETENTION = Duration.ofDays(30);

  private final ShoppingListRepository listRepository;
  private final StoreRepository storeRepository;
  private final Clock clock;
  private final ExecutorService executor;

  @Inject
  public PurgeDeletedUseCase(
      ShoppingListRepository listRepository,
      StoreRepository storeRepository,
      Clock clock,
      ExecutorService executor) {
    this.listRepository = listRepository;
    this.storeRepository = storeRepository;
    this.clock = clock;
    this.executor = executor;
  }

  public CompletableFuture<Integer> purgeExpired() {
    return CompletableFuture.supplyAsync(
        () -> {
          long cutoff = clock.nowMillis() - RETENTION.toMillis();
          return listRepository.purgeDeletedBefore(cutoff)
              + storeRepository.purgeDeletedBefore(cutoff);
        },
        executor);
  }
}
