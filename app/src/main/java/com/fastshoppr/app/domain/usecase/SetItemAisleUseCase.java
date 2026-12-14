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

import com.fastshoppr.app.domain.model.ItemLocation;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.time.Clock;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import javax.inject.Inject;

public final class SetItemAisleUseCase {

  private final ListItemRepository itemRepository;
  private final Clock clock;
  private final ExecutorService executor;

  @Inject
  public SetItemAisleUseCase(
      ListItemRepository itemRepository, Clock clock, ExecutorService executor) {
    this.itemRepository = itemRepository;
    this.clock = clock;
    this.executor = executor;
  }

  public CompletableFuture<ListItem> setAisle(String itemId, String aisle, String bay) {
    return CompletableFuture.supplyAsync(
        () -> {
          ListItem existing = itemRepository.getById(itemId);
          ItemLocation location = ItemLocation.of(aisle, bay);
          boolean manual = location.isPresent();
          ListItem updated =
              ListItem.builderFrom(existing)
                  .aisle(location.aisle())
                  .bay(location.bay())
                  .matchedProductName(manual ? existing.getMatchedProductName() : null)
                  .matchedProductUrl(manual ? existing.getMatchedProductUrl() : null)
                  .matchConfidence(manual ? existing.getMatchConfidence() : null)
                  .lookupStatus(location.lookupStatus())
                  .lookupSource(location.lookupSource())
                  .lookupError(null)
                  .matchCandidatesJson(null)
                  .updatedAt(clock.nowMillis())
                  .build();
          itemRepository.update(updated);
          return updated;
        },
        executor);
  }
}
