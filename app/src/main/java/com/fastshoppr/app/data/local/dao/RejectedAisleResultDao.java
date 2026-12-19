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
package com.fastshoppr.app.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;
import com.fastshoppr.app.data.local.entity.RejectedAisleResultEntity;
import java.util.List;

@Dao
public interface RejectedAisleResultDao {

  @Query(
      "SELECT * FROM rejected_lookup_results WHERE storeId = :storeId "
          + "AND normalizedQuery = :normalizedQuery AND deletedAt IS NULL AND expiresAt >= :nowMillis "
          + "ORDER BY rejectedAt DESC")
  List<RejectedAisleResultEntity> findActiveByKey(
      String storeId, String normalizedQuery, long nowMillis);

  @Query(
      "SELECT * FROM rejected_lookup_results WHERE storeId = :storeId "
          + "AND normalizedQuery = :normalizedQuery AND fingerprint = :fingerprint LIMIT 1")
  RejectedAisleResultEntity findByFingerprintIncludingDeleted(
      String storeId, String normalizedQuery, String fingerprint);

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  void upsert(RejectedAisleResultEntity row);

  @Query("DELETE FROM rejected_lookup_results WHERE id = :id")
  void deleteById(String id);

  @Query(
      "SELECT id FROM rejected_lookup_results WHERE storeId = :storeId "
          + "AND normalizedQuery = :normalizedQuery AND deletedAt IS NULL "
          + "ORDER BY rejectedAt DESC, id DESC LIMIT -1 OFFSET :keep")
  List<String> idsBeyondCap(String storeId, String normalizedQuery, int keep);

  @Transaction
  default void rejectAndCap(RejectedAisleResultEntity row, int keep) {
    RejectedAisleResultEntity existing =
        findByFingerprintIncludingDeleted(row.storeId, row.normalizedQuery, row.fingerprint);
    RejectedAisleResultEntity toSave = row;
    if (existing != null) {
      toSave =
          new RejectedAisleResultEntity(
              existing.id,
              existing.storeId,
              existing.normalizedQuery,
              existing.fingerprint,
              row.rejectedAt,
              row.expiresAt,
              existing.deletedAt);
    }
    upsert(toSave);
    for (String id : idsBeyondCap(row.storeId, row.normalizedQuery, keep)) {
      deleteById(id);
    }
  }

  @Query("DELETE FROM rejected_lookup_results WHERE expiresAt < :nowMillis")
  int deleteExpired(long nowMillis);

  @Query("DELETE FROM rejected_lookup_results WHERE storeId = :storeId")
  int deleteByStore(String storeId);

  @Query(
      "UPDATE rejected_lookup_results SET deletedAt = :deletedAt "
          + "WHERE storeId = :storeId AND deletedAt IS NULL")
  int softDeleteByStore(String storeId, long deletedAt);

  @Query(
      "UPDATE rejected_lookup_results SET deletedAt = NULL "
          + "WHERE storeId = :storeId AND deletedAt = :deletedAt")
  int restoreByStoreAndDeletedAt(String storeId, long deletedAt);

  @Query(
      "DELETE FROM rejected_lookup_results WHERE storeId IN "
          + "(SELECT id FROM stores WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff)")
  int deleteByDeletedStoresBefore(long cutoff);

  @Query("DELETE FROM rejected_lookup_results")
  void deleteAll();
}
