/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.usecase;

import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.fastshoppr.app.domain.time.Clock;
import javax.inject.Inject;

/** Soft-deletes a single aisle sign. It is retained 30 days and purged by maintenance. */
public final class DeleteAisleSignUseCase {

  private final AisleSignRepository repository;
  private final Clock clock;

  @Inject
  public DeleteAisleSignUseCase(AisleSignRepository repository, Clock clock) {
    this.repository = repository;
    this.clock = clock;
  }

  public void execute(String signId) {
    AisleSign sign = repository.getById(signId);
    if (sign == null || sign.isDeleted()) {
      return;
    }
    repository.softDelete(signId, clock.nowMillis());
  }
}
