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
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.fastshoppr.app.domain.time.Clock;
import java.util.List;
import javax.inject.Inject;

/**
 * Persists confirmed aisle-sign rows for a store. Re-photographing the same store+aisle
 * soft-deletes the prior row and creates the new row; the old version is retained 30 days.
 */
public final class SaveAisleSignsUseCase {

  private final AisleSignRepository repository;
  private final IdGenerator idGenerator;
  private final Clock clock;

  @Inject
  public SaveAisleSignsUseCase(
      AisleSignRepository repository, IdGenerator idGenerator, Clock clock) {
    this.repository = repository;
    this.idGenerator = idGenerator;
    this.clock = clock;
  }

  public void execute(String storeId, List<AisleSignCandidateDraft> drafts) {
    long now = clock.nowMillis();
    for (AisleSignCandidateDraft draft : drafts) {
      // Supersede any existing active row for the same store+aisle.
      AisleSign sign =
          new AisleSign(
              idGenerator.newId(),
              storeId,
              draft.rawOcrText(),
              draft.normalizedTokens(),
              draft.aisle(),
              draft.bay(),
              draft.confidence(),
              now,
              now,
              null);
      repository.saveReplacing(sign);
    }
  }

  /** Draft of a confirmed sign before persistence. */
  public record AisleSignCandidateDraft(
      String rawOcrText,
      List<String> normalizedTokens,
      String aisle,
      String bay,
      float confidence) {}
}
