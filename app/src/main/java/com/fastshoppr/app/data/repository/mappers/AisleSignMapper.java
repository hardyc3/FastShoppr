/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.data.repository.mappers;

import com.fastshoppr.app.data.local.entity.AisleSignEntity;
import com.fastshoppr.app.domain.model.AisleSign;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.List;

public final class AisleSignMapper {

  private static final Type TOKEN_LIST_TYPE = new TypeToken<List<String>>() {}.getType();

  private AisleSignMapper() {}

  public static AisleSignEntity toEntity(AisleSign sign, Gson gson) {
    return new AisleSignEntity(
        sign.getId(),
        sign.getStoreId(),
        sign.getRawOcrText(),
        gson.toJson(sign.getNormalizedTokens()),
        sign.getAisle(),
        sign.getBay(),
        sign.getConfidence(),
        sign.getCreatedAt(),
        sign.getUpdatedAt(),
        sign.getDeletedAt());
  }

  public static AisleSign toDomain(AisleSignEntity entity, Gson gson) {
    List<String> tokens = gson.fromJson(entity.normalizedTokensJson, TOKEN_LIST_TYPE);
    return new AisleSign(
        entity.id,
        entity.storeId,
        entity.rawOcrText,
        tokens,
        entity.aisle,
        entity.bay,
        entity.confidence,
        entity.createdAt,
        entity.updatedAt,
        entity.deletedAt);
  }
}
