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
import androidx.room.Update;
import com.fastshoppr.app.data.local.entity.AisleSignEntity;
import java.util.List;

@Dao
public interface AisleSignDao {

  @Query(
      "SELECT * FROM aisle_signs WHERE storeId = :storeId AND deletedAt IS NULL "
          + "ORDER BY aisle COLLATE NOCASE ASC")
  LiveData<List<AisleSignEntity>> observeActiveByStore(String storeId);

  @Query(
      "SELECT * FROM aisle_signs WHERE storeId = :storeId AND deletedAt IS NULL "
          + "ORDER BY aisle COLLATE NOCASE ASC")
  List<AisleSignEntity> getActiveByStore(String storeId);

  @Query(
      "SELECT * FROM aisle_signs WHERE storeId IN (:storeIds) AND deletedAt IS NULL "
          + "ORDER BY storeId ASC, aisle COLLATE NOCASE ASC")
  List<AisleSignEntity> getActiveByStoreIds(List<String> storeIds);

  @Query("SELECT * FROM aisle_signs WHERE id = :id")
  AisleSignEntity getById(String id);

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  void insert(AisleSignEntity sign);

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  void insertAll(List<AisleSignEntity> signs);

  @Update
  int update(AisleSignEntity sign);

  @Query(
      "UPDATE aisle_signs SET deletedAt = :deletedAt, updatedAt = :deletedAt "
          + "WHERE storeId = :storeId AND aisle = :aisle AND deletedAt IS NULL")
  int softDeleteByStoreAndAisle(String storeId, String aisle, long deletedAt);

  @Query(
      "UPDATE aisle_signs SET deletedAt = :deletedAt, updatedAt = :deletedAt "
          + "WHERE id = :id AND deletedAt IS NULL")
  int softDelete(String id, long deletedAt);

  @Query(
      "UPDATE aisle_signs SET deletedAt = :deletedAt, updatedAt = :deletedAt "
          + "WHERE storeId = :storeId AND deletedAt IS NULL")
  int softDeleteByStore(String storeId, long deletedAt);

  @Query(
      "UPDATE aisle_signs SET deletedAt = NULL, updatedAt = :updatedAt "
          + "WHERE storeId = :storeId AND deletedAt = :deletedAt")
  int restoreByStoreAndDeletedAt(String storeId, long deletedAt, long updatedAt);

  @Query(
      "UPDATE aisle_signs SET deletedAt = NULL, updatedAt = :updatedAt "
          + "WHERE id = :id AND deletedAt IS NOT NULL")
  int restore(String id, long updatedAt);

  @Query("DELETE FROM aisle_signs WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff")
  int purgeDeletedBefore(long cutoff);

  @Query("DELETE FROM aisle_signs WHERE storeId = :storeId")
  int deleteByStore(String storeId);

  @Query("DELETE FROM aisle_signs")
  void deleteAll();
}
