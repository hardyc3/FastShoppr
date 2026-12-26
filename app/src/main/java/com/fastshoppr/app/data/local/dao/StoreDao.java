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

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import com.fastshoppr.app.data.local.entity.StoreEntity;
import com.fastshoppr.app.domain.model.StoreBrand;
import java.util.List;

@Dao
public interface StoreDao {

  @Query(
      "SELECT * FROM stores WHERE isArchived = 0 AND deletedAt IS NULL ORDER BY name COLLATE NOCASE ASC")
  LiveData<List<StoreEntity>> observeActive();

  @Query(
      "SELECT * FROM stores WHERE isArchived = 0 AND deletedAt IS NULL ORDER BY name COLLATE NOCASE ASC")
  List<StoreEntity> getActive();

  @Query("SELECT * FROM stores WHERE id = :id")
  StoreEntity getById(String id);

  @Query("SELECT * FROM stores WHERE id IN (:ids)")
  List<StoreEntity> getByIds(List<String> ids);

  @Query(
      "SELECT * FROM stores WHERE brand = :brand AND isArchived = 0 AND deletedAt IS NULL LIMIT 1")
  StoreEntity findActiveByBrand(StoreBrand brand);

  @Query(
      "SELECT * FROM stores WHERE deletedAt IS NOT NULL AND deletedAt >= :cutoff "
          + "ORDER BY name COLLATE NOCASE ASC")
  List<StoreEntity> getDeletedSince(long cutoff);

  @Query("SELECT * FROM stores WHERE deletedAt IS NOT NULL ORDER BY id ASC")
  List<StoreEntity> getDeleted();

  @Query("SELECT * FROM stores WHERE deletedAt IS NOT NULL AND isCustom = 1 ORDER BY id ASC")
  List<StoreEntity> getDeletedCustom();

  @Query(
      "SELECT * FROM stores WHERE isDefault = 1 AND isArchived = 0 AND deletedAt IS NULL LIMIT 1")
  StoreEntity getDefault();

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  void upsert(StoreEntity store);

  @Query("UPDATE stores SET isDefault = 0, updatedAt = :updatedAt WHERE id != :storeId")
  void clearDefaultExcept(String storeId, long updatedAt);

  @Query(
      "UPDATE stores SET isDefault = 1, updatedAt = :updatedAt "
          + "WHERE id = :storeId AND isArchived = 0 AND deletedAt IS NULL")
  int setDefault(String storeId, long updatedAt);

  @Query(
      "UPDATE stores SET isArchived = 1, updatedAt = :updatedAt "
          + "WHERE id = :storeId AND deletedAt IS NULL")
  int archive(String storeId, long updatedAt);

  @Query(
      "UPDATE stores SET isArchived = 0, updatedAt = :updatedAt "
          + "WHERE id = :storeId AND deletedAt IS NULL")
  int restore(String storeId, long updatedAt);

  @Query(
      "UPDATE stores SET deletedAt = :deletedAt, isDefault = 0, updatedAt = :deletedAt "
          + "WHERE id = :storeId AND deletedAt IS NULL")
  int softDelete(String storeId, long deletedAt);

  @Query(
      "UPDATE stores SET deletedAt = NULL, updatedAt = :updatedAt "
          + "WHERE id = :storeId AND deletedAt = :deletedAt")
  int restoreDeleted(String storeId, long deletedAt, long updatedAt);

  @Query(
      "UPDATE stores SET deletedAt = NULL, updatedAt = :updatedAt "
          + "WHERE id = :storeId AND deletedAt IS NOT NULL")
  int restoreDeletedIfPresent(String storeId, long updatedAt);

  @Query(
      "UPDATE stores SET brand = 'CUSTOM', name = 'Removed store', addressLine = NULL, city = NULL, "
          + "state = NULL, postalCode = NULL, latitude = NULL, longitude = NULL, isCustom = 1, "
          + "isDefault = 0, isArchived = 1, updatedAt = :updatedAt "
          + "WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff "
          + "AND EXISTS (SELECT 1 FROM list_items WHERE storeId = stores.id) "
          + "AND (brand != 'CUSTOM' OR name != 'Removed store' OR addressLine IS NOT NULL "
          + "OR city IS NOT NULL OR state IS NOT NULL OR postalCode IS NOT NULL "
          + "OR latitude IS NOT NULL OR longitude IS NOT NULL OR isCustom = 0 "
          + "OR isDefault = 1 OR isArchived = 0)")
  int redactExpiredWithItemReferences(long cutoff, long updatedAt);

  @Query(
      "DELETE FROM stores WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff "
          + "AND NOT EXISTS (SELECT 1 FROM list_items WHERE storeId = stores.id) "
          + "AND NOT EXISTS (SELECT 1 FROM aisle_cache WHERE storeId = stores.id) "
          + "AND NOT EXISTS (SELECT 1 FROM aisle_signs WHERE storeId = stores.id) "
          + "AND NOT EXISTS (SELECT 1 FROM rejected_lookup_results WHERE storeId = stores.id)")
  int purgeDeletedBefore(long cutoff);
}
