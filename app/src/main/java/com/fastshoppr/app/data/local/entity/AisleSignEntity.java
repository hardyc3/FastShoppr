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
package com.fastshoppr.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "aisle_signs",
    foreignKeys =
        @ForeignKey(
            entity = StoreEntity.class,
            parentColumns = "id",
            childColumns = "storeId",
            onDelete = ForeignKey.RESTRICT),
    indices = {@Index(value = {"storeId", "deletedAt", "aisle"})})
public final class AisleSignEntity {

  @PrimaryKey @NonNull public final String id;

  @NonNull public final String storeId;

  @NonNull public final String rawOcrText;

  @NonNull public final String normalizedTokensJson;

  @NonNull public final String aisle;

  @Nullable public final String bay;

  public final float confidence;

  public final long createdAt;

  public final long updatedAt;

  @Nullable public final Long deletedAt;

  public AisleSignEntity(
      @NonNull String id,
      @NonNull String storeId,
      @NonNull String rawOcrText,
      @NonNull String normalizedTokensJson,
      @NonNull String aisle,
      @Nullable String bay,
      float confidence,
      long createdAt,
      long updatedAt,
      @Nullable Long deletedAt) {
    this.id = id;
    this.storeId = storeId;
    this.rawOcrText = rawOcrText;
    this.normalizedTokensJson = normalizedTokensJson;
    this.aisle = aisle;
    this.bay = bay;
    this.confidence = confidence;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.deletedAt = deletedAt;
  }
}
