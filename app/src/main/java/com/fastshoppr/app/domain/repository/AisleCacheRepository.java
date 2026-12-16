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

import com.fastshoppr.app.domain.model.AisleCache;

public interface AisleCacheRepository {

  AisleCache find(String storeId, String normalizedQuery);

  void put(AisleCache cache);

  void delete(String id);

  void deleteByStore(String storeId);

  /** Deletes the active cache row for a key. Returns rows deleted. */
  int deleteByStoreAndQuery(String storeId, String normalizedQuery);

  int deleteExpired(long nowMillis);
}
