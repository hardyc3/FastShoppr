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
    tableName = "rejected_lookup_results",
    foreignKeys =
        @ForeignKey(
            entity = StoreEntity.class,
            parentColumns = "id",
            childColumns = "storeId",
            onDelete = ForeignKey.RESTRICT),
    indices = {
      @Index(
          value = {"storeId", "normalizedQuery", "fingerprint"},
          unique = true),
      @Index(value = {"storeId", "normalizedQuery", "deletedAt", "expiresAt", "rejectedAt"}),
      @Index(value = {"expiresAt"})
    })
public final class RejectedAisleResultEntity {

  @PrimaryKey @NonNull public final String id;
  @NonNull public final String storeId;
  @NonNull public final String normalizedQuery;
  @NonNull public final String fingerprint;
  public final long rejectedAt;
  public final long expiresAt;
  @Nullable public final Long deletedAt;

  public RejectedAisleResultEntity(
      @NonNull String id,
      @NonNull String storeId,
      @NonNull String normalizedQuery,
      @NonNull String fingerprint,
      long rejectedAt,
      long expiresAt,
      @Nullable Long deletedAt) {
    this.id = id;
    this.storeId = storeId;
    this.normalizedQuery = normalizedQuery;
    this.fingerprint = fingerprint;
    this.rejectedAt = rejectedAt;
    this.expiresAt = expiresAt;
    this.deletedAt = deletedAt;
  }
}
