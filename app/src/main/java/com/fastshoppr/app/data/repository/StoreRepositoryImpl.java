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
import com.fastshoppr.app.data.local.dao.AisleCacheDao;
import com.fastshoppr.app.data.local.dao.AisleSignDao;
import com.fastshoppr.app.data.local.dao.RejectedAisleResultDao;
import com.fastshoppr.app.data.local.dao.StoreDao;
import com.fastshoppr.app.data.local.entity.StoreEntity;
import com.fastshoppr.app.data.repository.mappers.StoreMapper;
import com.fastshoppr.app.domain.error.NotFoundException;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.observation.Observable;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.time.Clock;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public final class StoreRepositoryImpl implements StoreRepository {

  private static final long RESTORE_WINDOW_MILLIS = 30L * 24L * 60L * 60L * 1000L;

  private final FastShopprDatabase database;
  private final StoreDao storeDao;
  private final AisleCacheDao aisleCacheDao;
  private final AisleSignDao aisleSignDao;
  private final RejectedAisleResultDao rejectedAisleResultDao;
  private final Clock clock;

  @Inject
  public StoreRepositoryImpl(FastShopprDatabase database, StoreDao storeDao, Clock clock) {
    this.database = database;
    this.storeDao = storeDao;
    this.aisleCacheDao = database.aisleCacheDao();
    this.aisleSignDao = database.aisleSignDao();
    this.rejectedAisleResultDao = database.rejectedAisleResultDao();
    this.clock = clock;
  }

  @Override
  public Observable<List<Store>> observeActive() {
    return new LiveDataObservable<>(
        Transformations.map(
            storeDao.observeActive(),
            entities -> entities.stream().map(StoreMapper::toDomain).toList()));
  }

  @Override
  public List<Store> getActive() {
    return storeDao.getActive().stream().map(StoreMapper::toDomain).toList();
  }

  @Override
  public List<Store> getDeletedWithinRestoreWindow() {
    long cutoff = clock.nowMillis() - RESTORE_WINDOW_MILLIS;
    return storeDao.getDeletedSince(cutoff).stream().map(StoreMapper::toDomain).toList();
  }

  @Override
  public Store getById(String id) {
    StoreEntity entity = storeDao.getById(id);
    if (entity == null) {
      throw new NotFoundException("Store not found: " + id);
    }
    return StoreMapper.toDomain(entity);
  }

  @Override
  public Store findByBrand(StoreBrand brand) {
    StoreEntity entity = storeDao.findActiveByBrand(brand);
    return entity == null ? null : StoreMapper.toDomain(entity);
  }

  @Override
  public Store getDefault() {
    StoreEntity entity = storeDao.getDefault();
    return entity == null ? null : StoreMapper.toDomain(entity);
  }

  @Override
  public void save(Store store) {
    storeDao.upsert(StoreMapper.toEntity(store));
  }

  @Override
  public void setDefault(String id) {
    database.runInTransaction(() -> setDefaultInTransaction(id));
  }

  private void setDefaultInTransaction(String id) {
    long now = clock.nowMillis();
    storeDao.clearDefaultExcept(id, now);
    if (storeDao.setDefault(id, now) == 0) {
      throw new NotFoundException("Active store not found: " + id);
    }
  }

  @Override
  public void archive(String id) {
    if (storeDao.archive(id, clock.nowMillis()) == 0) {
      throw new NotFoundException("Store not found: " + id);
    }
  }

  @Override
  public void restore(String id) {
    StoreEntity entity = storeDao.getById(id);
    if (entity == null) {
      throw new NotFoundException("Store not found: " + id);
    }
    if (entity.deletedAt != null) {
      restoreDeleted(id);
      return;
    }
    if (storeDao.restore(id, clock.nowMillis()) == 0) {
      throw new NotFoundException("Store not found: " + id);
    }
  }

  @Override
  public void softDelete(String id) {
    database.runInTransaction(() -> softDeleteInTransaction(id));
  }

  private void softDeleteInTransaction(String id) {
    long deletedAt = clock.nowMillis();
    if (storeDao.softDelete(id, deletedAt) == 0) {
      throw new NotFoundException("Active store not found: " + id);
    }
    aisleSignDao.softDeleteByStore(id, deletedAt);
    rejectedAisleResultDao.softDeleteByStore(id, deletedAt);
  }

  @Override
  public void restoreDeleted(String id) {
    database.runInTransaction(() -> restoreDeletedInTransaction(id));
  }

  private void restoreDeletedInTransaction(String id) {
    StoreEntity entity = storeDao.getById(id);
    if (entity == null || entity.deletedAt == null) {
      throw new NotFoundException("Deleted store not found: " + id);
    }
    long now = clock.nowMillis();
    if (now - entity.deletedAt > RESTORE_WINDOW_MILLIS) {
      throw new IllegalStateException("Store restore window has expired");
    }
    storeDao.restoreDeleted(id, entity.deletedAt, now);
    aisleSignDao.restoreByStoreAndDeletedAt(id, entity.deletedAt, now);
    rejectedAisleResultDao.restoreByStoreAndDeletedAt(id, entity.deletedAt);
  }

  @Override
  public int purgeDeletedBefore(long cutoffMillis) {
    return database.runInTransaction(() -> purgeDeletedBeforeInTransaction(cutoffMillis));
  }

  private int purgeDeletedBeforeInTransaction(long cutoffMillis) {
    int signs = aisleSignDao.purgeDeletedBefore(cutoffMillis);
    int caches = aisleCacheDao.deleteByDeletedStoresBefore(cutoffMillis);
    int rejections = rejectedAisleResultDao.deleteByDeletedStoresBefore(cutoffMillis);
    int redactedStores = storeDao.redactExpiredWithItemReferences(cutoffMillis, clock.nowMillis());
    return signs + caches + rejections + redactedStores + storeDao.purgeDeletedBefore(cutoffMillis);
  }

  @Override
  public void delete(String id) {
    softDelete(id);
  }
}
