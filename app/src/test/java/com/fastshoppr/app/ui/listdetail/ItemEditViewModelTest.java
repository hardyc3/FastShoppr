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
package com.fastshoppr.app.ui.listdetail;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.openMocks;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;
import com.fastshoppr.app.domain.model.ItemSource;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.SettingsRepository;
import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.usecase.MoveItemToDateUseCase;
import com.fastshoppr.app.domain.usecase.UpdateItemUseCase;
import com.fastshoppr.app.testing.DirectExecutorService;
import com.fastshoppr.app.testing.FakeObservable;
import com.fastshoppr.app.ui.common.SingleEvent;
import com.fastshoppr.app.ui.common.UiError;
import com.fastshoppr.app.ui.navigation.NavArguments;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.Mock;

public final class ItemEditViewModelTest {

  @Rule
  public final InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

  @Mock private ListItemRepository itemRepository;
  @Mock private StoreRepository storeRepository;
  @Mock private SettingsRepository settingsRepository;
  @Mock private ShoppingListRepository shoppingListRepository;
  @Mock private UpdateItemUseCase updateItemUseCase;
  @Mock private MoveItemToDateUseCase moveItemToDateUseCase;

  private final FakeObservable<ListItem> itemStream = new FakeObservable<>();
  private final FakeObservable<List<Store>> storesStream = new FakeObservable<>();
  private final List<ItemEditUiEvent> events = new ArrayList<>();
  private AutoCloseable mocks;
  private ItemEditViewModel viewModel;

  @Before
  public void setUp() {
    events.clear();
    mocks = openMocks(this);
    when(itemRepository.observeById("item-1")).thenReturn(itemStream);
    when(storeRepository.observeActive()).thenReturn(storesStream);
    viewModel = createViewModel();
    viewModel.getEvents().observeForever(this::recordEvent);
  }

  @After
  public void tearDown() throws Exception {
    mocks.close();
  }

  @Test
  public void stateStaysLoadingUntilItemAndStoresEmit() {
    assertTrue(viewModel.getState().getValue().isLoading());

    storesStream.emit(List.of(store("store-1", "Walmart", StoreBrand.WALMART)));
    assertTrue(viewModel.getState().getValue().isLoading());

    itemStream.emit(item());
    ItemEditUiState state = viewModel.getState().getValue();

    assertFalse(state.isLoading());
    assertEquals("milk", state.getRawText());
    assertEquals("Milk", state.getDisplayName());
    assertEquals("2", state.getQuantity());
    assertEquals("A1", state.getAisle());
    assertEquals("3", state.getBay());
    assertEquals(LocalDate.of(2026, 12, 12), state.getTargetDate());
    assertEquals("store-1", state.getSelectedStoreId());
    assertEquals("Walmart", state.getSelectedStoreName());
    assertNull(state.getError());
  }

  @Test
  public void missingItemSurfacesNotFoundError() {
    storesStream.emit(List.of(store("store-1", "Walmart", StoreBrand.WALMART)));

    itemStream.emit(null);

    assertFalse(viewModel.getState().getValue().isLoading());
    assertEquals(UiError.ITEM_NOT_FOUND, viewModel.getState().getValue().getError());
  }

  @Test
  public void selectStoreChangesSelectionAndResolvesName() {
    loadReady();

    viewModel.selectStore("store-2");

    assertEquals("store-2", viewModel.getState().getValue().getSelectedStoreId());
    assertEquals("Smiths", viewModel.getState().getValue().getSelectedStoreName());
  }

  @Test
  public void selectDateChangesTargetDate() {
    loadReady();
    LocalDate next = LocalDate.of(2026, 12, 20);

    viewModel.selectDate(next);

    assertEquals(next, viewModel.getState().getValue().getTargetDate());
  }

  @Test
  public void saveRejectsBlankRawText() {
    loadReady();

    viewModel.save("   ", "Milk", "2", "A1", "3");

    assertEquals(1, events.size());
    assertEquals(UiError.RAW_TEXT_REQUIRED, ((ItemEditUiEvent.ShowError) events.get(0)).error());
    verify(updateItemUseCase, never()).update(any(), any(), any(), any(), any(), any(), any());
  }

  @Test
  public void saveRejectsOverlongRawText() {
    loadReady();

    viewModel.save("x".repeat(201), "Milk", "2", "A1", "3");

    assertEquals(UiError.RAW_TEXT_TOO_LONG, ((ItemEditUiEvent.ShowError) events.get(0)).error());
  }

  @Test
  public void saveWithoutItemReportsNotFound() {
    storesStream.emit(List.of(store("store-1", "Walmart", StoreBrand.WALMART)));
    itemStream.emit(null);

    viewModel.save("milk", "Milk", "2", "A1", "3");

    assertEquals(UiError.ITEM_NOT_FOUND, ((ItemEditUiEvent.ShowError) events.get(0)).error());
    verify(updateItemUseCase, never()).update(any(), any(), any(), any(), any(), any(), any());
  }

  @Test
  public void saveSameDateUpdatesInPlace() {
    loadReady();
    when(updateItemUseCase.update(
            eq("item-1"), eq("milk"), eq("Milk"), eq("2"), eq("store-1"), eq("A1"), eq("3")))
        .thenReturn(CompletableFuture.completedFuture(item()));

    viewModel.save(" milk ", "Milk", "2", "A1", "3");

    verify(moveItemToDateUseCase, never()).move(any(), any(), any());
    verify(settingsRepository).setLastUsedStoreId("store-1");
    assertEquals(1, events.size());
    assertTrue(events.get(0) instanceof ItemEditUiEvent.Saved);
  }

  @Test
  public void saveChangedDateMovesItemUsingCurrentListName() {
    loadReady();
    LocalDate next = LocalDate.of(2026, 12, 20);
    when(shoppingListRepository.getById("list-1"))
        .thenReturn(list("list-1", LocalDate.of(2026, 12, 12)));
    when(moveItemToDateUseCase.move("item-1", next, "Groceries"))
        .thenReturn(CompletableFuture.completedFuture(item()));
    when(updateItemUseCase.update(any(), any(), any(), any(), any(), any(), any()))
        .thenReturn(CompletableFuture.completedFuture(item()));
    viewModel.selectDate(next);

    viewModel.save("milk", "Milk", "2", "A1", "3");

    verify(moveItemToDateUseCase).move("item-1", next, "Groceries");
    assertTrue(events.get(0) instanceof ItemEditUiEvent.Saved);
  }

  @Test
  public void saveFailureReportsSaveFailed() {
    loadReady();
    when(updateItemUseCase.update(any(), any(), any(), any(), any(), any(), any()))
        .thenReturn(failedFuture());

    viewModel.save("milk", "Milk", "2", "A1", "3");

    assertEquals(UiError.SAVE_FAILED, ((ItemEditUiEvent.ShowError) events.get(0)).error());
    verify(settingsRepository, never()).setLastUsedStoreId(anyString());
  }

  @Test
  public void onClearedStopsObservingSources() {
    assertEquals(1, itemStream.subscriberCount());
    assertEquals(1, storesStream.subscriberCount());

    viewModel.onCleared();

    assertEquals(0, itemStream.subscriberCount());
    assertEquals(0, storesStream.subscriberCount());
  }

  private void recordEvent(SingleEvent<ItemEditUiEvent> event) {
    ItemEditUiEvent content = event.getContentIfNotHandled();
    if (content != null) {
      events.add(content);
    }
  }

  private ItemEditViewModel createViewModel() {
    return new ItemEditViewModel(
        itemRepository,
        storeRepository,
        settingsRepository,
        shoppingListRepository,
        updateItemUseCase,
        moveItemToDateUseCase,
        new DirectExecutorService(),
        new SavedStateHandle(Map.of(NavArguments.ITEM_ID, "item-1")));
  }

  private void loadReady() {
    itemStream.emit(item());
    storesStream.emit(
        List.of(
            store("store-1", "Walmart", StoreBrand.WALMART),
            store("store-2", "Smiths", StoreBrand.SMITHS)));
  }

  private static ShoppingList list(String id, LocalDate date) {
    return new ShoppingList(id, "Groceries", date, null, false, false, null, 1L, 1L);
  }

  private static Store store(String id, String name, StoreBrand brand) {
    return new Store(
        id,
        brand,
        name,
        null,
        null,
        null,
        null,
        null,
        null,
        brand == StoreBrand.CUSTOM,
        false,
        false,
        1L,
        1L);
  }

  private static ListItem item() {
    return ListItem.builder()
        .id("item-1")
        .listId("list-1")
        .storeId("store-1")
        .rawText("milk")
        .displayName("Milk")
        .quantity("2")
        .aisle("A1")
        .bay("3")
        .targetDate(LocalDate.of(2026, 12, 12))
        .source(ItemSource.TYPED)
        .createdAt(1L)
        .updatedAt(1L)
        .build();
  }

  private static <T> CompletableFuture<T> failedFuture() {
    CompletableFuture<T> future = new CompletableFuture<>();
    future.completeExceptionally(new IllegalStateException("boom"));
    return future;
  }
}
