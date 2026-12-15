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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.local.DatabaseSeedCallback;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.local.dao.AisleSignDao;
import com.fastshoppr.app.data.local.dao.StoreDao;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.testing.FakeClock;
import com.google.gson.Gson;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class AisleSignRepositoryImplTest {

  private FastShopprDatabase database;
  private AisleSignDao signDao;
  private StoreDao storeDao;
  private AisleSignRepositoryImpl signs;
  private StoreRepositoryImpl stores;
  private Store store;

  @Before
  public void setUp() {
    Context context = ApplicationProvider.getApplicationContext();
    database =
        Room.inMemoryDatabaseBuilder(context, FastShopprDatabase.class)
            .addCallback(new DatabaseSeedCallback(new FakeClock()))
            .allowMainThreadQueries()
            .build();
    signDao = database.aisleSignDao();
    storeDao = database.storeDao();
    Gson gson = new Gson();
    signs = new AisleSignRepositoryImpl(database, signDao, gson);
    stores = new StoreRepositoryImpl(database, storeDao, new FakeClock());
    store = stores.findByBrand(StoreBrand.WALMART);
  }

  @After
  public void tearDown() {
    database.close();
  }

  @Test
  public void replacingAndDeletingSignsKeepsSoftDeletedRowsOutOfActiveQueries() {
    AisleSign first = sign("first", store.getId(), "12", "old category");
    AisleSign replacement = sign("replacement", store.getId(), "12", "new category");
    signs.save(first);
    signs.saveReplacing(replacement);

    List<AisleSign> active = signs.getActiveByStore(store.getId());
    assertEquals(List.of(replacement), active);
    assertNotNull(signs.getById(first.getId()).getDeletedAt());
    assertEquals("new category", String.join(" ", active.get(0).getNormalizedTokens()));

    signs.softDelete(replacement.getId(), FakeClock.NOW);
    assertTrue(signs.getActiveByStore(store.getId()).isEmpty());
    assertEquals(2, signs.purgeDeletedBefore(FakeClock.NOW + 1));
    assertNull(signs.getById(first.getId()));
    assertNull(signs.getById(replacement.getId()));
  }

  @Test
  public void storeSoftDeleteRestoresSignsAndPurgesAfterRetention() {
    AisleSign sign = sign("store-sign", store.getId(), "A4", "canned goods");
    signs.save(sign);

    stores.softDelete(store.getId());

    assertFalse(
        stores.getActive().stream().anyMatch(active -> active.getId().equals(store.getId())));
    assertTrue(signs.getActiveByStore(store.getId()).isEmpty());
    Long storeDeletedAt = storeDao.getById(store.getId()).deletedAt;
    assertNotNull(storeDeletedAt);
    assertEquals(storeDeletedAt, signs.getById(sign.getId()).getDeletedAt());

    stores.restoreDeleted(store.getId());

    assertTrue(
        stores.getActive().stream().anyMatch(active -> active.getId().equals(store.getId())));
    assertEquals(List.of(sign), signs.getActiveByStore(store.getId()));

    stores.softDelete(store.getId());
    assertTrue(stores.purgeDeletedBefore(FakeClock.NOW + 1) >= 2);
    assertNull(storeDao.getById(store.getId()));
    assertNull(signs.getById(sign.getId()));
  }

  @Test
  public void updatePreservesRawOcrText() {
    signs.save(sign("edit", store.getId(), "9", "dairy"));
    AisleSign original = signs.getById("edit");
    signs.update(
        new AisleSign(
            original.getId(),
            original.getStoreId(),
            original.getRawOcrText(),
            List.of("frozen", "food"),
            "10",
            "2",
            0.9f,
            original.getCreatedAt(),
            FakeClock.NOW + 1,
            null));

    AisleSign updated = signs.getById("edit");
    assertEquals(original.getRawOcrText(), updated.getRawOcrText());
    assertEquals("10", updated.getAisle());
    assertEquals(List.of("frozen", "food"), updated.getNormalizedTokens());
  }

  private static AisleSign sign(String id, String storeId, String aisle, String category) {
    return new AisleSign(
        id,
        storeId,
        aisle + " " + category,
        List.of(category.split("\\s+")),
        aisle,
        null,
        0.9f,
        FakeClock.NOW,
        FakeClock.NOW,
        null);
  }
}
