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
import com.fastshoppr.app.data.capture.CapturedLinesCodec;
import com.fastshoppr.app.data.capture.RecognizedLinesCodec;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.local.dao.CaptureSessionDao;
import com.fastshoppr.app.data.local.dao.ListItemDao;
import com.fastshoppr.app.data.local.entity.CaptureSessionEntity;
import com.fastshoppr.app.data.repository.mappers.CaptureSessionMapper;
import com.fastshoppr.app.data.repository.mappers.ListItemMapper;
import com.fastshoppr.app.domain.error.NotFoundException;
import com.fastshoppr.app.domain.model.CaptureSession;
import com.fastshoppr.app.domain.model.CapturedLine;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.RecognizedLine;
import com.fastshoppr.app.domain.observation.Observable;
import com.fastshoppr.app.domain.repository.CaptureRepository;
import com.fastshoppr.app.domain.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public final class CaptureRepositoryImpl implements CaptureRepository {

  private final FastShopprDatabase database;
  private final CaptureSessionDao captureDao;
  private final ListItemDao listItemDao;
  private final Clock clock;
  private final RecognizedLinesCodec codec;
  private final CapturedLinesCodec draftCodec;

  @Inject
  public CaptureRepositoryImpl(
      FastShopprDatabase database,
      CaptureSessionDao captureDao,
      ListItemDao listItemDao,
      Clock clock,
      RecognizedLinesCodec codec,
      CapturedLinesCodec draftCodec) {
    this.database = database;
    this.captureDao = captureDao;
    this.listItemDao = listItemDao;
    this.clock = clock;
    this.codec = codec;
    this.draftCodec = draftCodec;
  }

  @Override
  public Observable<List<CaptureSession>> observeByList(String listId) {
    return new LiveDataObservable<>(
        Transformations.map(
            captureDao.observeByList(listId),
            entities -> entities.stream().map(CaptureSessionMapper::toDomain).toList()));
  }

  @Override
  public List<CaptureSession> getByList(String listId) {
    return captureDao.getByList(listId).stream().map(CaptureSessionMapper::toDomain).toList();
  }

  @Override
  public List<CaptureSession> getByListIncludingDeleted(String listId) {
    return captureDao.getByListIncludingDeleted(listId).stream()
        .map(CaptureSessionMapper::toDomain)
        .toList();
  }

  @Override
  public CaptureSession getById(String id) {
    CaptureSessionEntity entity = captureDao.getById(id);
    if (entity == null) {
      throw new NotFoundException("Capture session not found: " + id);
    }
    return CaptureSessionMapper.toDomain(entity);
  }

  @Override
  public void insert(CaptureSession session) {
    captureDao.insert(CaptureSessionMapper.toEntity(session));
  }

  @Override
  public void complete(String id, long completedAt) {
    if (captureDao.complete(id, completedAt) == 0) {
      throw new NotFoundException("Capture session not found: " + id);
    }
  }

  @Override
  public void saveReviewed(String captureId, List<ListItem> items, long completedAt) {
    database.runInTransaction(() -> saveReviewedInTransaction(captureId, items, completedAt));
  }

  private void saveReviewedInTransaction(String captureId, List<ListItem> items, long completedAt) {
    Map<String, Integer> maxByStore = new HashMap<>();
    for (ListItem item : items) {
      String key = item.getListId() + "\0" + item.getStoreId();
      int next =
          maxByStore.computeIfAbsent(
                  key, ignored -> currentMaxSortPosition(item.getListId(), item.getStoreId()))
              + 1;
      maxByStore.put(key, next);
      listItemDao.insert(
          ListItemMapper.toEntity(ListItem.builderFrom(item).sortPosition(next).build()));
    }
    if (captureDao.complete(captureId, completedAt) == 0) {
      throw new NotFoundException("Capture session not found: " + captureId);
    }
  }

  private int currentMaxSortPosition(String listId, String storeId) {
    Integer max = listItemDao.getMaxSortPosition(listId, storeId);
    return max == null ? -1 : max;
  }

  @Override
  public void softDelete(String id) {
    if (captureDao.softDelete(id, clock.nowMillis()) == 0) {
      throw new NotFoundException("Capture session not found: " + id);
    }
  }

  @Override
  public int purgeDeletedBefore(long cutoffMillis) {
    return captureDao.purgeDeletedBefore(cutoffMillis);
  }

  @Override
  public String encodeRecognizedLines(List<RecognizedLine> lines) {
    return codec.encode(lines);
  }

  @Override
  public List<RecognizedLine> decodeRecognizedLines(String json) {
    return codec.decode(json);
  }

  @Override
  public String encodeDraft(List<CapturedLine> lines) {
    return draftCodec.encode(lines);
  }

  @Override
  public List<CapturedLine> decodeDraft(String json) {
    return draftCodec.decode(json);
  }

  @Override
  public void updateDraft(String captureId, String draftJson, Long completedAt) {
    if (captureDao.updateDraft(captureId, draftJson, completedAt) == 0) {
      throw new NotFoundException("Capture session not found: " + captureId);
    }
  }
}
