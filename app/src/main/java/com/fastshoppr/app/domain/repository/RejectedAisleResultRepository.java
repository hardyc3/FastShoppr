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

import com.fastshoppr.app.domain.model.RejectedAisleResult;
import java.util.List;

public interface RejectedAisleResultRepository {

  List<RejectedAisleResult> findActiveByKey(String storeId, String normalizedQuery, long nowMillis);

  /** Adds or refreshes a rejection fingerprint; enforces per-key cap. */
  void reject(RejectedAisleResult rejection);

  /** Removes expired rows. Returns count removed. */
  int deleteExpired(long nowMillis);

  void deleteByStore(String storeId);

  void softDeleteByStore(String storeId, long deletedAt);

  void restoreByStoreAndDeletedAt(String storeId, long deletedAt);

  void deleteAll();
}
