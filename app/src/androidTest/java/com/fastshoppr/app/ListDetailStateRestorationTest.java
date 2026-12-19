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

import static org.junit.Assert.assertTrue;

import androidx.lifecycle.SavedStateHandle;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.domain.concurrent.MainThreadScheduler;
import com.fastshoppr.app.domain.model.ItemSource;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.port.DefaultListNameProvider;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.SettingsRepository;
import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.time.Clock;
import com.fastshoppr.app.domain.usecase.AddItemUseCase;
import com.fastshoppr.app.domain.usecase.ApplyLookupCandidateUseCase;
import com.fastshoppr.app.domain.usecase.DeferItemUseCase;
import com.fastshoppr.app.domain.usecase.DeleteItemUseCase;
import com.fastshoppr.app.domain.usecase.GetSelectedStoresUseCase;
import com.fastshoppr.app.domain.usecase.LookupItemUseCase;
import com.fastshoppr.app.domain.usecase.MoveItemToDateUseCase;
import com.fastshoppr.app.domain.usecase.ResolveDatePhraseUseCase;
import com.fastshoppr.app.domain.usecase.ReviewLookupCandidatesUseCase;
import com.fastshoppr.app.domain.usecase.SetItemAisleUseCase;
import com.fastshoppr.app.domain.usecase.SortItemsUseCase;
import com.fastshoppr.app.domain.usecase.ToggleItemCheckedUseCase;
import com.fastshoppr.app.ui.listdetail.ListDetailRow;
import com.fastshoppr.app.ui.listdetail.ListDetailUiState;
import com.fastshoppr.app.ui.listdetail.ListDetailViewModel;
import com.fastshoppr.app.ui.navigation.NavArguments;
import com.fastshoppr.app.work.OrganizingScheduler;
import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.inject.Inject;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@HiltAndroidTest
@RunWith(AndroidJUnit4.class)
public final class ListDetailStateRestorationTest {

  @Rule public final HiltAndroidRule hiltRule = new HiltAndroidRule(this);

  @Inject FastShopprDatabase database;
  @Inject ShoppingListRepository listRepository;
  @Inject ListItemRepository itemRepository;
  @Inject StoreRepository storeRepository;
  @Inject SettingsRepository settingsRepository;
  @Inject GetSelectedStoresUseCase getSelectedStoresUseCase;
  @Inject ExecutorService executorService;
  @Inject AddItemUseCase addItemUseCase;
  @Inject ToggleItemCheckedUseCase toggleItemCheckedUseCase;
  @Inject DeleteItemUseCase deleteItemUseCase;
  @Inject MoveItemToDateUseCase moveItemToDateUseCase;
  @Inject DeferItemUseCase deferItemUseCase;
  @Inject ResolveDatePhraseUseCase resolveDatePhraseUseCase;
  @Inject Clock clock;
  @Inject SetItemAisleUseCase setItemAisleUseCase;
  @Inject LookupItemUseCase lookupItemUseCase;
  @Inject ApplyLookupCandidateUseCase applyLookupCandidateUseCase;
  @Inject ReviewLookupCandidatesUseCase reviewLookupCandidatesUseCase;
  @Inject MainThreadScheduler mainThreadScheduler;
  @Inject DefaultListNameProvider defaultListNameProvider;
  @Inject OrganizingScheduler organizingScheduler;
  @Inject SortItemsUseCase sortItemsUseCase;

  private String listId;
  private String walmartId;

  @Before
  public void setUp() {
    hiltRule.inject();
    SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();
    sqlite.execSQL("DELETE FROM list_items");
    sqlite.execSQL("DELETE FROM capture_sessions");
    sqlite.execSQL("DELETE FROM shopping_lists");
    sqlite.execSQL("DELETE FROM aisle_cache");
    ShoppingList list =
        listRepository.getOrCreate(LocalDate.of(2026, 11, 7), "Restore test", null, false);
    listId = list.getId();
    Store walmart = storeRepository.findByBrand(StoreBrand.WALMART);
    walmartId = walmart.getId();
    // List detail shows store sections only when a store has items (or is pending).
    addItemUseCase.add(listId, walmartId, "milk", null, null, ItemSource.TYPED).join();
  }

  @Test
  public void draftSurvivesSimulatedProcessDeath() throws InterruptedException {
    Map<String, Object> firstSaved = new HashMap<>();
    firstSaved.put(NavArguments.LIST_ID, listId);
    SavedStateHandle firstHandle = new SavedStateHandle(firstSaved);
    InstrumentationRegistry.getInstrumentation()
        .runOnMainSync(() -> createAndSaveDraft(firstHandle));

    Map<String, Object> secondSaved = new HashMap<>();
    secondSaved.put(NavArguments.LIST_ID, listId);
    secondSaved.put("draft:" + walmartId, firstHandle.get("draft:" + walmartId));

    AtomicReference<ListDetailUiState> restored = new AtomicReference<>();
    CountDownLatch loaded = new CountDownLatch(1);
    InstrumentationRegistry.getInstrumentation()
        .runOnMainSync(
            () -> observeRestoredDraft(new SavedStateHandle(secondSaved), restored, loaded));

    assertTrue(loaded.await(5, TimeUnit.SECONDS));
    boolean found =
        restored.get().getRows().stream()
            .anyMatch(
                row ->
                    row instanceof ListDetailRow.AddItem addItem
                        && addItem.store().getId().equals(walmartId)
                        && "eggs".equals(addItem.draftText()));
    assertTrue(found);
  }

  private void createAndSaveDraft(SavedStateHandle handle) {
    ListDetailViewModel first = createViewModel(handle);
    first.saveDraft(walmartId, "eggs");
  }

  private void observeRestoredDraft(
      SavedStateHandle handle,
      AtomicReference<ListDetailUiState> restored,
      CountDownLatch loaded) {
    ListDetailViewModel second = createViewModel(handle);
    second.getState().observeForever(state -> recordRestoredState(state, restored, loaded));
  }

  private static void recordRestoredState(
      ListDetailUiState state,
      AtomicReference<ListDetailUiState> restored,
      CountDownLatch loaded) {
    if (!state.isLoading() && !state.getRows().isEmpty()) {
      restored.set(state);
      loaded.countDown();
    }
  }

  private ListDetailViewModel createViewModel(SavedStateHandle handle) {
    return new ListDetailViewModel(
        listRepository,
        itemRepository,
        storeRepository,
        settingsRepository,
        getSelectedStoresUseCase,
        executorService,
        addItemUseCase,
        toggleItemCheckedUseCase,
        deleteItemUseCase,
        moveItemToDateUseCase,
        deferItemUseCase,
        resolveDatePhraseUseCase,
        clock,
        setItemAisleUseCase,
        lookupItemUseCase,
        applyLookupCandidateUseCase,
        reviewLookupCandidatesUseCase,
        null,
        organizingScheduler,
        sortItemsUseCase,
        mainThreadScheduler,
        defaultListNameProvider,
        handle);
  }
}
