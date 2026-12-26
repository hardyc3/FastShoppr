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
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.local.DatabaseSeedCallback;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.local.entity.AisleCacheEntity;
import com.fastshoppr.app.data.local.entity.AisleSignEntity;
import com.fastshoppr.app.data.local.entity.StoreEntity;
import com.fastshoppr.app.domain.model.ExportAisleSign;
import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ExportListItem;
import com.fastshoppr.app.domain.model.ExportManualCache;
import com.fastshoppr.app.domain.model.ExportStore;
import com.fastshoppr.app.domain.model.ImportResult;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.testing.FakeClock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class ListExchangeRepositoryStoreDataTest {

  private static final LocalDate DAY = LocalDate.of(2026, 12, 21);

  private FastShopprDatabase database;
  private ListExchangeRepositoryImpl repository;

  @Before
  public void setUp() {
    Context context = ApplicationProvider.getApplicationContext();
    database =
        Room.inMemoryDatabaseBuilder(context, FastShopprDatabase.class)
            .addCallback(new DatabaseSeedCallback(new FakeClock()))
            .allowMainThreadQueries()
            .build();
    repository =
        new ListExchangeRepositoryImpl(
            database,
            database.shoppingListDao(),
            database.listItemDao(),
            database.storeDao(),
            new FakeClock(),
            () -> UUID.randomUUID().toString());
  }

  @After
  public void tearDown() {
    database.close();
  }

  @Test
  public void importCreatesCustomStoreAndMergesSignsAndManualCache() {
    ExportStore store =
        new ExportStore(
            "Corner Market", "CUSTOM", true, false, false, "1 Main", "Town", "UT", "84000");
    ExportDay.Store group =
        new ExportDay.Store(
            List.of(item("milk")),
            store,
            List.of(new ExportAisleSign("A1", null, "A1 MILK", "[\"milk\"]", 0.9f)),
            List.of(new ExportManualCache("milk", "A1", null, "Milk", null, 1.0f)));
    ExportDay incoming = ExportDay.of(DAY, List.of(group));

    ImportResult result = repository.commitImport(incoming, DAY, "Shopping list", Set.of("0"));

    assertEquals(1, result.addedCount());
    assertEquals(1, result.signsAdded());
    assertEquals(1, result.manualCacheAdded());
    StoreEntity created = findStoreByName("Corner Market");
    assertNotNull(created);
    assertEquals(StoreBrand.CUSTOM, created.brand);
    List<AisleSignEntity> signs = database.aisleSignDao().getActiveByStore(created.id);
    List<AisleCacheEntity> cache =
        database.aisleCacheDao().getByStoreAndSource(created.id, LookupSource.MANUAL);
    assertEquals(1, signs.size());
    assertEquals(1, cache.size());
    assertTrue(cache.get(0).expiresAt - cache.get(0).fetchedAt >= 89L * 24 * 60 * 60 * 1000);
  }

  @Test
  public void builtInBrandMapsToSeededStore() {
    ExportStore store =
        new ExportStore("Walmart", "WALMART", false, false, false, null, null, null, null);
    ExportDay.Store group =
        new ExportDay.Store(List.of(item("bread")), store, List.of(), List.of());
    ExportDay incoming = ExportDay.of(DAY, List.of(group));

    repository.commitImport(incoming, DAY, "Shopping list", Set.of("0"));

    List<StoreEntity> active = database.storeDao().getActive();
    long walmartCount = active.stream().filter(s -> s.brand == StoreBrand.WALMART).count();
    assertEquals(1, walmartCount);
  }

  @Test
  public void importUndeletesDeletedCustomStoreByExactName() {
    StoreEntity deleted =
        new StoreEntity(
            "custom-deleted",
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
            1L,
            1L);
    database.storeDao().upsert(deleted);
    database.storeDao().softDelete("custom-deleted", 10L);

    ExportStore store =
        new ExportStore("Corner Market", "CUSTOM", true, false, false, null, null, null, null);
    ExportDay incoming =
        ExportDay.of(
            DAY, List.of(new ExportDay.Store(List.of(item("milk")), store, List.of(), List.of())));

    repository.commitImport(incoming, DAY, "Shopping list", Set.of("0"));

    StoreEntity restored = database.storeDao().getById("custom-deleted");
    assertNotNull(restored);
    assertTrue(restored.deletedAt == null);
    assertEquals(
        1,
        database.storeDao().getActive().stream()
            .filter(s -> "Corner Market".equals(s.name))
            .count());
  }

  @Test
  public void manualCacheImportKeepsExistingNonManualRow() {
    StoreEntity active =
        new StoreEntity(
            "custom-1",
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
            1L,
            1L);
    database.storeDao().upsert(active);
    database
        .aisleCacheDao()
        .upsert(
            new AisleCacheEntity(
                "cache-1",
                "custom-1",
                "milk",
                "A9",
                null,
                "Milk",
                "https://example.test/milk",
                0.8f,
                LookupSource.CACHE,
                1L,
                9_999_999_999L));

    ExportStore store =
        new ExportStore("Corner Market", "CUSTOM", true, false, false, null, null, null, null);
    ExportDay incoming =
        ExportDay.of(
            DAY,
            List.of(
                new ExportDay.Store(
                    List.of(item("milk")),
                    store,
                    List.of(),
                    List.of(new ExportManualCache("milk", "B2", null, "Milk 2", null, 1.0f)))));

    ImportResult result = repository.commitImport(incoming, DAY, "Shopping list", Set.of("0"));

    assertEquals(0, result.manualCacheAdded());
    assertEquals(1, result.manualCacheKeptLocal());
    AisleCacheEntity row = database.aisleCacheDao().find("custom-1", "milk");
    assertNotNull(row);
    assertEquals("A9", row.aisle);
    assertEquals(LookupSource.CACHE, row.source);
  }

  private StoreEntity findStoreByName(String name) {
    for (StoreEntity store : database.storeDao().getActive()) {
      if (name.equals(store.name)) {
        return store;
      }
    }
    return null;
  }

  private static ExportListItem item(String raw) {
    return new ExportListItem(raw, raw, raw, DAY.toString(), null, null, null, null, false);
  }
}
