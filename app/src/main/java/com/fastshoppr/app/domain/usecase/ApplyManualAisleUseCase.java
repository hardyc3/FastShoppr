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

import com.fastshoppr.app.domain.id.IdGenerator;
import com.fastshoppr.app.domain.model.AisleCache;
import com.fastshoppr.app.domain.model.ItemLocation;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.repository.AisleCacheRepository;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.text.TextNormalizer;
import com.fastshoppr.app.domain.time.Clock;
import javax.inject.Inject;

/** Single write path for manual aisle saves. Writes MANUAL cache row when location present. */
public final class ApplyManualAisleUseCase {

  private final ListItemRepository itemRepository;
  private final AisleCacheRepository cacheRepository;
  private final Clock clock;
  private final IdGenerator idGenerator;

  @Inject
  public ApplyManualAisleUseCase(
      ListItemRepository itemRepository,
      AisleCacheRepository cacheRepository,
      Clock clock,
      IdGenerator idGenerator) {
    this.itemRepository = itemRepository;
    this.cacheRepository = cacheRepository;
    this.clock = clock;
    this.idGenerator = idGenerator;
  }

  public ListItem apply(String itemId, String aisle, String bay) {
    ListItem existing = itemRepository.getById(itemId);
    return applyToExisting(existing, aisle, bay);
  }

  /** Applies manual aisle to an already-loaded item and persists item+cache. */
  public ListItem applyToExisting(ListItem existing, String aisle, String bay) {
    ItemLocation location = ItemLocation.of(aisle, bay);
    boolean manual = location.isPresent();
    long now = clock.nowMillis();
    ListItem updated =
        ListItem.builderFrom(existing)
            .aisle(location.aisle())
            .bay(location.bay())
            .matchedProductName(null)
            .matchedProductUrl(null)
            .matchConfidence(null)
            .lookupStatus(manual ? LookupStatus.FOUND : LookupStatus.PENDING)
            .lookupSource(manual ? LookupSource.MANUAL : null)
            .lookupError(null)
            .matchCandidatesJson(null)
            .updatedAt(now)
            .build();
    itemRepository.update(updated);
    if (manual) {
      String query = queryFor(updated);
      if (query != null && !query.trim().isEmpty() && updated.getStoreId() != null) {
        AisleCache existingCache = cacheRepository.find(updated.getStoreId(), query);
        String id = existingCache != null ? existingCache.getId() : idGenerator.newId();
        cacheRepository.put(
            new AisleCache(
                id,
                updated.getStoreId(),
                query,
                updated.getAisle(),
                updated.getBay(),
                updated.getMatchedProductName(),
                updated.getMatchedProductUrl(),
                updated.getMatchConfidence(),
                LookupSource.MANUAL,
                now,
                AisleCache.expiresAt(now)));
      }
    }
    return updated;
  }

  static String queryFor(ListItem item) {
    String q = item.getNormalizedText();
    if (q == null || q.trim().isEmpty()) {
      q = TextNormalizer.normalizeForLookup(item.getDisplayName());
    }
    return q;
  }
}
