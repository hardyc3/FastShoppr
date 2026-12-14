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

import com.fastshoppr.app.data.local.entity.ShoppingListEntity;
import com.fastshoppr.app.data.local.entity.ShoppingListSummaryEntity;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.model.ShoppingListSummary;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public final class ShoppingListMapper {

  private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;

  private ShoppingListMapper() {}

  public static ShoppingListEntity toEntity(ShoppingList list) {
    return new ShoppingListEntity(
        list.getId(),
        list.getName(),
        list.getShoppingDate().format(DATE_FORMAT),
        list.getScheduleId(),
        list.isAutoCreated(),
        list.isArchived(),
        list.getDeletedAt(),
        list.getCreatedAt(),
        list.getUpdatedAt());
  }

  public static ShoppingList toDomain(ShoppingListEntity entity) {
    return new ShoppingList(
        entity.id,
        entity.name,
        LocalDate.parse(entity.shoppingDate, DATE_FORMAT),
        entity.scheduleId,
        entity.isAutoCreated,
        entity.isArchived,
        entity.deletedAt,
        entity.createdAt,
        entity.updatedAt);
  }

  public static ShoppingListSummary toSummary(ShoppingListSummaryEntity entity) {
    return new ShoppingListSummary(toDomain(entity.list), entity.itemCount, entity.storeCount);
  }
}
