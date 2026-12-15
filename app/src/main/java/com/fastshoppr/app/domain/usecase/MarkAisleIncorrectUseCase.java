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
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.model.RejectedAisleResult;
import com.fastshoppr.app.domain.repository.AisleCacheRepository;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.RejectedAisleResultRepository;
import com.fastshoppr.app.domain.text.TextNormalizer;
import com.fastshoppr.app.domain.time.Clock;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import javax.inject.Inject;

/**
 * Marks a reported aisle wrong: invalidates shared cache, records rejection, optional manual fix.
 */
public final class MarkAisleIncorrectUseCase {

  private final ListItemRepository itemRepository;
  private final AisleCacheRepository cacheRepository;
  private final RejectedAisleResultRepository rejectionRepository;
  private final ApplyManualAisleUseCase applyManualAisleUseCase;
  private final IdGenerator idGenerator;
  private final Clock clock;
  private final ExecutorService executor;

  @Inject
  public MarkAisleIncorrectUseCase(
      ListItemRepository itemRepository,
      AisleCacheRepository cacheRepository,
      RejectedAisleResultRepository rejectionRepository,
      ApplyManualAisleUseCase applyManualAisleUseCase,
      IdGenerator idGenerator,
      Clock clock,
      ExecutorService executor) {
    this.itemRepository = itemRepository;
    this.cacheRepository = cacheRepository;
    this.rejectionRepository = rejectionRepository;
    this.applyManualAisleUseCase = applyManualAisleUseCase;
    this.idGenerator = idGenerator;
    this.clock = clock;
    this.executor = executor;
  }

  public CompletableFuture<ListItem> mark(
      String itemId, String correctedAisle, String correctedBay) {
    return CompletableFuture.supplyAsync(
        () -> {
          ListItem existing = itemRepository.getById(itemId);
          String query = queryFor(existing);
          long now = clock.nowMillis();

          boolean hasReportedResult =
              (existing.getAisle() != null && !existing.getAisle().trim().isEmpty())
                  || (existing.getBay() != null && !existing.getBay().trim().isEmpty())
                  || (existing.getMatchedProductName() != null
                      && !existing.getMatchedProductName().trim().isEmpty());
          if (query != null && !query.trim().isEmpty() && existing.getStoreId() != null) {
            if (hasReportedResult) {
              String fingerprint =
                  AisleResultFingerprint.of(
                      existing.getStoreId(),
                      query,
                      existing.getAisle(),
                      existing.getBay(),
                      existing.getMatchedProductName());
              rejectionRepository.reject(
                  new RejectedAisleResult(
                      idGenerator.newId(),
                      existing.getStoreId(),
                      query,
                      fingerprint,
                      now,
                      RejectedAisleResult.expiresAt(now),
                      null));
            }
            cacheRepository.deleteByStoreAndQuery(existing.getStoreId(), query);
          }

          boolean hasCorrection =
              (correctedAisle != null && !correctedAisle.trim().isEmpty())
                  || (correctedBay != null && !correctedBay.trim().isEmpty());
          if (hasCorrection) {
            return applyManualAisleUseCase.applyToExisting(existing, correctedAisle, correctedBay);
          }

          ListItem cleared =
              ListItem.builderFrom(existing)
                  .aisle(null)
                  .bay(null)
                  .matchedProductName(null)
                  .matchedProductUrl(null)
                  .matchConfidence(null)
                  .lookupStatus(LookupStatus.NOT_FOUND)
                  .lookupSource(null)
                  .lookupError(null)
                  .matchCandidatesJson(null)
                  .updatedAt(now)
                  .build();
          itemRepository.update(cleared);
          return cleared;
        },
        executor);
  }

  private static String queryFor(ListItem item) {
    String q = item.getNormalizedText();
    if (q == null || q.trim().isEmpty()) {
      q = TextNormalizer.normalizeForLookup(item.getDisplayName());
    }
    return q;
  }
}
