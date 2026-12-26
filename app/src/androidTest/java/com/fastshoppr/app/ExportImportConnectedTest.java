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
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.nfc.NdefMessage;
import android.nfc.NfcAdapter;
import android.os.Parcelable;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.local.DatabaseSeedCallback;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.local.SeedStores;
import com.fastshoppr.app.data.local.dao.ListItemDao;
import com.fastshoppr.app.data.local.dao.ShoppingListDao;
import com.fastshoppr.app.data.repository.ListExchangeRepositoryImpl;
import com.fastshoppr.app.data.repository.mappers.ListItemMapper;
import com.fastshoppr.app.data.repository.mappers.ShoppingListMapper;
import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ExportedDay;
import com.fastshoppr.app.domain.model.ImportResult;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.port.DefaultListNameProvider;
import com.fastshoppr.app.domain.usecase.ExportDayUseCase;
import com.fastshoppr.app.domain.usecase.ImportDayUseCase;
import com.fastshoppr.app.testing.FakeClock;
import com.fastshoppr.app.ui.common.NfcJsonTransfer;
import java.io.File;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class ExportImportConnectedTest {

  private static final LocalDate DAY = LocalDate.of(2026, 12, 21);

  @Test
  public void exportedFileRoundTripsThroughNfcPayloadAndImportsWithLocalWins() throws Exception {
    Context context = ApplicationProvider.getApplicationContext();
    ExecutorService executor = Executors.newSingleThreadExecutor();
    FastShopprDatabase source = openDatabase(context);
    FastShopprDatabase destination = openDatabase(context);
    try {
      ShoppingListDao sourceLists = source.shoppingListDao();
      ListItemDao sourceItems = source.listItemDao();
      insertList(sourceLists, "source-list", DAY);
      insertItem(sourceItems, "source-milk", "source-list", "milk", "milk", false, null);
      insertItem(sourceItems, "source-eggs", "source-list", "eggs", "eggs", false, null);

      ExportDayUseCase exportUseCase = new ExportDayUseCase(repository(source), executor);
      File directory = new File(context.getCacheDir(), "export-connected-" + UUID.randomUUID());
      ExportedDay exported = exportUseCase.export(DAY, directory, false).get();
      assertTrue(new File(exported.absolutePath()).exists());
      assertEquals(9, source.getOpenHelper().getWritableDatabase().getVersion());

      NdefMessage message = NfcJsonTransfer.message(exported.payloadBytes());
      Intent receivedIntent = new Intent(NfcAdapter.ACTION_NDEF_DISCOVERED);
      receivedIntent.putExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, new Parcelable[] {message});
      byte[] received = NfcJsonTransfer.read(receivedIntent);
      assertTrue(java.util.Arrays.equals(exported.payloadBytes(), received));

      ImportDayUseCase importUseCase =
          new ImportDayUseCase(repository(destination), listNameProvider(), executor);
      ExportDay parsed = importUseCase.parse(received).get();
      ShoppingListDao destinationLists = destination.shoppingListDao();
      ListItemDao destinationItems = destination.listItemDao();
      insertList(destinationLists, "local-list", DAY);
      insertItem(destinationItems, "local-milk", "local-list", "milk", "milk", true, null);

      ImportResult result =
          importUseCase.apply(parsed, parsed.sourceDate(), java.util.Set.of("0")).get();
      List<ListItem> imported =
          destinationItems.getByList("local-list").stream().map(ListItemMapper::toDomain).toList();

      assertEquals(1, result.addedCount());
      assertEquals(1, result.conflictCount());
      assertFalse(result.listCreated());
      assertEquals(2, imported.size());
      ListItem localMilk =
          imported.stream()
              .filter(item -> "milk".equals(item.getRawText()))
              .findFirst()
              .orElseThrow();
      ListItem newEggs =
          imported.stream()
              .filter(item -> "eggs".equals(item.getRawText()))
              .findFirst()
              .orElseThrow();
      assertEquals("milk", localMilk.getRawText());
      assertTrue(localMilk.isChecked());
      assertEquals("eggs", newEggs.getRawText());
      assertFalse(newEggs.isChecked());
      assertEquals(9, destination.getOpenHelper().getWritableDatabase().getVersion());
    } finally {
      executor.shutdown();
      source.close();
      destination.close();
    }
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
      public String scheduledListName(LocalDate shoppingDate) {
        return "Shopping list " + shoppingDate;
      }
    };
  }

  private static void insertList(ShoppingListDao dao, String id, LocalDate date) {
    ShoppingList list =
        new ShoppingList(
            id, "Shopping list", date, null, false, false, null, FakeClock.NOW, FakeClock.NOW);
    dao.insert(ShoppingListMapper.toEntity(list));
  }

  private static void insertItem(
      ListItemDao dao,
      String id,
      String listId,
      String rawText,
      String displayName,
      boolean checked,
      Long deletedAt) {
    ListItem item =
        ListItem.builder()
            .id(id)
            .listId(listId)
            .storeId(SeedStores.WALMART_ID)
            .rawText(rawText)
            .displayName(displayName)
            .normalizedText(rawText)
            .targetDate(DAY)
            .isChecked(checked)
            .sortPosition(0)
            .deletedAt(deletedAt)
            .createdAt(FakeClock.NOW)
            .updatedAt(FakeClock.NOW)
            .build();
    dao.insert(ListItemMapper.toEntity(item));
  }
}
