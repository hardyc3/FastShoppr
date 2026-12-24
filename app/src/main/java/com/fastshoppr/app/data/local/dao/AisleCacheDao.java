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
import com.fastshoppr.app.data.local.entity.AisleCacheEntity;
import java.util.List;

@Dao
public interface AisleCacheDao {

  @Query(
      "SELECT * FROM aisle_cache WHERE storeId = :storeId "
          + "AND normalizedQuery = :normalizedQuery LIMIT 1")
  AisleCacheEntity find(String storeId, String normalizedQuery);

  @Query("SELECT * FROM aisle_cache WHERE storeId = :storeId AND source = :source")
  java.util.List<AisleCacheEntity> getByStoreAndSource(
      String storeId, com.fastshoppr.app.domain.model.LookupSource source);

  @Query("SELECT * FROM aisle_cache WHERE storeId IN (:storeIds) AND source = :source")
  java.util.List<AisleCacheEntity> getByStoreIdsAndSource(
      java.util.List<String> storeIds, com.fastshoppr.app.domain.model.LookupSource source);

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  void upsert(AisleCacheEntity cache);

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  void upsertAll(List<AisleCacheEntity> rows);

  @Query("DELETE FROM aisle_cache WHERE id = :id")
  int deleteById(String id);

  @Query("DELETE FROM aisle_cache WHERE storeId = :storeId")
  int deleteByStore(String storeId);

  @Query("DELETE FROM aisle_cache WHERE storeId = :storeId AND normalizedQuery = :normalizedQuery")
  int deleteByStoreAndQuery(String storeId, String normalizedQuery);

  @Query(
      "DELETE FROM aisle_cache WHERE storeId IN "
          + "(SELECT id FROM stores WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff)")
  int deleteByDeletedStoresBefore(long cutoff);

  @Query("DELETE FROM aisle_cache WHERE expiresAt < :nowMillis")
  int deleteExpired(long nowMillis);
}
