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
package com.fastshoppr.app.ui.lists;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.openMocks;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;
import com.fastshoppr.app.domain.model.OverduePrompt;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.model.ShoppingListSummary;
import com.fastshoppr.app.domain.observation.Observable;
import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import com.fastshoppr.app.domain.time.Clock;
import com.fastshoppr.app.domain.usecase.ArchiveListUseCase;
import com.fastshoppr.app.domain.usecase.CreateListUseCase;
import com.fastshoppr.app.domain.usecase.ExportDayUseCase;
import com.fastshoppr.app.domain.usecase.FindOverduePromptUseCase;
import com.fastshoppr.app.domain.usecase.HandleOverdueListUseCase;
import com.fastshoppr.app.testing.FixedClock;
import com.fastshoppr.app.ui.common.SingleEvent;
import com.fastshoppr.app.ui.common.UiError;
import com.fastshoppr.app.ui.common.UiMessage;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.Mock;

public final class ListsViewModelTest {

  @Rule
  public final InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

  @Mock private ShoppingListRepository listRepository;
  @Mock private CreateListUseCase createListUseCase;
  @Mock private ExportDayUseCase exportDayUseCase;
  @Mock private ArchiveListUseCase archiveListUseCase;
  @Mock private FindOverduePromptUseCase findOverduePrompt;
  @Mock private HandleOverdueListUseCase handleOverdueList;
  @Mock private OverduePromptTracker overduePromptTracker;

  private AutoCloseable mocks;
  private final List<ListsUiEvent> events = new ArrayList<>();

  @Before
  public void setUp() {
    events.clear();
    mocks = openMocks(this);
  }

  @After
  public void tearDown() throws Exception {
    mocks.close();
  }

  @Test
  public void initialCreateDateUsesInjectedClock() {
    LocalDate expected = LocalDate.of(2026, 11, 24);
    long now = expected.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    Observable<List<ShoppingListSummary>> observable = observer -> () -> {};
    when(listRepository.observeActiveSummaries()).thenReturn(observable);
    when(listRepository.observeArchivedSummaries()).thenReturn(observable);
    Clock clock = new FixedClock(now);

    ListsViewModel viewModel = create(clock);

    assertEquals(expected, viewModel.initialCreateDate());
  }

  @Test
  public void checkOverdueEmitsOnePromptPerList() {
    when(listRepository.observeActiveSummaries()).thenReturn(emptyObservable());
    when(listRepository.observeArchivedSummaries()).thenReturn(emptyObservable());
    OverduePrompt prompt = prompt("past-1");
    when(findOverduePrompt.find())
        .thenReturn(CompletableFuture.completedFuture(Optional.of(prompt)));
    when(overduePromptTracker.shouldPrompt("past-1")).thenReturn(true, false);

    ListsViewModel viewModel = create(new FixedClock(1000L));
    viewModel.checkOverdue();
    viewModel.checkOverdue();

    assertEquals(1, events.size());
    assertTrue(events.get(0) instanceof ListsUiEvent.ShowOverduePrompt);
    assertEquals(
        "past-1", ((ListsUiEvent.ShowOverduePrompt) events.get(0)).prompt().pastList().getId());
    verify(overduePromptTracker).markPrompted("past-1");
  }

  @Test
  public void resolveOverdueMovesUncheckedAndReportsSuccess() {
    when(listRepository.observeActiveSummaries()).thenReturn(emptyObservable());
    when(listRepository.observeArchivedSummaries()).thenReturn(emptyObservable());
    when(handleOverdueList.apply(any(), anyString(), any(), any()))
        .thenReturn(CompletableFuture.completedFuture(null));
    ListsViewModel viewModel = create(new FixedClock(1000L));
    OverduePrompt prompt = prompt("past-1");

    viewModel.resolveOverdue(
        prompt, HandleOverdueListUseCase.Action.MOVE_UNCHECKED, "next-1", null);

    assertEquals(1, events.size());
    assertEquals(UiMessage.OVERDUE_UPDATED, ((ListsUiEvent.ShowMessage) events.get(0)).message());
  }

  @Test
  public void resolveOverdueFailureReportsError() {
    when(listRepository.observeActiveSummaries()).thenReturn(emptyObservable());
    when(listRepository.observeArchivedSummaries()).thenReturn(emptyObservable());
    CompletableFuture<Void> failed = new CompletableFuture<>();
    failed.completeExceptionally(new IllegalStateException("boom"));
    when(handleOverdueList.apply(any(), anyString(), any(), any())).thenReturn(failed);
    ListsViewModel viewModel = create(new FixedClock(1000L));

    viewModel.resolveOverdue(prompt("past-1"), HandleOverdueListUseCase.Action.MISSED, null, null);

    assertEquals(1, events.size());
    assertEquals(UiError.SAVE_FAILED, ((ListsUiEvent.ShowError) events.get(0)).error());
  }

  private ListsViewModel create(Clock clock) {
    ListsViewModel viewModel =
        new ListsViewModel(
            listRepository,
            createListUseCase,
            exportDayUseCase,
            archiveListUseCase,
            findOverduePrompt,
            handleOverdueList,
            overduePromptTracker,
            clock,
            new SavedStateHandle());
    viewModel.getEvents().observeForever(this::record);
    return viewModel;
  }

  private void record(SingleEvent<ListsUiEvent> event) {
    ListsUiEvent content = event.getContentIfNotHandled();
    if (content != null) {
      events.add(content);
    }
  }

  private static Observable<List<ShoppingListSummary>> emptyObservable() {
    return observer -> () -> {};
  }

  private static OverduePrompt prompt(String pastId) {
    ShoppingList past =
        new ShoppingList(
            pastId, "Past", LocalDate.of(2026, 11, 1), null, false, false, null, 1L, 1L);
    ShoppingList next =
        new ShoppingList(
            "next-1", "Next", LocalDate.of(2026, 12, 1), null, false, false, null, 1L, 1L);
    return new OverduePrompt(past, 2, next, LocalDate.of(2026, 12, 2), LocalDate.of(2026, 11, 20));
  }
}
