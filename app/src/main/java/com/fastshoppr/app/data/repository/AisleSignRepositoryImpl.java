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

import androidx.lifecycle.Transformations;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.local.dao.AisleSignDao;
import com.fastshoppr.app.data.repository.mappers.AisleSignMapper;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.observation.Observable;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.google.gson.Gson;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public final class AisleSignRepositoryImpl implements AisleSignRepository {

  private final FastShopprDatabase database;
  private final AisleSignDao dao;
  private final Gson gson;

  @Inject
  public AisleSignRepositoryImpl(FastShopprDatabase database, AisleSignDao dao, Gson gson) {
    this.database = database;
    this.dao = dao;
    this.gson = gson;
  }

  @Override
  public Observable<List<AisleSign>> observeActiveByStore(String storeId) {
    return new LiveDataObservable<>(
        Transformations.map(
            dao.observeActiveByStore(storeId),
            rows -> rows.stream().map(row -> AisleSignMapper.toDomain(row, gson)).toList()));
  }

  @Override
  public List<AisleSign> getActiveByStore(String storeId) {
    return dao.getActiveByStore(storeId).stream()
        .map(row -> AisleSignMapper.toDomain(row, gson))
        .toList();
  }

  @Override
  public AisleSign getById(String id) {
    var entity = dao.getById(id);
    return entity == null ? null : AisleSignMapper.toDomain(entity, gson);
  }

  @Override
  public void save(AisleSign sign) {
    dao.insert(AisleSignMapper.toEntity(sign, gson));
  }

  @Override
  public void update(AisleSign sign) {
    if (dao.update(AisleSignMapper.toEntity(sign, gson)) == 0) {
      throw new IllegalArgumentException("Aisle sign not found: " + sign.getId());
    }
  }

  @Override
  public void saveReplacing(AisleSign sign) {
    database.runInTransaction(() -> saveReplacingInTransaction(sign));
  }

  private void saveReplacingInTransaction(AisleSign sign) {
    dao.softDeleteByStoreAndAisle(sign.getStoreId(), sign.getAisle(), sign.getCreatedAt());
    dao.insert(AisleSignMapper.toEntity(sign, gson));
  }

  @Override
  public void softDeleteByStoreAndAisle(String storeId, String aisle, long deletedAt) {
    dao.softDeleteByStoreAndAisle(storeId, aisle, deletedAt);
  }

  @Override
  public void softDelete(String id, long deletedAt) {
    dao.softDelete(id, deletedAt);
  }

  @Override
  public void softDeleteByStore(String storeId, long deletedAt) {
    dao.softDeleteByStore(storeId, deletedAt);
  }

  @Override
  public void restoreByStore(String storeId, long deletedAt, long updatedAt) {
    dao.restoreByStoreAndDeletedAt(storeId, deletedAt, updatedAt);
  }

  @Override
  public void restore(String id, long updatedAt) {
    dao.restore(id, updatedAt);
  }

  @Override
  public void deleteByStore(String storeId) {
    dao.deleteByStore(storeId);
  }

  @Override
  public int purgeDeletedBefore(long cutoffMillis) {
    return dao.purgeDeletedBefore(cutoffMillis);
  }
}
