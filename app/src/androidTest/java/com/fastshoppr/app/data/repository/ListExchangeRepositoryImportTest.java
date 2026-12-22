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

    ImportPlan plan = repository.planImport(incoming, DAY);
    ImportResult result = repository.commitImport(incoming, DAY, "Shopping list");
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

    ImportResult result = repository.commitImport(incoming, target, "Shopping list " + target);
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

    ExportDay loaded = repository.loadDay(DAY);

    assertEquals(DAY.toString(), loaded.date);
    assertEquals(1, loaded.stores.size());
    assertEquals(SeedStores.WALMART_ID, loaded.stores.get(0).storeId);
    assertEquals(1, loaded.stores.get(0).items.size());
    assertEquals("milk", loaded.stores.get(0).items.get(0).rawText);
    assertFalse(loaded.stores.get(0).items.get(0).isChecked);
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
    List<ExportListItem> items =
        java.util.Arrays.stream(rawTexts)
            .map(
                rawText ->
                    new ExportListItem(
                        rawText,
                        rawText,
                        rawText,
                        SeedStores.WALMART_ID,
                        sourceDate.toString(),
                        null,
                        null,
                        null,
                        null,
                        true))
            .toList();
    return ExportDay.of(sourceDate, List.of(new ExportDay.Store(SeedStores.WALMART_ID, items)));
  }
}
