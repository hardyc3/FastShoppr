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
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.openMocks;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;
import com.fastshoppr.app.domain.concurrent.MainThreadScheduler;
import com.fastshoppr.app.domain.date.DatePhraseParser.Anchor;
import com.fastshoppr.app.domain.date.DatePhraseParser.ParsedDate;
import com.fastshoppr.app.domain.date.NearestListResolver.Resolution;
import com.fastshoppr.app.domain.lookup.StoreLookupResult;
import com.fastshoppr.app.domain.model.ItemSource;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.NearbyStore;
import com.fastshoppr.app.domain.model.NearbyStoreSource;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.model.SortDirection;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.observation.Observable;
import com.fastshoppr.app.domain.observation.Registration;
import com.fastshoppr.app.domain.port.DefaultListNameProvider;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.SettingsRepository;
import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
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
import com.fastshoppr.app.testing.DirectExecutorService;
import com.fastshoppr.app.testing.FixedClock;
import com.fastshoppr.app.ui.common.UiError;
import com.fastshoppr.app.ui.common.UiMessage;
import com.fastshoppr.app.ui.navigation.NavArguments;
import com.fastshoppr.app.work.OrganizingScheduler;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.Mock;

public final class ListDetailViewModelTest {

  @Rule
  public final InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

  @Mock private ShoppingListRepository listRepository;
  @Mock private ListItemRepository itemRepository;
  @Mock private StoreRepository storeRepository;
  @Mock private SettingsRepository settingsRepository;
  @Mock private GetSelectedStoresUseCase getSelectedStores;
  @Mock private AddItemUseCase addItemUseCase;
  @Mock private ToggleItemCheckedUseCase toggleItemCheckedUseCase;
  @Mock private DeleteItemUseCase deleteItemUseCase;
  @Mock private MoveItemToDateUseCase moveItemToDateUseCase;
  @Mock private DeferItemUseCase deferItemUseCase;
  @Mock private ResolveDatePhraseUseCase resolveDatePhraseUseCase;
  @Mock private SetItemAisleUseCase setItemAisleUseCase;
  @Mock private LookupItemUseCase lookupItemUseCase;
  @Mock private ApplyLookupCandidateUseCase applyLookupCandidateUseCase;
  @Mock private OrganizingScheduler organizingScheduler;
  @Mock private DefaultListNameProvider defaultListNames;
  @Mock private ReviewLookupCandidatesUseCase reviewLookupCandidates;

  private final FakeStream<ShoppingList> listStream = new FakeStream<>();
  private final FakeStream<List<ListItem>> itemsStream = new FakeStream<>();
  private final FakeStream<List<Store>> storesStream = new FakeStream<>();
  private final FakeMainThread mainThread = new FakeMainThread();
  private final List<ListDetailUiEvent> events = new ArrayList<>();
  private final List<ListDetailViewModel.ItemActionEvent> itemActions = new ArrayList<>();
  private final FixedClock clock = new FixedClock(1_000L);
  private AutoCloseable mocks;
  private ListDetailViewModel viewModel;

  @Before
  public void setUp() {
    events.clear();
    itemActions.clear();
    mocks = openMocks(this);
    when(listRepository.observeById(anyString())).thenReturn(listStream);
    when(itemRepository.observeByList(anyString())).thenReturn(itemsStream);
    when(storeRepository.observeActive()).thenReturn(storesStream);
    when(settingsRepository.getSortDirection()).thenReturn(SortDirection.ASC);
    when(settingsRepository.getDefaultStoreId()).thenReturn(null);
    when(settingsRepository.getLastUsedStoreId()).thenReturn(null);
    when(defaultListNames.defaultListName()).thenReturn("Shopping");
    when(resolveDatePhraseUseCase.resolve(anyString(), any(), any()))
        .thenReturn(CompletableFuture.completedFuture(Optional.empty()));
    viewModel = createViewModel();
    viewModel.getEvents().observeForever(event -> record(event.getContentIfNotHandled()));
    viewModel
        .getItemActionEvents()
        .observeForever(event -> recordAction(event.getContentIfNotHandled()));
  }

  @After
  public void tearDown() throws Exception {
    mocks.close();
  }

  @Test
  public void stateLoadsAfterAllSourcesEmit() {
    assertTrue(viewModel.getState().getValue().isLoading());

    emitList(list("list-1", LocalDate.of(2026, 12, 12), false));
    assertTrue(viewModel.getState().getValue().isLoading());
    itemsStream.emit(List.of(item("item-1", "store-1")));
    assertTrue(viewModel.getState().getValue().isLoading());
    storesStream.emit(List.of(store("store-1", "Walmart", StoreBrand.WALMART)));

    ListDetailUiState state = viewModel.getState().getValue();
    assertFalse(state.isLoading());
    assertEquals("Groceries", state.getListName());
    assertEquals(LocalDate.of(2026, 12, 12), state.getShoppingDate());
    assertNull(state.getError());
  }

  @Test
  public void missingListSurfacesNotFoundError() {
    emitList(null);
    itemsStream.emit(List.of());
    storesStream.emit(List.of());

    assertEquals(UiError.LIST_NOT_FOUND, viewModel.getState().getValue().getError());
  }

  @Test
  public void toggleSortDirectionPersistsAndRebuilds() {
    loadReady();

    viewModel.toggleSortDirection();

    assertEquals(SortDirection.DESC, viewModel.getState().getValue().getSortDirection());
    verify(settingsRepository).setSortDirection(SortDirection.DESC);
  }

  @Test
  public void addItemRejectsBlankAndOverlongText() {
    loadReady();

    viewModel.addItem("store-1", "  ");
    viewModel.addItem("store-1", "x".repeat(201));

    assertEquals(2, events.size());
    assertEquals(UiError.RAW_TEXT_REQUIRED, ((ListDetailUiEvent.ShowError) events.get(0)).error());
    assertEquals(UiError.RAW_TEXT_TOO_LONG, ((ListDetailUiEvent.ShowError) events.get(1)).error());
    verify(addItemUseCase, never()).add(anyString(), anyString(), anyString(), any(), any(), any());
  }

  @Test
  public void addItemSavesAndClearsDraft() {
    loadReady();
    when(addItemUseCase.add(
            eq("list-1"), eq("store-1"), eq("milk"), any(), any(), eq(ItemSource.TYPED)))
        .thenReturn(CompletableFuture.completedFuture(item("item-1", "store-1")));
    viewModel.saveDraft("store-1", "milk");

    viewModel.addItem("store-1", " milk ");

    verify(settingsRepository).setLastUsedStoreId("store-1");
    verify(organizingScheduler).scheduleAfterSave("list-1");
    assertEquals(UiMessage.ITEM_ADDED, ((ListDetailUiEvent.ShowMessage) events.get(0)).message());
    assertEquals("", draftStore("store-1"));
  }

  @Test
  public void addItemFailureReportsError() {
    loadReady();
    when(addItemUseCase.add(anyString(), anyString(), anyString(), any(), any(), any()))
        .thenReturn(failedFuture());

    viewModel.addItem("store-1", "milk");

    assertEquals(UiError.ADD_FAILED, ((ListDetailUiEvent.ShowError) events.get(0)).error());
  }

  @Test
  public void addItemWithResolvedDateRequestsDeferral() {
    loadReady();
    LocalDate target = LocalDate.of(2026, 12, 20);
    ParsedDate parsed =
        new ParsedDate("next week", "milk", Optional.of(target), Anchor.TODAY, false, false, null);
    Resolution resolution = new Resolution(target, Optional.empty(), true, false, "Create a list");
    ResolveDatePhraseUseCase.Result result =
        new ResolveDatePhraseUseCase.Result(
            parsed, Optional.of(target), Optional.of(resolution), false);
    when(resolveDatePhraseUseCase.resolve(anyString(), any(), any()))
        .thenReturn(CompletableFuture.completedFuture(Optional.of(result)));

    viewModel.addItem("store-1", "milk next week");

    ListDetailUiEvent.RequestDeferral event = (ListDetailUiEvent.RequestDeferral) events.get(0);
    assertEquals("milk", event.itemTextWithoutPhrase());
    assertEquals(target, event.targetListDate());
    assertNull(event.existingTargetListId());
    verify(addItemUseCase, never()).add(anyString(), anyString(), anyString(), any(), any(), any());
  }

  @Test
  public void addItemRequiringScheduleRequestsDate() {
    loadReady();
    ParsedDate parsed =
        new ParsedDate("next shop", "milk", Optional.empty(), Anchor.SCHEDULE, false, true, null);
    ResolveDatePhraseUseCase.Result result =
        new ResolveDatePhraseUseCase.Result(parsed, Optional.empty(), Optional.empty(), true);
    when(resolveDatePhraseUseCase.resolve(anyString(), any(), any()))
        .thenReturn(CompletableFuture.completedFuture(Optional.of(result)));

    viewModel.addItem("store-1", "milk next shop");

    ListDetailUiEvent.NeedsScheduleDate event = (ListDetailUiEvent.NeedsScheduleDate) events.get(0);
    assertEquals("milk", event.itemTextWithoutPhrase());
  }

  @Test
  public void confirmDeferredAddUsesExistingList() {
    loadReady();
    ShoppingList existing = list("next-1", LocalDate.of(2026, 12, 20), false);
    when(listRepository.getById("next-1")).thenReturn(existing);
    when(addItemUseCase.add(
            eq("next-1"), eq("store-1"), eq("milk"), any(), any(), eq(ItemSource.TYPED)))
        .thenReturn(CompletableFuture.completedFuture(item("item-1", "store-1")));

    viewModel.confirmDeferredAdd(
        "store-1", "milk", "milk", LocalDate.of(2026, 12, 20), "next-1", true);

    verify(addItemUseCase)
        .add(eq("next-1"), eq("store-1"), eq("milk"), any(), any(), eq(ItemSource.TYPED));
    assertEquals(
        UiMessage.ITEM_DEFERRED, ((ListDetailUiEvent.ShowMessage) events.get(0)).message());
  }

  @Test
  public void confirmDeferredAddCreatesListWhenNoneExists() {
    loadReady();
    when(listRepository.getOrCreate(any(), eq("Groceries"), eq(null), eq(false)))
        .thenReturn(list("next-1", LocalDate.of(2026, 12, 20), false));
    when(addItemUseCase.add(anyString(), anyString(), anyString(), any(), any(), any()))
        .thenReturn(CompletableFuture.completedFuture(item("item-1", "store-1")));

    viewModel.confirmDeferredAdd("store-1", "milk", "milk", LocalDate.of(2026, 12, 20), null, true);

    verify(listRepository).getOrCreate(LocalDate.of(2026, 12, 20), "Groceries", null, false);
  }

  @Test
  public void confirmDeferredAddFailureReportsError() {
    loadReady();
    when(listRepository.getById("next-1")).thenThrow(new IllegalStateException("boom"));

    viewModel.confirmDeferredAdd(
        "store-1", "milk", "milk", LocalDate.of(2026, 12, 20), "next-1", true);

    assertEquals(UiError.DEFER_FAILED, ((ListDetailUiEvent.ShowError) events.get(0)).error());
  }

  @Test
  public void setCheckedAndDeleteReportFailures() {
    loadReady();
    when(toggleItemCheckedUseCase.setChecked(anyString(), anyBoolean())).thenReturn(failedFuture());
    when(deleteItemUseCase.delete(anyString())).thenReturn(failedFuture());

    viewModel.setChecked("item-1", true);
    viewModel.deleteItem("item-1");

    assertEquals(UiError.SAVE_FAILED, ((ListDetailUiEvent.ShowError) events.get(0)).error());
    assertEquals(UiError.DELETE_FAILED, ((ListDetailUiEvent.ShowError) events.get(1)).error());
  }

  @Test
  public void deleteSuccessReportsMessage() {
    loadReady();
    when(deleteItemUseCase.delete("item-1")).thenReturn(CompletableFuture.completedFuture(null));

    viewModel.deleteItem("item-1");

    assertEquals(UiMessage.ITEM_DELETED, ((ListDetailUiEvent.ShowMessage) events.get(0)).message());
  }

  @Test
  public void setAisleRefreshLookupAndApplyCandidateReportFailures() {
    loadReady();
    when(setItemAisleUseCase.setAisle(anyString(), any(), any())).thenReturn(failedFuture());
    when(lookupItemUseCase.lookup(anyString(), anyBoolean())).thenReturn(failedFuture());
    when(applyLookupCandidateUseCase.apply(anyString(), any())).thenReturn(failedFuture());

    viewModel.setAisle("item-1", "A1", null);
    viewModel.refreshLookup("item-1");
    viewModel.applyLookupCandidate("item-1", found());

    assertEquals(3, events.size());
    assertTrue(events.get(0) instanceof ListDetailUiEvent.ShowError);
    assertTrue(events.get(1) instanceof ListDetailUiEvent.ShowError);
    assertEquals(UiError.SAVE_FAILED, ((ListDetailUiEvent.ShowError) events.get(2)).error());
  }

  @Test
  public void applyCandidateSuccessReportsAisleSaved() {
    loadReady();
    when(applyLookupCandidateUseCase.apply(anyString(), any()))
        .thenReturn(CompletableFuture.completedFuture(item("item-1", "store-1")));

    viewModel.applyLookupCandidate("item-1", found());

    assertEquals(UiMessage.AISLE_SAVED, ((ListDetailUiEvent.ShowMessage) events.get(0)).message());
  }

  @Test
  public void deferItemReportsSuccessAndFailure() {
    loadReady();
    when(moveItemToDateUseCase.move(eq("item-1"), any(), any()))
        .thenReturn(CompletableFuture.completedFuture(item("item-1", "store-1")));
    when(moveItemToDateUseCase.move(eq("item-2"), any(), any())).thenReturn(failedFuture());

    viewModel.deferItem("item-1", LocalDate.of(2026, 12, 20), "Next");
    viewModel.deferItem("item-2", LocalDate.of(2026, 12, 20), "Next");

    assertEquals(
        UiMessage.ITEM_DEFERRED, ((ListDetailUiEvent.ShowMessage) events.get(0)).message());
    assertEquals(UiError.DEFER_FAILED, ((ListDetailUiEvent.ShowError) events.get(1)).error());
  }

  @Test
  public void addStoreRejectsBlankName() {
    loadReady();

    viewModel.addStore("   ");

    assertEquals(UiError.RAW_TEXT_REQUIRED, ((ListDetailUiEvent.ShowError) events.get(0)).error());
  }

  @Test
  public void addStoreCreatesCustomStoreAndShowsSection() {
    loadReady();

    viewModel.addStore("Corner Market");

    verify(storeRepository).save(any(Store.class));
    assertTrue(
        viewModel.getState().getValue().getStores().stream()
            .anyMatch(store -> store.getName().equals("Corner Market")));
  }

  @Test
  public void addStoreFailureReportsError() {
    loadReady();
    doThrow(new IllegalStateException("boom")).when(storeRepository).save(any(Store.class));

    viewModel.addStore("Corner Market");

    assertEquals(UiError.SAVE_FAILED, ((ListDetailUiEvent.ShowError) events.get(0)).error());
  }

  @Test
  public void addExistingSupportedStoreNavigatesToBranchPicker() {
    loadReady();
    when(getSelectedStores.execute(StoreBrand.WALMART)).thenReturn(null);

    viewModel.addStore(store("walmart-1", "Walmart", StoreBrand.WALMART));

    assertEquals(
        StoreBrand.WALMART, ((ListDetailUiEvent.NavigateToBranchPicker) events.get(0)).brand());
  }

  @Test
  public void addExistingStoreSkipsBranchPickerWhenAlreadySelected() {
    loadReady();
    when(getSelectedStores.execute(StoreBrand.WALMART))
        .thenReturn(
            new NearbyStore(
                "walmart-1",
                StoreBrand.WALMART,
                "Walmart",
                null,
                null,
                null,
                null,
                null,
                null,
                NearbyStoreSource.MANUAL));

    viewModel.addStore(store("walmart-1", "Walmart", StoreBrand.WALMART));

    assertTrue(events.isEmpty());
  }

  @Test
  public void onItemNotRightFallsBackToSetAisleWhenNoCandidates() {
    when(reviewLookupCandidates.decode(any(), any()))
        .thenReturn(new ReviewLookupCandidatesUseCase.Result("item-1", false, List.of()));
    ListItem item = item("item-1", "store-1");

    viewModel.onItemNotRight(item, labels());
    viewModel.onItemNotRight(null, labels());

    assertEquals(1, itemActions.size());
    assertTrue(itemActions.get(0) instanceof ListDetailViewModel.ItemActionEvent.ShowSetAisle);
  }

  @Test
  public void onItemNotRightShowsDecodedCandidates() {
    var candidate =
        new ReviewLookupCandidatesUseCase.LabeledCandidate("item-1", found(), "Milk (A1)");
    when(reviewLookupCandidates.decode(any(), any()))
        .thenReturn(new ReviewLookupCandidatesUseCase.Result("item-1", true, List.of(candidate)));

    viewModel.onItemNotRight(item("item-1", "store-1"), labels());

    assertEquals(1, itemActions.size());
    assertTrue(itemActions.get(0) instanceof ListDetailViewModel.ItemActionEvent.ShowCandidates);
  }

  @Test
  public void autoCreatedEmptyListPrefillsUpToThreeStores() {
    when(settingsRepository.getDefaultStoreId()).thenReturn("store-1");
    when(settingsRepository.getLastUsedStoreId()).thenReturn("store-2");
    listStream.emit(list("list-1", LocalDate.of(2026, 12, 12), true));
    itemsStream.emit(List.of());
    storesStream.emit(
        List.of(
            store("store-1", "Walmart", StoreBrand.WALMART),
            store("store-2", "Smiths", StoreBrand.SMITHS),
            store("store-3", "Custom One", StoreBrand.CUSTOM),
            store("store-4", "Custom Two", StoreBrand.CUSTOM)));

    ListDetailUiState state = viewModel.getState().getValue();
    assertEquals(3, state.getStores().size());
    assertEquals("store-1", state.getStores().get(0).getId());
    assertEquals("store-2", state.getStores().get(1).getId());
  }

  @Test
  public void todayUsesInjectedClock() {
    LocalDate expected = Instant.ofEpochMilli(1_000L).atZone(ZoneId.systemDefault()).toLocalDate();

    assertEquals(expected, viewModel.today());
  }

  private ListDetailViewModel createViewModel() {
    return new ListDetailViewModel(
        listRepository,
        itemRepository,
        storeRepository,
        settingsRepository,
        getSelectedStores,
        new DirectExecutorService(),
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
        reviewLookupCandidates,
        null,
        organizingScheduler,
        new SortItemsUseCase(),
        mainThread,
        defaultListNames,
        new SavedStateHandle(Map.of(NavArguments.LIST_ID, "list-1")));
  }

  private void loadReady() {
    emitList(list("list-1", LocalDate.of(2026, 12, 12), false));
    itemsStream.emit(List.of(item("item-1", "store-1")));
    storesStream.emit(List.of(store("store-1", "Walmart", StoreBrand.WALMART)));
  }

  private void emitList(ShoppingList list) {
    listStream.emit(list);
  }

  private String draftStore(String storeId) {
    return viewModel.getState().getValue() == null
        ? ""
        : viewModel.getState().getValue().getRows().stream()
            .filter(row -> row instanceof ListDetailRow.AddItem)
            .map(row -> (ListDetailRow.AddItem) row)
            .filter(row -> row.store().getId().equals(storeId))
            .map(ListDetailRow.AddItem::draftText)
            .findFirst()
            .orElse("");
  }

  private void record(ListDetailUiEvent event) {
    if (event != null) {
      events.add(event);
    }
  }

  private void recordAction(ListDetailViewModel.ItemActionEvent event) {
    if (event != null) {
      itemActions.add(event);
    }
  }

  private static ReviewLookupCandidatesUseCase.Labels labels() {
    return new ReviewLookupCandidatesUseCase.Labels() {
      @Override
      public String unknownProduct() {
        return "Unknown";
      }

      @Override
      public String noAisle() {
        return "No aisle";
      }

      @Override
      public String baySuffix(String bay) {
        return ", bay " + bay;
      }
    };
  }

  private static StoreLookupResult.Found found() {
    return new StoreLookupResult.Found(
        "A1", "2", "Milk", "https://example.test/milk", 0.9f, LookupSource.SMITHS_HTTP);
  }

  private static ShoppingList list(String id, LocalDate date, boolean autoCreated) {
    return new ShoppingList(id, "Groceries", date, null, autoCreated, false, null, 1L, 1L);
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

  private static ListItem item(String id, String storeId) {
    return ListItem.builder()
        .id(id)
        .listId("list-1")
        .storeId(storeId)
        .rawText("milk")
        .displayName("milk")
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

  private static final class FakeStream<T> implements Observable<T> {
    private Consumer<T> consumer;

    @Override
    public Registration subscribe(Consumer<T> observer) {
      consumer = observer;
      return () -> {};
    }

    void emit(T value) {
      if (consumer != null) {
        consumer.accept(value);
      }
    }
  }

  private static final class FakeMainThread implements MainThreadScheduler {
    private boolean removedAll;

    @Override
    public void post(Runnable action) {
      action.run();
    }

    @Override
    public void removeCallbacks(Runnable action) {}

    @Override
    public void removeAll() {
      removedAll = true;
    }
  }
}
