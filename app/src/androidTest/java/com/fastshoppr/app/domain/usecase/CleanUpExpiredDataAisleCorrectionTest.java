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
package com.fastshoppr.app.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.id.UuidGenerator;
import com.fastshoppr.app.data.local.DatabaseSeedCallback;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.local.SeedStores;
import com.fastshoppr.app.data.local.entity.StoreEntity;
import com.fastshoppr.app.data.repository.AisleCacheRepositoryImpl;
import com.fastshoppr.app.data.repository.RejectedAisleResultRepositoryImpl;
import com.fastshoppr.app.data.repository.ShoppingListRepositoryImpl;
import com.fastshoppr.app.data.repository.StoreRepositoryImpl;
import com.fastshoppr.app.domain.model.AisleCache;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.RejectedAisleResult;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.AisleCacheRepository;
import com.fastshoppr.app.domain.repository.RejectedAisleResultRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.time.Clock;
import com.fastshoppr.app.testing.FakeClock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class CleanUpExpiredDataAisleCorrectionTest {

  private static final String WALMART_ID = SeedStores.idFor(StoreBrand.WALMART);
  private static final String DELETED_STORE_ID = "store-soft-deleted";

  private FastShopprDatabase database;
  private MutableClock clock;
  private AisleCacheRepository cacheRepository;
  private RejectedAisleResultRepository rejectionRepository;
  private StoreRepository storeRepository;
  private CleanUpExpiredDataUseCase cleanup;
  private ExecutorService executor;
  private ExecutorService purgeExecutor;

  @Before
  public void setUp() {
    Context context = ApplicationProvider.getApplicationContext();
    clock = new MutableClock(FakeClock.NOW);
    database =
        Room.inMemoryDatabaseBuilder(context, FastShopprDatabase.class)
            .addCallback(new DatabaseSeedCallback(clock))
            .allowMainThreadQueries()
            .build();
    cacheRepository = new AisleCacheRepositoryImpl(database.aisleCacheDao());
    rejectionRepository = new RejectedAisleResultRepositoryImpl(database.rejectedAisleResultDao());
    storeRepository = new StoreRepositoryImpl(database, database.storeDao(), clock);
    executor = Executors.newSingleThreadExecutor();
    purgeExecutor = Executors.newSingleThreadExecutor();
    ShoppingListRepositoryImpl listRepository =
        new ShoppingListRepositoryImpl(
            database,
            database.shoppingListDao(),
            database.listItemDao(),
            database.captureSessionDao(),
            clock,
            new UuidGenerator(),
            listId -> {});
    PurgeDeletedUseCase purgeDeletedUseCase =
        new PurgeDeletedUseCase(listRepository, storeRepository, clock, purgeExecutor);
    cleanup =
        new CleanUpExpiredDataUseCase(
            purgeDeletedUseCase, cacheRepository, rejectionRepository, clock, executor);
  }

  @After
  public void tearDown() {
    executor.shutdownNow();
    purgeExecutor.shutdownNow();
    database.close();
  }

  @Test
  public void dailyCleanupPurgesExpiredCacheAndRejectionsButKeepsFreshRows() throws Exception {
    long now = clock.nowMillis();
    cacheRepository.put(cache("cache-expired", WALMART_ID, "milk", now - 91L * day(), now - 1L));
    cacheRepository.put(cache("cache-fresh", WALMART_ID, "eggs", now, now + 90L * day()));
    rejectionRepository.reject(
        rejection("rejection-expired", WALMART_ID, "milk", "fp-old", now - 91L * day(), now - 1L));
    rejectionRepository.reject(
        rejection("rejection-fresh", WALMART_ID, "eggs", "fp-new", now, now + 90L * day()));

    cleanup.run().get();

    assertNull(cacheRepository.find(WALMART_ID, "milk"));
    assertNotNull(cacheRepository.find(WALMART_ID, "eggs"));
    assertEquals(0, rowCount("rejected_lookup_results", "rejection-expired"));
    assertEquals(1, rowCount("rejected_lookup_results", "rejection-fresh"));
    assertEquals(1, rejectionRepository.findActiveByKey(WALMART_ID, "eggs", now).size());
  }

  @Test
  public void softDeletedStoreRestoresRejectionsAndPurgeRemovesStoreWithCorrectionData()
      throws Exception {
    long now = clock.nowMillis();
    insertStore(DELETED_STORE_ID);
    cacheRepository.put(
        cache("cache-store", DELETED_STORE_ID, "milk", now, now + AisleCache.TTL_MILLIS));
    rejectionRepository.reject(
        rejection(
            "rejection-store",
            DELETED_STORE_ID,
            "milk",
            "fp-store",
            now,
            now + RejectedAisleResult.TTL_MILLIS));

    storeRepository.softDelete(DELETED_STORE_ID);
    assertTrue(
        rejectionRepository.findActiveByKey(DELETED_STORE_ID, "milk", clock.nowMillis()).isEmpty());

    storeRepository.restoreDeleted(DELETED_STORE_ID);
    assertEquals(
        1, rejectionRepository.findActiveByKey(DELETED_STORE_ID, "milk", clock.nowMillis()).size());

    storeRepository.softDelete(DELETED_STORE_ID);
    clock.set(now + 31L * day());

    cleanup.run().get();

    assertNull(database.storeDao().getById(DELETED_STORE_ID));
    assertNull(cacheRepository.find(DELETED_STORE_ID, "milk"));
    assertEquals(0, rowCount("rejected_lookup_results", "rejection-store"));
  }

  private void insertStore(String id) {
    database
        .storeDao()
        .upsert(
            new StoreEntity(
                id,
                StoreBrand.CUSTOM,
                "Corner Market",
                null,
                null,
                null,
                null,
                null,
                null,
                true,
                false,
                false,
                null,
                clock.nowMillis(),
                clock.nowMillis()));
  }

  private static AisleCache cache(
      String id, String storeId, String query, long fetchedAt, long expiresAt) {
    return new AisleCache(
        id,
        storeId,
        query,
        "A1",
        null,
        "Fake product",
        null,
        0.9f,
        LookupSource.CACHE,
        fetchedAt,
        expiresAt);
  }

  private static RejectedAisleResult rejection(
      String id,
      String storeId,
      String query,
      String fingerprint,
      long rejectedAt,
      long expiresAt) {
    return new RejectedAisleResult(id, storeId, query, fingerprint, rejectedAt, expiresAt, null);
  }

  private int rowCount(String table, String id) {
    try (Cursor cursor =
        database
            .getOpenHelper()
            .getReadableDatabase()
            .query("SELECT COUNT(*) FROM " + table + " WHERE id = ?", new Object[] {id})) {
      cursor.moveToFirst();
      return cursor.getInt(0);
    }
  }

  private static long day() {
    return 24L * 60L * 60L * 1000L;
  }

  private static final class MutableClock implements Clock {

    private final AtomicLong now;

    private MutableClock(long start) {
      this.now = new AtomicLong(start);
    }

    @Override
    public long nowMillis() {
      return now.get();
    }

    void set(long millis) {
      now.set(millis);
    }
  }
}
