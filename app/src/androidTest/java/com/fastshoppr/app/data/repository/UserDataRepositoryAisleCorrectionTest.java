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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.local.DatabaseSeedCallback;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.local.SeedStores;
import com.fastshoppr.app.data.local.dao.RejectedAisleResultDao;
import com.fastshoppr.app.data.local.dao.StoreDao;
import com.fastshoppr.app.data.local.dao.UserDataDao;
import com.fastshoppr.app.data.local.entity.AisleCacheEntity;
import com.fastshoppr.app.data.local.entity.RejectedAisleResultEntity;
import com.fastshoppr.app.data.local.entity.StoreEntity;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.RejectedAisleResult;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.testing.FakeClock;
import java.util.ArrayList;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class UserDataRepositoryAisleCorrectionTest {

  private FastShopprDatabase database;
  private UserDataDao userDataDao;
  private StoreDao storeDao;
  private RejectedAisleResultDao rejectedAisleResultDao;
  private FakeClock clock;

  @Before
  public void setUp() {
    Context context = ApplicationProvider.getApplicationContext();
    clock = new FakeClock();
    database =
        Room.inMemoryDatabaseBuilder(context, FastShopprDatabase.class)
            .addCallback(new DatabaseSeedCallback(clock))
            .allowMainThreadQueries()
            .build();
    userDataDao = database.userDataDao();
    storeDao = database.storeDao();
    rejectedAisleResultDao = database.rejectedAisleResultDao();
  }

  @After
  public void tearDown() {
    database.close();
  }

  @Test
  public void clearUserDataDeletesAisleCacheAndRejectionsAndReseedsBuiltInStores() {
    String walmartId = SeedStores.idFor(StoreBrand.WALMART);
    database
        .aisleCacheDao()
        .upsert(
            new AisleCacheEntity(
                "cache-1",
                walmartId,
                "eggs",
                "A40",
                null,
                "Fake product",
                null,
                1.0f,
                LookupSource.WALMART_WEBVIEW,
                clock.nowMillis(),
                clock.nowMillis() + 90L * 24L * 60L * 60L * 1000L));
    rejectedAisleResultDao.upsert(
        new RejectedAisleResultEntity(
            "rejection-1",
            walmartId,
            "eggs",
            "fp-eggs",
            clock.nowMillis(),
            RejectedAisleResult.expiresAt(clock.nowMillis()),
            null));
    storeDao.upsert(
        new StoreEntity(
            "custom-store",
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
            1_000L,
            1_000L));

    assertNotNull(database.aisleCacheDao().find(walmartId, "eggs"));
    assertEquals(
        1, rejectedAisleResultDao.findActiveByKey(walmartId, "eggs", clock.nowMillis()).size());
    assertEquals(3, storeDao.getActive().size());

    List<StoreEntity> seedStores = new ArrayList<>();
    for (StoreBrand brand : SeedStores.brands()) {
      seedStores.add(
          new StoreEntity(
              SeedStores.idFor(brand),
              brand,
              SeedStores.nameFor(brand),
              null,
              null,
              null,
              null,
              null,
              null,
              false,
              false,
              false,
              null,
              clock.nowMillis(),
              clock.nowMillis()));
    }

    userDataDao.clearUserDataAndReseedStores(seedStores);

    assertNull(database.aisleCacheDao().find(walmartId, "eggs"));
    assertTrue(
        rejectedAisleResultDao.findActiveByKey(walmartId, "eggs", clock.nowMillis()).isEmpty());
    assertNull(storeDao.getById("custom-store"));
    assertEquals(2, storeDao.getActive().size());
    assertNotNull(storeDao.getById(SeedStores.idFor(StoreBrand.WALMART)));
    assertNotNull(storeDao.getById(SeedStores.idFor(StoreBrand.SMITHS)));
  }
}
