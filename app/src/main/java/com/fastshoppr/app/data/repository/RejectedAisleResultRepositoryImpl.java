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

import com.fastshoppr.app.data.local.dao.RejectedAisleResultDao;
import com.fastshoppr.app.data.local.entity.RejectedAisleResultEntity;
import com.fastshoppr.app.data.repository.mappers.RejectedAisleResultMapper;
import com.fastshoppr.app.domain.model.RejectedAisleResult;
import com.fastshoppr.app.domain.repository.RejectedAisleResultRepository;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public final class RejectedAisleResultRepositoryImpl implements RejectedAisleResultRepository {

  private final RejectedAisleResultDao dao;

  @Inject
  public RejectedAisleResultRepositoryImpl(RejectedAisleResultDao dao) {
    this.dao = dao;
  }

  @Override
  public List<RejectedAisleResult> findActiveByKey(
      String storeId, String normalizedQuery, long nowMillis) {
    List<RejectedAisleResultEntity> rows = dao.findActiveByKey(storeId, normalizedQuery, nowMillis);
    List<RejectedAisleResult> out = new ArrayList<>(rows.size());
    for (RejectedAisleResultEntity row : rows) {
      out.add(RejectedAisleResultMapper.toDomain(row));
    }
    return out;
  }

  @Override
  public void reject(RejectedAisleResult rejection) {
    RejectedAisleResultEntity existing =
        dao.findByFingerprint(
            rejection.getStoreId(), rejection.getNormalizedQuery(), rejection.getFingerprint());
    RejectedAisleResultEntity toSave;
    if (existing != null) {
      toSave =
          new RejectedAisleResultEntity(
              existing.id,
              existing.storeId,
              existing.normalizedQuery,
              existing.fingerprint,
              rejection.getRejectedAt(),
              rejection.getExpiresAt(),
              null);
    } else {
      toSave = RejectedAisleResultMapper.toEntity(rejection);
    }
    dao.upsert(toSave);
    List<String> overflow =
        dao.idsBeyondCap(
            rejection.getStoreId(),
            rejection.getNormalizedQuery(),
            RejectedAisleResult.MAX_PER_KEY);
    for (String id : overflow) {
      dao.deleteById(id);
    }
  }

  @Override
  public int deleteExpired(long nowMillis) {
    return dao.deleteExpired(nowMillis);
  }

  @Override
  public void deleteByStore(String storeId) {
    dao.deleteByStore(storeId);
  }

  @Override
  public void softDeleteByStore(String storeId, long deletedAt) {
    dao.softDeleteByStore(storeId, deletedAt);
  }

  @Override
  public void restoreByStoreAndDeletedAt(String storeId, long deletedAt) {
    dao.restoreByStoreAndDeletedAt(storeId, deletedAt);
  }

  @Override
  public void deleteAll() {
    dao.deleteAll();
  }
}
