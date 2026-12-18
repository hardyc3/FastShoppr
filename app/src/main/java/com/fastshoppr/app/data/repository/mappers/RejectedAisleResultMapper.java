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
package com.fastshoppr.app.data.repository.mappers;

import com.fastshoppr.app.data.local.entity.RejectedAisleResultEntity;
import com.fastshoppr.app.domain.model.RejectedAisleResult;

public final class RejectedAisleResultMapper {

  private RejectedAisleResultMapper() {}

  public static RejectedAisleResult toDomain(RejectedAisleResultEntity entity) {
    return new RejectedAisleResult(
        entity.id,
        entity.storeId,
        entity.normalizedQuery,
        entity.fingerprint,
        entity.rejectedAt,
        entity.expiresAt,
        entity.deletedAt);
  }

  public static RejectedAisleResultEntity toEntity(RejectedAisleResult value) {
    return new RejectedAisleResultEntity(
        value.getId(),
        value.getStoreId(),
        value.getNormalizedQuery(),
        value.getFingerprint(),
        value.getRejectedAt(),
        value.getExpiresAt(),
        value.getDeletedAt());
  }
}
