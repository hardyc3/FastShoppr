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
