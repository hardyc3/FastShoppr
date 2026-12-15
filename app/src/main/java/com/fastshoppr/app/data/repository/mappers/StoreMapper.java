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

import com.fastshoppr.app.data.local.entity.StoreEntity;
import com.fastshoppr.app.domain.model.Store;

public final class StoreMapper {

  private StoreMapper() {}

  public static StoreEntity toEntity(Store store) {
    return new StoreEntity(
        store.getId(),
        store.getBrand(),
        store.getName(),
        store.getAddressLine(),
        store.getCity(),
        store.getState(),
        store.getPostalCode(),
        store.getLatitude(),
        store.getLongitude(),
        store.isCustom(),
        store.isDefault(),
        store.isArchived(),
        store.getDeletedAt(),
        store.getCreatedAt(),
        store.getUpdatedAt());
  }

  public static Store toDomain(StoreEntity entity) {
    return new Store(
        entity.id,
        entity.brand,
        entity.name,
        entity.addressLine,
        entity.city,
        entity.state,
        entity.postalCode,
        entity.latitude,
        entity.longitude,
        entity.isCustom,
        entity.isDefault,
        entity.isArchived,
        entity.deletedAt,
        entity.createdAt,
        entity.updatedAt);
  }
}
