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
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.SelectedStoreRepository;
import java.util.Map;
import javax.inject.Inject;

/** Reads the stores the user has saved for aisle verification. */
public final class GetSelectedStoresUseCase {

  private final SelectedStoreRepository repository;

  @Inject
  public GetSelectedStoresUseCase(SelectedStoreRepository repository) {
    this.repository = repository;
  }

  public NearbyStore execute(StoreBrand brand) {
    return repository.getSelected(brand);
  }

  public Map<StoreBrand, NearbyStore> execute() {
    return repository.getSelected();
  }
}
