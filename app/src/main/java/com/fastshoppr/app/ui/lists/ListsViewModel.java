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

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;
import com.fastshoppr.app.domain.date.LocalDateTimes;
import com.fastshoppr.app.domain.model.ExportedDay;
import com.fastshoppr.app.domain.model.OverduePrompt;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.model.ShoppingListSummary;
import com.fastshoppr.app.domain.observation.Registration;
import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import com.fastshoppr.app.domain.time.Clock;
import com.fastshoppr.app.domain.usecase.ArchiveListUseCase;
import com.fastshoppr.app.domain.usecase.CreateListUseCase;
import com.fastshoppr.app.domain.usecase.ExportDayUseCase;
import com.fastshoppr.app.domain.usecase.FindOverduePromptUseCase;
import com.fastshoppr.app.domain.usecase.HandleOverdueListUseCase;
import com.fastshoppr.app.ui.common.SingleEvent;
import com.fastshoppr.app.ui.common.UiError;
import com.fastshoppr.app.ui.common.UiMessage;
import dagger.hilt.android.lifecycle.HiltViewModel;
import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.inject.Inject;

@HiltViewModel
public final class ListsViewModel extends ViewModel {

  private static final String KEY_SHOW_ARCHIVED = "show_archived";

  private final ShoppingListRepository listRepository;
  private final CreateListUseCase createListUseCase;
  private final ExportDayUseCase exportDayUseCase;
  private final ArchiveListUseCase archiveListUseCase;
  private final FindOverduePromptUseCase findOverduePrompt;
  private final HandleOverdueListUseCase handleOverdueList;
  private final OverduePromptTracker overduePromptTracker;
  private final Clock clock;
  private final SavedStateHandle savedStateHandle;

  private final MutableLiveData<ListsUiState> state = new MutableLiveData<>(ListsUiState.loading());
  private final MutableLiveData<SingleEvent<ListsUiEvent>> events = new MutableLiveData<>();
  private final Registration activeRegistration;
  private final Registration archivedRegistration;

  private List<ShoppingListSummary> active = List.of();
  private List<ShoppingListSummary> archived = List.of();
  private boolean activeLoaded;
  private boolean archivedLoaded;

  @Inject
  public ListsViewModel(
      ShoppingListRepository listRepository,
      CreateListUseCase createListUseCase,
      ExportDayUseCase exportDayUseCase,
      ArchiveListUseCase archiveListUseCase,
      FindOverduePromptUseCase findOverduePrompt,
      HandleOverdueListUseCase handleOverdueList,
      OverduePromptTracker overduePromptTracker,
      Clock clock,
      SavedStateHandle savedStateHandle) {
    this.listRepository = listRepository;
    this.createListUseCase = createListUseCase;
    this.exportDayUseCase = exportDayUseCase;
    this.archiveListUseCase = archiveListUseCase;
    this.findOverduePrompt = findOverduePrompt;
    this.handleOverdueList = handleOverdueList;
    this.overduePromptTracker = overduePromptTracker;
    this.clock = clock;
    this.savedStateHandle = savedStateHandle;
    this.activeRegistration =
        listRepository.observeActiveSummaries().subscribe(this::onActiveChanged);
    this.archivedRegistration =
        listRepository.observeArchivedSummaries().subscribe(this::onArchivedChanged);
  }

  public LiveData<ListsUiState> getState() {
    return state;
  }

  public LiveData<SingleEvent<ListsUiEvent>> getEvents() {
    return events;
  }

  /** Initial value for the create-list date picker. */
  public LocalDate initialCreateDate() {
    return LocalDateTimes.today(clock);
  }

  public void toggleShowArchived() {
    boolean showArchived = !isShowingArchived();
    savedStateHandle.set(KEY_SHOW_ARCHIVED, showArchived);
    rebuild();
  }

  public void createList(LocalDate shoppingDate, String listName) {
    createListUseCase
        .create(shoppingDate, listName, null, false)
        .whenComplete(this::onCreateListComplete);
  }

  private void onCreateListComplete(ShoppingList list, Throwable error) {
    if (error != null) {
      events.postValue(new SingleEvent<>(new ListsUiEvent.ShowError(UiError.CREATE_FAILED)));
      return;
    }
    events.postValue(new SingleEvent<>(new ListsUiEvent.OpenList(list.getId())));
  }

  /** Exports one day to a file in the supplied app-private directory. */
  public void exportDay(LocalDate day, File exportDirectory, boolean includeStoreData) {
    exportDayUseCase
        .export(day, exportDirectory, includeStoreData)
        .whenComplete(this::onExportComplete);
  }

  private void onExportComplete(ExportedDay exported, Throwable error) {
    if (error != null) {
      events.postValue(new SingleEvent<>(new ListsUiEvent.ShowError(UiError.EXPORT_FAILED)));
      return;
    }
    events.postValue(new SingleEvent<>(new ListsUiEvent.ExportReady(exported)));
  }

  public void archiveList(String listId) {
    archiveListUseCase.archive(listId).whenComplete(this::onArchiveListComplete);
  }

  private void onArchiveListComplete(Void ignored, Throwable error) {
    if (error != null) {
      events.postValue(new SingleEvent<>(new ListsUiEvent.ShowError(UiError.ARCHIVE_FAILED)));
      return;
    }
    events.postValue(new SingleEvent<>(new ListsUiEvent.ShowMessage(UiMessage.LIST_ARCHIVED)));
  }

  /** Checks for one overdue list and emits at most one prompt per list per process. */
  public void checkOverdue() {
    findOverduePrompt.find().whenComplete(this::onOverduePromptFound);
  }

  private void onOverduePromptFound(Optional<OverduePrompt> prompt, Throwable error) {
    if (error != null || prompt == null || prompt.isEmpty()) {
      return;
    }
    OverduePrompt value = prompt.get();
    if (!overduePromptTracker.shouldPrompt(value.pastList().getId())) {
      return;
    }
    overduePromptTracker.markPrompted(value.pastList().getId());
    events.postValue(new SingleEvent<>(new ListsUiEvent.ShowOverduePrompt(value)));
  }

  /** Applies the user's overdue choice and reports success or failure. */
  public void resolveOverdue(
      OverduePrompt prompt,
      HandleOverdueListUseCase.Action action,
      String targetListId,
      LocalDate createDate) {
    if (prompt == null || action == HandleOverdueListUseCase.Action.KEEP) {
      return;
    }
    String pastListId = prompt.pastList().getId();
    handleOverdueList
        .apply(action, pastListId, targetListId, createDate)
        .whenComplete(this::onOverdueResolved);
  }

  private void onOverdueResolved(Void ignored, Throwable error) {
    if (error != null) {
      events.postValue(new SingleEvent<>(new ListsUiEvent.ShowError(UiError.SAVE_FAILED)));
      return;
    }
    events.postValue(new SingleEvent<>(new ListsUiEvent.ShowMessage(UiMessage.OVERDUE_UPDATED)));
  }

  private void onActiveChanged(List<ShoppingListSummary> summaries) {
    active = summaries == null ? List.of() : summaries;
    activeLoaded = true;
    rebuild();
  }

  private void onArchivedChanged(List<ShoppingListSummary> summaries) {
    archived = summaries == null ? List.of() : summaries;
    archivedLoaded = true;
    rebuild();
  }

  private void rebuild() {
    if (!activeLoaded || !archivedLoaded) {
      state.setValue(ListsUiState.loading());
      return;
    }

    LocalDate today = LocalDateTimes.today(clock);
    List<ShoppingListSummary> upcoming = new ArrayList<>();
    List<ShoppingListSummary> past = new ArrayList<>();
    for (ShoppingListSummary summary : active) {
      if (summary.getList().getShoppingDate().isBefore(today)) {
        past.add(summary);
      } else {
        upcoming.add(summary);
      }
    }

    boolean showArchived = isShowingArchived();
    List<ListRow> rows = new ArrayList<>();
    if (!upcoming.isEmpty()) {
      rows.add(new ListRow.SectionHeader(ListRow.Section.UPCOMING));
      upcoming.forEach(summary -> rows.add(new ListRow.ListEntry(summary)));
    }
    if (!past.isEmpty()) {
      rows.add(new ListRow.SectionHeader(ListRow.Section.PAST));
      past.forEach(summary -> rows.add(new ListRow.ListEntry(summary)));
    }
    if (showArchived && !archived.isEmpty()) {
      rows.add(new ListRow.SectionHeader(ListRow.Section.ARCHIVED));
      archived.forEach(summary -> rows.add(new ListRow.ListEntry(summary)));
    }

    state.setValue(new ListsUiState(false, rows, showArchived, rows.isEmpty(), null));
  }

  private boolean isShowingArchived() {
    return Boolean.TRUE.equals(savedStateHandle.get(KEY_SHOW_ARCHIVED));
  }

  @Override
  protected void onCleared() {
    activeRegistration.close();
    archivedRegistration.close();
  }
}
