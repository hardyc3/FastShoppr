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
import com.fastshoppr.app.data.repository.ListExchangeRepositoryImpl;
import com.fastshoppr.app.data.repository.mappers.ListItemMapper;
import com.fastshoppr.app.data.repository.mappers.ShoppingListMapper;
import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ExportedDay;
import com.fastshoppr.app.domain.model.ImportResult;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.port.DefaultListNameProvider;
import com.fastshoppr.app.domain.usecase.ExportDayUseCase;
import com.fastshoppr.app.domain.usecase.ImportDayUseCase;
import com.fastshoppr.app.testing.FakeClock;
import java.io.File;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class ExportImportStoreDataConnectedTest {

  private static final LocalDate DAY = LocalDate.of(2026, 12, 21);

  @Test
  public void exportImportStoreBundleCreatesStoreAndImportsSignAndManualCache() throws Exception {
    Context context = ApplicationProvider.getApplicationContext();
    ExecutorService executor = Executors.newSingleThreadExecutor();
    FastShopprDatabase source = openDatabase(context);
    FastShopprDatabase destination = openDatabase(context);
    try {
      String customStoreId = "custom-1";
      long now = FakeClock.NOW;
      source
          .storeDao()
          .upsert(
              new StoreEntity(
                  customStoreId,
                  StoreBrand.CUSTOM,
                  "Corner",
                  "1 Main",
                  "Town",
                  "UT",
                  "84000",
                  null,
                  null,
                  true,
                  false,
                  false,
                  null,
                  now,
                  now));
      insertList(source.shoppingListDao(), "list-1", DAY);
      source.listItemDao().insert(ListItemMapper.toEntity(item("list-1", customStoreId, "milk")));
      source
          .aisleSignDao()
          .insert(
              new AisleSignEntity(
                  "sign-1",
                  customStoreId,
                  "A1 MILK",
                  "[\"milk\"]",
                  "A1",
                  null,
                  0.9f,
                  now,
                  now,
                  null));
      source
          .aisleCacheDao()
          .upsert(
              new AisleCacheEntity(
                  "cache-1",
                  customStoreId,
                  "milk",
                  "A1",
                  null,
                  "Milk",
                  null,
                  1.0f,
                  LookupSource.MANUAL,
                  now,
                  now + 1000));

      ExportDayUseCase exportUseCase = new ExportDayUseCase(repository(source), executor);
      File dir = new File(context.getCacheDir(), "export-store-" + UUID.randomUUID());
      ExportedDay exported = exportUseCase.export(DAY, dir, true).get();
      byte[] bytes = Files.readAllBytes(new File(exported.absolutePath()).toPath());

      ImportDayUseCase importUseCase =
          new ImportDayUseCase(repository(destination), listNameProvider(), executor);
      ExportDay parsed = importUseCase.parse(bytes).get();
      ImportResult result = importUseCase.apply(parsed, DAY, Set.of("0")).get();

      assertEquals(1, result.addedCount());
      assertTrue(result.signsAdded() >= 1);
      assertTrue(result.manualCacheAdded() >= 1);
      StoreEntity importedStore = findStoreByName(destination, "Corner");
      assertNotNull(importedStore);
      List<AisleSignEntity> signs = destination.aisleSignDao().getActiveByStore(importedStore.id);
      List<AisleCacheEntity> cache =
          destination.aisleCacheDao().getByStoreAndSource(importedStore.id, LookupSource.MANUAL);
      assertEquals(1, signs.size());
      assertEquals(1, cache.size());
    } finally {
      executor.shutdown();
      source.close();
      destination.close();
    }
  }

  private static StoreEntity findStoreByName(FastShopprDatabase db, String name) {
    for (StoreEntity store : db.storeDao().getActive()) {
      if (name.equals(store.name)) return store;
    }
    return null;
  }

  private static FastShopprDatabase openDatabase(Context context) {
    return Room.inMemoryDatabaseBuilder(context, FastShopprDatabase.class)
        .addCallback(new DatabaseSeedCallback(new FakeClock()))
        .allowMainThreadQueries()
        .build();
  }

  private static ListExchangeRepositoryImpl repository(FastShopprDatabase database) {
    return new ListExchangeRepositoryImpl(
        database,
        database.shoppingListDao(),
        database.listItemDao(),
        database.storeDao(),
        new FakeClock(),
        () -> UUID.randomUUID().toString());
  }

  private static DefaultListNameProvider listNameProvider() {
    return new DefaultListNameProvider() {
      @Override
      public String defaultListName() {
        return "Shopping list";
      }

      @Override
      public String scheduledListName(LocalDate date) {
        return "Shopping list " + date;
      }
    };
  }

  private static void insertList(
      com.fastshoppr.app.data.local.dao.ShoppingListDao dao, String id, LocalDate day) {
    dao.insert(
        ShoppingListMapper.toEntity(
            new ShoppingList(
                id, "List", day, null, false, false, null, FakeClock.NOW, FakeClock.NOW)));
  }

  private static ListItem item(String listId, String storeId, String rawText) {
    return ListItem.builder()
        .id(UUID.randomUUID().toString())
        .listId(listId)
        .storeId(storeId)
        .rawText(rawText)
        .displayName(rawText)
        .normalizedText(rawText)
        .quantity(null)
        .targetDate(DAY)
        .aisle(null)
        .bay(null)
        .matchedProductName(null)
        .lookupStatus(com.fastshoppr.app.domain.model.LookupStatus.PENDING)
        .lookupSource(null)
        .source(com.fastshoppr.app.domain.model.ItemSource.TYPED)
        .isChecked(false)
        .sortPosition(0)
        .deletedAt(null)
        .createdAt(FakeClock.NOW)
        .updatedAt(FakeClock.NOW)
        .build();
  }
}
