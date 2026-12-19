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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.capture.CaptureImageStore;
import com.fastshoppr.app.data.local.DatabaseSeedCallback;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.local.SeedStores;
import com.fastshoppr.app.data.local.dao.AisleSignDao;
import com.fastshoppr.app.data.local.dao.StoreDao;
import com.fastshoppr.app.data.local.dao.UserDataDao;
import com.fastshoppr.app.data.local.entity.AisleSignEntity;
import com.fastshoppr.app.data.local.entity.StoreEntity;
import com.fastshoppr.app.data.preferences.SettingsPreferences;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.testing.FakeClock;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class UserDataRepositoryAisleSignTest {

  private FastShopprDatabase database;
  private UserDataDao userDataDao;
  private StoreDao storeDao;
  private AisleSignDao aisleSignDao;
  private SettingsPreferences settingsPreferences;
  private CaptureImageStore captureImageStore;
  private Context context;
  private FakeClock clock;

  @Before
  public void setUp() {
    context = ApplicationProvider.getApplicationContext();
    database =
        Room.inMemoryDatabaseBuilder(context, FastShopprDatabase.class)
            .addCallback(new DatabaseSeedCallback(new FakeClock()))
            .allowMainThreadQueries()
            .build();
    userDataDao = database.userDataDao();
    storeDao = database.storeDao();
    aisleSignDao = database.aisleSignDao();
    captureImageStore = new CaptureImageStore(context);
    settingsPreferences =
        new SettingsPreferences(
            context.getSharedPreferences("test-prefs-" + System.nanoTime(), Context.MODE_PRIVATE));
    clock = new FakeClock();
  }

  @After
  public void tearDown() {
    database.close();
  }

  @Test
  public void clearUserDataClearsAisleSignsAndPrefsAndReseedsStores() throws IOException {
    // Insert a sign for a non-seeded store
    storeDao.upsert(
        new StoreEntity(
            "store-with-sign",
            StoreBrand.WALMART,
            "Walmart",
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
            1_000L,
            1_000L));
    aisleSignDao.insert(
        new AisleSignEntity(
            "aisle-sign-1",
            "store-with-sign",
            "12 Dairy",
            "[\"dairy\"]",
            "12",
            null,
            0.9f,
            1_000L,
            1_000L,
            null));

    // Set new preference keys to non-default values
    settingsPreferences.setSignLookupEnabled(false);
    settingsPreferences.setAisleSignAiEnabled(true);

    // Create temp image
    File image = captureImageStore.newImageFile();
    assertTrue(image.exists());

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
    settingsPreferences.clearAll();
    captureImageStore.deleteAll();

    // Signs cleared
    assertNull(aisleSignDao.getById("aisle-sign-1"));

    // Non-seeded store removed, built-in stores reseeded (2)
    assertEquals(2, storeDao.getActive().size());
    assertNull(storeDao.getById("store-with-sign"));

    // Preferences reset to defaults
    assertTrue(settingsPreferences.isSignLookupEnabled()); // default true
    assertFalse(settingsPreferences.isAisleSignAiEnabled()); // default false

    // Temp image deleted
    assertFalse(image.exists());
  }
}
