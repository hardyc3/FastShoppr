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
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.local.DatabaseSeedCallback;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.local.SeedStores;
import com.fastshoppr.app.data.local.dao.ListItemDao;
import com.fastshoppr.app.data.local.dao.ShoppingListDao;
import com.fastshoppr.app.data.local.entity.ShoppingListEntity;
import com.fastshoppr.app.data.repository.mappers.ListItemMapper;
import com.fastshoppr.app.data.repository.mappers.ShoppingListMapper;
import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ExportListItem;
import com.fastshoppr.app.domain.model.ImportPlan;
import com.fastshoppr.app.domain.model.ImportResult;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.testing.FakeClock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class ListExchangeRepositoryImportTest {

  private static final LocalDate DAY = LocalDate.of(2026, 12, 21);

  private FastShopprDatabase database;
  private ShoppingListDao listDao;
  private ListItemDao itemDao;
  private ListExchangeRepositoryImpl repository;

  @Before
  public void setUp() {
    Context context = ApplicationProvider.getApplicationContext();
    database =
        Room.inMemoryDatabaseBuilder(context, FastShopprDatabase.class)
            .addCallback(new DatabaseSeedCallback(new FakeClock()))
            .allowMainThreadQueries()
            .build();
    listDao = database.shoppingListDao();
    itemDao = database.listItemDao();
    repository =
        new ListExchangeRepositoryImpl(
            database,
            listDao,
            itemDao,
            database.storeDao(),
            new FakeClock(),
            () -> UUID.randomUUID().toString());
  }

  @After
  public void tearDown() {
    database.close();
  }

  @Test
  public void planAndCommitKeepLocalWinsAndAddNewItemsUnchecked() {
    insertList("local-list", DAY);
    insertItem("local-milk", "local-list", "milk", true, null);
    insertItem("deleted-eggs", "local-list", "eggs", true, FakeClock.NOW);
    ExportDay incoming = incoming(DAY, "milk", "eggs", "bread");

    ImportPlan plan = repository.planImport(incoming, DAY, java.util.Set.of("0", "1"));
    ImportResult result =
        repository.commitImport(incoming, DAY, "Shopping list", java.util.Set.of("0", "1"));
    List<ListItem> items =
        itemDao.getByList("local-list").stream().map(ListItemMapper::toDomain).toList();

    assertEquals(3, plan.incomingCount());
    assertEquals(1, plan.conflictCount());
    assertEquals(2, plan.addedCount());
    assertTrue(plan.groups().get(0).items().get(0).conflict());
    assertFalse(plan.groups().get(0).items().get(1).conflict());
    assertEquals("Walmart", plan.groups().get(0).storeName());
    assertEquals(2, result.addedCount());
    assertEquals(1, result.conflictCount());
    assertFalse(result.listCreated());
    assertEquals(0, result.skippedStoreCount());
    assertEquals(3, items.size());
    ListItem localMilk =
        items.stream().filter(item -> "milk".equals(item.getRawText())).findFirst().orElseThrow();
    assertTrue(localMilk.isChecked());
    assertEquals("local-milk", localMilk.getId());
    ListItem newEggs =
        items.stream().filter(item -> "eggs".equals(item.getRawText())).findFirst().orElseThrow();
    assertFalse(newEggs.isChecked());
    assertEquals(DAY, newEggs.getTargetDate());
  }

  @Test
  public void retargetCreatesListAndSetsChosenTargetDate() {
    insertList("local-list", DAY);
    insertItem("local-milk", "local-list", "milk", false, null);
    LocalDate target = DAY.plusDays(4);
    ExportDay incoming = incoming(DAY, "milk", "bread");

    ImportResult result =
        repository.commitImport(incoming, target, "Shopping list " + target, java.util.Set.of("0"));
    ShoppingListEntity created =
        listDao.getActive().stream()
            .filter(list -> target.toString().equals(list.shoppingDate))
            .findFirst()
            .orElseThrow();
    List<ListItem> items =
        itemDao.getByList(created.id).stream().map(ListItemMapper::toDomain).toList();

    assertTrue(result.listCreated());
    assertEquals(2, result.addedCount());
    assertEquals(0, result.conflictCount());
    assertEquals(0, result.skippedStoreCount());
    assertEquals(2, items.size());
    assertTrue(
        items.stream()
            .anyMatch(
                item -> "milk".equals(item.getRawText()) && target.equals(item.getTargetDate())));
    assertTrue(
        items.stream()
            .anyMatch(
                item -> "bread".equals(item.getRawText()) && target.equals(item.getTargetDate())));
  }

  @Test
  public void loadDayExcludesSoftDeletedItemsAndGroupsByStore() {
    insertList("local-list", DAY);
    insertItem("active", "local-list", "milk", false, null);
    insertItem("deleted", "local-list", "eggs", false, FakeClock.NOW);

    ExportDay loaded = repository.loadDay(DAY, false);

    assertEquals(DAY.toString(), loaded.date);
    assertEquals(1, loaded.stores.size());
    assertEquals("WALMART", loaded.stores.get(0).store.brand);
    assertEquals(1, loaded.stores.get(0).items.size());
    assertEquals("milk", loaded.stores.get(0).items.get(0).rawText);
    assertFalse(loaded.stores.get(0).items.get(0).isChecked);
  }

  @Test
  public void loadDayIncludesArchivedNonDeletedLists() {
    ShoppingList archived =
        new ShoppingList(
            "archived-list",
            "Archived",
            DAY,
            null,
            true,
            false,
            null,
            FakeClock.NOW,
            FakeClock.NOW);
    listDao.insert(ShoppingListMapper.toEntity(archived));
    insertItem("archived-item", "archived-list", "milk", false, null);

    ExportDay loaded = repository.loadDay(DAY, false);

    assertEquals(1, loaded.stores.size());
    assertEquals("milk", loaded.stores.get(0).items.get(0).rawText);
  }

  @Test
  public void unknownStoreIsSkippedButKnownStoresImport() {
    ExportDay.Store unknown =
        new ExportDay.Store(
            List.of(
                new ExportListItem(
                    "mystery",
                    "Mystery",
                    "mystery",
                    DAY.toString(),
                    null,
                    null,
                    null,
                    null,
                    false)),
            new com.fastshoppr.app.domain.model.ExportStore(
                "Unknown", "TARGET", false, false, false, null, null, null, null),
            null,
            null);
    ExportDay incoming = ExportDay.of(DAY, List.of(incoming(DAY, "bread").stores.get(0), unknown));

    ImportPlan plan = repository.planImport(incoming, DAY, java.util.Set.of("0", "1"));
    ImportResult result =
        repository.commitImport(incoming, DAY, "Shopping list", java.util.Set.of("0", "1"));

    assertEquals(1, plan.skippedStoreCount());
    assertEquals(1, plan.incomingCount());
    assertEquals(1, result.addedCount());
    assertEquals(1, result.skippedStoreCount());
  }

  @Test
  public void importedAislelessItemRemainsLookupEligibleAndAisledItemIsManual() {
    ExportListItem noAisle =
        new ExportListItem("milk", "Milk", "milk", DAY.toString(), null, null, null, null, false);
    ExportListItem hasAisle =
        new ExportListItem("eggs", "Eggs", "eggs", DAY.toString(), null, "A12", null, null, false);
    ExportDay incoming =
        ExportDay.of(
            DAY,
            List.of(
                new ExportDay.Store(
                    List.of(noAisle, hasAisle),
                    new com.fastshoppr.app.domain.model.ExportStore(
                        "Walmart", "WALMART", false, false, false, null, null, null, null),
                    null,
                    null)));

    repository.commitImport(incoming, DAY, "Shopping list", java.util.Set.of("0", "1"));
    ShoppingListEntity list = listDao.findActiveByDate(DAY.toString());
    List<ListItem> items =
        itemDao.getByList(list.id).stream().map(ListItemMapper::toDomain).toList();
    List<ListItem> pendingLookup =
        itemDao
            .getByListAndLookupStatuses(
                list.id,
                List.of(
                    com.fastshoppr.app.domain.model.LookupStatus.PENDING.name(),
                    com.fastshoppr.app.domain.model.LookupStatus.ERROR.name()))
            .stream()
            .map(ListItemMapper::toDomain)
            .toList();

    ListItem milk =
        items.stream().filter(i -> "milk".equals(i.getRawText())).findFirst().orElseThrow();
    ListItem eggs =
        items.stream().filter(i -> "eggs".equals(i.getRawText())).findFirst().orElseThrow();

    assertEquals(com.fastshoppr.app.domain.model.LookupStatus.PENDING, milk.getLookupStatus());
    assertEquals(null, milk.getLookupSource());
    assertEquals(com.fastshoppr.app.domain.model.LookupStatus.FOUND, eggs.getLookupStatus());
    assertEquals(com.fastshoppr.app.domain.model.LookupSource.MANUAL, eggs.getLookupSource());
    assertTrue(pendingLookup.stream().anyMatch(i -> "milk".equals(i.getRawText())));
    assertFalse(pendingLookup.stream().anyMatch(i -> "eggs".equals(i.getRawText())));
  }

  private void insertList(String id, LocalDate date) {
    ShoppingList list =
        new ShoppingList(
            id, "Shopping list", date, null, false, false, null, FakeClock.NOW, FakeClock.NOW);
    listDao.insert(ShoppingListMapper.toEntity(list));
  }

  private void insertItem(
      String id, String listId, String rawText, boolean checked, Long deletedAt) {
    ListItem item =
        ListItem.builder()
            .id(id)
            .listId(listId)
            .storeId(SeedStores.WALMART_ID)
            .rawText(rawText)
            .displayName(rawText)
            .normalizedText(rawText)
            .targetDate(DAY)
            .isChecked(checked)
            .sortPosition(0)
            .deletedAt(deletedAt)
            .createdAt(FakeClock.NOW)
            .updatedAt(FakeClock.NOW)
            .build();
    itemDao.insert(ListItemMapper.toEntity(item));
  }

  private static ExportDay incoming(LocalDate sourceDate, String... rawTexts) {
    List<ExportListItem> items = new java.util.ArrayList<>();
    for (String rawText : rawTexts) {
      items.add(
          new ExportListItem(
              rawText, rawText, rawText, sourceDate.toString(), null, null, null, null, true));
    }
    return ExportDay.of(
        sourceDate,
        List.of(
            new ExportDay.Store(
                items,
                new com.fastshoppr.app.domain.model.ExportStore(
                    "Walmart", "WALMART", false, false, false, null, null, null, null),
                null,
                null)));
  }
}
