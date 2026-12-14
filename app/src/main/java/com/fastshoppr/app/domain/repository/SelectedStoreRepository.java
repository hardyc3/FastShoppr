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
package com.fastshoppr.app.domain.repository;

import com.fastshoppr.app.domain.model.NearbyStore;
import com.fastshoppr.app.domain.model.StoreBrand;
import java.util.Map;

/** Persists the user's chosen physical store for each supported brand. */
public interface SelectedStoreRepository {

  NearbyStore getSelected(StoreBrand brand);

  Map<StoreBrand, NearbyStore> getSelected();

  void select(NearbyStore store);

  void clear(StoreBrand brand);
}
