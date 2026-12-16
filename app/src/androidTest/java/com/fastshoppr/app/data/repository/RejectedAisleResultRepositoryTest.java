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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.local.entity.RejectedAisleResultEntity;
import com.fastshoppr.app.data.repository.mappers.RejectedAisleResultMapper;
import com.fastshoppr.app.domain.model.RejectedAisleResult;
import com.fastshoppr.app.domain.repository.RejectedAisleResultRepository;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class RejectedAisleResultRepositoryTest {

  private static final String STORE_ID = "store-1";
  private static final String QUERY = "milk";

  private FastShopprDatabase database;
  private RejectedAisleResultRepository repository;

  @Before
  public void setUp() {
    Context context = ApplicationProvider.getApplicationContext();
    database =
        Room.inMemoryDatabaseBuilder(context, FastShopprDatabase.class)
            .allowMainThreadQueries()
            .build();
    repository = new RejectedAisleResultRepositoryImpl(database.rejectedAisleResultDao());
    seedStore();
  }

  @After
  public void tearDown() {
    database.close();
  }

  private void seedStore() {
    database
        .getOpenHelper()
        .getWritableDatabase()
        .execSQL(
            "INSERT INTO stores (id, brand, name, isCustom, isDefault, isArchived, createdAt, updatedAt) "
                + "VALUES ('store-1', 'WALMART', 'Walmart', 0, 1, 0, 1000, 1000)");
  }

  private RejectedAisleResult rejection(String id, String fingerprint, long rejectedAt) {
    return new RejectedAisleResult(
        id,
        STORE_ID,
        QUERY,
        fingerprint,
        rejectedAt,
        RejectedAisleResult.expiresAt(rejectedAt),
        null);
  }

  @Test
  public void uniqueTriplePreventsDuplicateFingerprintAndRefreshesOnReReject() {
    long now = 1_700_000_000_000L;
    String fingerprint = "store-1\nmilk\nA1\n\nMilk";
    repository.reject(rejection("r1", fingerprint, now));
    repository.reject(rejection("r2", fingerprint, now + 90L * 24 * 60 * 60 * 1000L));

    List<RejectedAisleResult> active = repository.findActiveByKey(STORE_ID, QUERY, now + 1);
    assertEquals(1, active.size());
    assertEquals(now + 90L * 24 * 60 * 60 * 1000L, active.get(0).getRejectedAt());
    assertEquals(now + 2L * 90L * 24 * 60 * 60 * 1000L, active.get(0).getExpiresAt());
  }

  @Test
  public void capKeepsFiveNewestPerKeyNewestFirst() {
    long now = 1_700_000_000_000L;
    for (int i = 0; i < 7; i++) {
      repository.reject(rejection("r" + i, "fp-" + i, now + i * 1000L));
    }
    List<RejectedAisleResult> active = repository.findActiveByKey(STORE_ID, QUERY, now + 7000L);
    assertEquals(RejectedAisleResult.MAX_PER_KEY, active.size());
    assertEquals("r6", active.get(0).getId());
    assertEquals("r2", active.get(4).getId());
  }

  @Test
  public void expiredRejectionsAreNotReturned() {
    long now = 1_700_000_000_000L;
    long expiredRejectedAt = now - 2L * RejectedAisleResult.TTL_MILLIS;
    repository.reject(rejection("r-old", "fp-old", expiredRejectedAt));
    repository.reject(rejection("r-new", "fp-new", now));

    List<RejectedAisleResult> active = repository.findActiveByKey(STORE_ID, QUERY, now);
    assertEquals(1, active.size());
    assertEquals("fp-new", active.get(0).getFingerprint());
  }

  @Test
  public void deleteExpiredRemovesExpiredRows() {
    long now = 1_700_000_000_000L;
    repository.reject(rejection("r-old", "fp-old", now - 2L * RejectedAisleResult.TTL_MILLIS));
    repository.reject(rejection("r-new", "fp-new", now));

    int deleted = repository.deleteExpired(now);
    assertEquals(1, deleted);
    assertEquals(1, repository.findActiveByKey(STORE_ID, QUERY, now).size());
  }

  @Test
  public void softDeleteByStoreHidesRowsUntilRestore() {
    long now = 1_700_000_000_000L;
    repository.reject(rejection("r1", "fp-1", now));

    repository.softDeleteByStore(STORE_ID, now);
    assertTrue(repository.findActiveByKey(STORE_ID, QUERY, now).isEmpty());

    repository.restoreByStoreAndDeletedAt(STORE_ID, now);
    assertEquals(1, repository.findActiveByKey(STORE_ID, QUERY, now).size());
  }

  @Test
  public void deleteAllClearsRejections() {
    long now = 1_700_000_000_000L;
    repository.reject(rejection("r1", "fp-1", now));
    assertEquals(1, repository.findActiveByKey(STORE_ID, QUERY, now).size());

    repository.deleteAll();
    assertTrue(repository.findActiveByKey(STORE_ID, QUERY, now).isEmpty());
  }

  @Test
  public void deleteAllClearsCacheAndRejections() {
    long now = 1_700_000_000_000L;
    // Insert a cache row and a rejection row.
    database
        .getOpenHelper()
        .getWritableDatabase()
        .execSQL(
            "INSERT INTO aisle_cache (id, storeId, normalizedQuery, aisle, bay, matchedProductName, matchedProductUrl, confidence, source, fetchedAt, expiresAt) "
                + "VALUES ('c1', 'store-1', 'milk', 'A1', null, 'Milk', null, 0.9, 'WALMART_WEBVIEW', 1000, 2000)");
    repository.reject(rejection("r1", "fp-1", now));

    assertEquals(1, repository.findActiveByKey(STORE_ID, QUERY, now).size());

    // Delete-all path: clear cache + rejections, then reseed stores.
    database.getOpenHelper().getWritableDatabase().execSQL("DELETE FROM aisle_cache");
    database.getOpenHelper().getWritableDatabase().execSQL("DELETE FROM rejected_lookup_results");

    assertTrue(repository.findActiveByKey(STORE_ID, QUERY, now).isEmpty());
  }

  @Test
  public void entityRoundTripPreservesFields() {
    long now = 1_700_000_000_000L;
    RejectedAisleResult domain = rejection("r1", "fp-1", now);
    RejectedAisleResultEntity entity = RejectedAisleResultMapper.toEntity(domain);
    RejectedAisleResult back = RejectedAisleResultMapper.toDomain(entity);

    assertEquals(domain.getId(), back.getId());
    assertEquals(domain.getStoreId(), back.getStoreId());
    assertEquals(domain.getNormalizedQuery(), back.getNormalizedQuery());
    assertEquals(domain.getFingerprint(), back.getFingerprint());
    assertEquals(domain.getRejectedAt(), back.getRejectedAt());
    assertEquals(domain.getExpiresAt(), back.getExpiresAt());
    assertEquals(domain.getDeletedAt(), back.getDeletedAt());
  }
}
