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
package com.fastshoppr.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.capture.CaptureImageStore;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.local.dao.AisleCacheDao;
import com.fastshoppr.app.data.local.dao.AisleSignDao;
import com.fastshoppr.app.data.local.dao.RejectedAisleResultDao;
import com.fastshoppr.app.data.local.dao.ShoppingListDao;
import com.fastshoppr.app.data.local.dao.StoreDao;
import com.fastshoppr.app.data.local.entity.AisleCacheEntity;
import com.fastshoppr.app.data.local.entity.AisleSignEntity;
import com.fastshoppr.app.data.local.entity.RejectedAisleResultEntity;
import com.fastshoppr.app.data.local.entity.ShoppingListEntity;
import com.fastshoppr.app.data.local.entity.StoreEntity;
import com.fastshoppr.app.data.preferences.SettingsPreferences;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.NearbyStore;
import com.fastshoppr.app.domain.model.NearbyStoreSource;
import com.fastshoppr.app.domain.model.RejectedAisleResult;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.SelectedStoreRepository;
import com.fastshoppr.app.domain.repository.UserDataRepository;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import java.io.File;
import java.util.Locale;
import javax.inject.Inject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@HiltAndroidTest
@RunWith(AndroidJUnit4.class)
public final class DeleteAllDataTest {

  @Rule public final HiltAndroidRule hiltRule = new HiltAndroidRule(this);

  @Inject UserDataRepository userDataRepository;
  @Inject FastShopprDatabase database;
  @Inject ShoppingListDao shoppingListDao;
  @Inject StoreDao storeDao;
  @Inject AisleCacheDao aisleCacheDao;
  @Inject AisleSignDao aisleSignDao;
  @Inject RejectedAisleResultDao rejectedAisleResultDao;
  @Inject SettingsPreferences settingsPreferences;
  @Inject SelectedStoreRepository selectedStoreRepository;
  @Inject CaptureImageStore captureImageStore;
  @Inject @ApplicationContext Context appContext;

  @Before
  public void setUp() {
    hiltRule.inject();
    clearUserData();
    database.getOpenHelper().getWritableDatabase().execSQL("DELETE FROM stores");
  }

  @After
  public void tearDown() {
    clearUserData();
  }

  private void clearUserData() {
    SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();
    sqlite.execSQL("DELETE FROM list_items");
    sqlite.execSQL("DELETE FROM capture_sessions");
    sqlite.execSQL("DELETE FROM shopping_lists");
    sqlite.execSQL("DELETE FROM shopping_schedules");
    sqlite.execSQL("DELETE FROM aisle_cache");
    sqlite.execSQL("DELETE FROM aisle_signs");
    sqlite.execSQL("DELETE FROM rejected_lookup_results");
  }

  @Test
  public void deleteAllDataClearsListsPrefsBranchesAndImagesButKeepsSeedStores() throws Exception {
    shoppingListDao.insert(
        new ShoppingListEntity(
            "list-to-delete", "Weekly", "2026-11-20", null, false, false, null, 1_000L, 1_000L));
    settingsPreferences.setAiCleanupEnabled(true);
    settingsPreferences.setSignLookupEnabled(false);
    settingsPreferences.setAisleSignAiEnabled(true);
    settingsPreferences.setLastCalendarMonth("2026-11");
    selectedStoreRepository.select(branch(StoreBrand.WALMART, "Walmart #123"));
    selectedStoreRepository.select(branch(StoreBrand.SMITHS, "Smiths #456"));
    File image = captureImageStore.newImageFile();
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
            "aisle-sign-to-delete",
            "store-with-sign",
            "12 Dairy",
            "[\"dairy\"]",
            "12",
            null,
            0.9f,
            1_000L,
            1_000L,
            null));
    aisleCacheDao.upsert(
        new AisleCacheEntity(
            "cache-to-delete",
            "store-with-sign",
            "milk",
            "A12",
            null,
            "Fake product",
            null,
            0.9f,
            LookupSource.WALMART_WEBVIEW,
            1_000L,
            1_000L + 90L * 24L * 60L * 60L * 1000L));
    rejectedAisleResultDao.upsert(
        new RejectedAisleResultEntity(
            "rejection-to-delete",
            "store-with-sign",
            "milk",
            "fp-milk",
            1_000L,
            1_000L + RejectedAisleResult.TTL_MILLIS,
            null));

    SharedPreferences settings =
        appContext.getSharedPreferences(SettingsPreferences.PREFS_NAME, Context.MODE_PRIVATE);
    String savedWalmartJson = settingsPreferences.getSelectedStoreJson(StoreBrand.WALMART);
    assertNotNull(savedWalmartJson);
    assertFalse(savedWalmartJson.contains("postalCode"));
    assertFalse(savedWalmartJson.contains("\"postal\""));
    assertNoZipKeys(settings);

    assertEquals(1, shoppingListDao.getActive().size());
    assertNotNull(settingsPreferences.getLastCalendarMonth());
    assertNotNull(selectedStoreRepository.getSelected(StoreBrand.WALMART));
    assertNotNull(selectedStoreRepository.getSelected(StoreBrand.SMITHS));
    assertNotNull(aisleCacheDao.find("store-with-sign", "milk"));
    assertEquals(
        1, rejectedAisleResultDao.findActiveByKey("store-with-sign", "milk", 1_000L).size());

    userDataRepository.deleteAllData().get();

    assertEquals(0, shoppingListDao.getActive().size());
    assertNull(settingsPreferences.getLastCalendarMonth());
    assertFalse(settingsPreferences.isAiCleanupEnabled());
    assertTrue(settingsPreferences.isSignLookupEnabled());
    assertFalse(settingsPreferences.isAisleSignAiEnabled());
    assertNull(selectedStoreRepository.getSelected(StoreBrand.WALMART));
    assertNull(selectedStoreRepository.getSelected(StoreBrand.SMITHS));
    assertNull(settingsPreferences.getSelectedStoreJson(StoreBrand.WALMART));
    assertFalse(image.exists());
    assertEquals(2, storeDao.getActive().size());
    assertNull(aisleSignDao.getById("aisle-sign-to-delete"));
    assertNull(aisleCacheDao.find("store-with-sign", "milk"));
    assertTrue(rejectedAisleResultDao.findActiveByKey("store-with-sign", "milk", 1_000L).isEmpty());
    assertNoZipKeys(settings);
  }

  private static NearbyStore branch(StoreBrand brand, String name) {
    return new NearbyStore(
        "branch-" + brand.name(),
        brand,
        name,
        "1 Main St",
        "Denver",
        "CO",
        null,
        null,
        null,
        NearbyStoreSource.LOCATOR);
  }

  private static void assertNoZipKeys(SharedPreferences preferences) {
    for (String key : preferences.getAll().keySet()) {
      String lower = key.toLowerCase(Locale.US);
      assertFalse(lower.contains("postal"));
      assertFalse(lower.contains("zip"));
    }
  }
}
