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

import com.fastshoppr.app.domain.model.NearbyStore;
import com.fastshoppr.app.domain.repository.SelectedStoreRepository;
import javax.inject.Inject;

/** Saves the branch the user confirmed for a brand. */
public final class SaveSelectedStoreUseCase {

  private final SelectedStoreRepository repository;

  @Inject
  public SaveSelectedStoreUseCase(SelectedStoreRepository repository) {
    this.repository = repository;
  }

  public void execute(NearbyStore store) {
    repository.select(store);
  }
}
