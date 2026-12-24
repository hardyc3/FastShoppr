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
package com.fastshoppr.app.data.repository;

import com.fastshoppr.app.data.local.dao.AisleCacheDao;
import com.fastshoppr.app.data.local.dao.AisleSignDao;
import com.fastshoppr.app.data.local.entity.AisleCacheEntity;
import com.fastshoppr.app.data.local.entity.AisleSignEntity;
import com.fastshoppr.app.domain.id.IdGenerator;
import com.fastshoppr.app.domain.model.ExportAisleSign;
import com.fastshoppr.app.domain.model.ExportManualCache;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

final class AisleExchangeMerger {

  static final long MANUAL_CACHE_TTL_MILLIS = TimeUnit.DAYS.toMillis(90);
  private static final String KEY_SEPARATOR = "\u001f";

  private final AisleSignDao aisleSignDao;
  private final AisleCacheDao aisleCacheDao;
  private final Clock clock;
  private final IdGenerator idGenerator;

  AisleExchangeMerger(
      AisleSignDao aisleSignDao,
      AisleCacheDao aisleCacheDao,
      Clock clock,
      IdGenerator idGenerator) {
    this.aisleSignDao = aisleSignDao;
    this.aisleCacheDao = aisleCacheDao;
    this.clock = clock;
    this.idGenerator = idGenerator;
  }

  MergeCount mergeSigns(String localStoreId, List<ExportAisleSign> signs) {
    if (signs == null || signs.isEmpty()) {
      return new MergeCount(0, 0);
    }
    Set<String> existingKeys = new HashSet<>();
    for (AisleSignEntity existing : aisleSignDao.getActiveByStore(localStoreId)) {
      existingKeys.add(signKey(existing.aisle, existing.bay));
    }
    int added = 0;
    int kept = 0;
    long now = clock.nowMillis();
    List<AisleSignEntity> toInsert = new ArrayList<>();
    for (ExportAisleSign sign : signs) {
      String key = signKey(sign.aisle, sign.bay);
      if (!existingKeys.add(key)) {
        kept++;
        continue;
      }
      toInsert.add(
          new AisleSignEntity(
              idGenerator.newId(),
              localStoreId,
              sign.rawOcrText,
              sign.normalizedTokensJson,
              sign.aisle,
              sign.bay,
              sign.confidence == null ? 0f : sign.confidence,
              now,
              now,
              null));
      added++;
    }
    if (!toInsert.isEmpty()) {
      aisleSignDao.insertAll(toInsert);
    }
    return new MergeCount(added, kept);
  }

  MergeCount mergeManualCache(String localStoreId, List<ExportManualCache> rows) {
    if (rows == null || rows.isEmpty()) {
      return new MergeCount(0, 0);
    }
    int added = 0;
    int kept = 0;
    long now = clock.nowMillis();
    List<AisleCacheEntity> toUpsert = new ArrayList<>();
    for (ExportManualCache row : rows) {
      AisleCacheEntity existing = aisleCacheDao.find(localStoreId, row.normalizedQuery);
      if (existing != null) {
        kept++;
        continue;
      }
      toUpsert.add(
          new AisleCacheEntity(
              idGenerator.newId(),
              localStoreId,
              row.normalizedQuery,
              row.aisle,
              row.bay,
              row.matchedProductName,
              row.matchedProductUrl,
              row.confidence,
              LookupSource.MANUAL,
              now,
              now + MANUAL_CACHE_TTL_MILLIS));
      added++;
    }
    if (!toUpsert.isEmpty()) {
      aisleCacheDao.upsertAll(toUpsert);
    }
    return new MergeCount(added, kept);
  }

  private static String signKey(String aisle, String bay) {
    String a = aisle == null ? "" : aisle.trim().toLowerCase(Locale.ROOT);
    String b = bay == null ? "" : bay.trim().toLowerCase(Locale.ROOT);
    return a + KEY_SEPARATOR + b;
  }

  record MergeCount(int added, int kept) {}
}
