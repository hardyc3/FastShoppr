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

import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.observation.Observable;
import java.util.List;

/** Domain-owned CRUD and restore for confirmed aisle signs. */
public interface AisleSignRepository {

  Observable<List<AisleSign>> observeActiveByStore(String storeId);

  List<AisleSign> getActiveByStore(String storeId);

  AisleSign getById(String id);

  /** Inserts a new sign row. */
  void save(AisleSign sign);

  /** Atomically supersedes an active row for the same store+aisle and saves the replacement. */
  void saveReplacing(AisleSign sign);

  void update(AisleSign sign);

  /** Soft-deletes the active sign for the same store+aisle so a re-capture supersedes it. */
  void softDeleteByStoreAndAisle(String storeId, String aisle, long deletedAt);

  void softDelete(String id, long deletedAt);

  /** Soft-deletes every active sign for a store using the store's deletion timestamp. */
  void softDeleteByStore(String storeId, long deletedAt);

  /** Restores only signs deleted with the given store deletion timestamp. */
  void restoreByStore(String storeId, long deletedAt, long updatedAt);

  /** Restores a soft-deleted sign within the 30-day window. No-op when not deleted. */
  void restore(String id, long updatedAt);

  /** Clears every sign for a store (used when a store is soft-deleted or purged). */
  void deleteByStore(String storeId);

  /** Hard-deletes signs older than the 30-day restore window. Returns rows removed. */
  int purgeDeletedBefore(long cutoffMillis);
}
