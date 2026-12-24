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
package com.fastshoppr.app.ui.importation;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.fastshoppr.app.domain.error.InvalidExchangeFileException;
import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ImportPlan;
import com.fastshoppr.app.domain.usecase.ImportDayUseCase;
import com.fastshoppr.app.ui.common.SingleEvent;
import com.fastshoppr.app.ui.common.UiError;
import dagger.hilt.android.lifecycle.HiltViewModel;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import javax.inject.Inject;

@HiltViewModel
public final class ImportDayViewModel extends ViewModel {

  private final ImportDayUseCase importDayUseCase;
  private final MutableLiveData<ImportUiState> state = new MutableLiveData<>(ImportUiState.idle());
  private final MutableLiveData<SingleEvent<ImportUiEvent>> events = new MutableLiveData<>();

  private volatile ExportDay incoming;
  private final AtomicInteger requestId = new AtomicInteger();
  private final Set<String> selectedStoreIds = ConcurrentHashMap.newKeySet();

  @Inject
  public ImportDayViewModel(ImportDayUseCase importDayUseCase) {
    this.importDayUseCase = importDayUseCase;
  }

  public LiveData<ImportUiState> getState() {
    return state;
  }

  public LiveData<SingleEvent<ImportUiEvent>> getEvents() {
    return events;
  }

  public void parsePayload(byte[] payload) {
    int current = requestId.incrementAndGet();
    state.postValue(ImportUiState.loading());
    importDayUseCase
        .parse(payload)
        .whenComplete(
            (day, error) -> {
              if (current != requestId.get()) {
                return;
              }
              if (error != null) {
                incoming = null;
                state.postValue(ImportUiState.error(mapError(error, UiError.INVALID_IMPORT_FILE)));
                return;
              }
              incoming = day;
              synchronized (selectedStoreIds) {
                selectedStoreIds.clear();
                if (day.stores != null) {
                  for (int i = 0; i < day.stores.size(); i++) {
                    selectedStoreIds.add(String.valueOf(i));
                  }
                }
              }
              previewFor(day.sourceDate(), current);
            });
  }

  public void setTargetDate(LocalDate targetDate) {
    ExportDay day = incoming;
    if (day == null || targetDate == null) {
      return;
    }
    previewFor(targetDate, requestId.incrementAndGet());
  }

  public void toggleStore(String storeId, boolean selected) {
    ExportDay day = incoming;
    ImportUiState currentState = state.getValue();
    if (day == null
        || storeId == null
        || currentState == null
        || currentState.getTargetDate() == null) {
      return;
    }
    synchronized (selectedStoreIds) {
      if (selected) {
        selectedStoreIds.add(storeId);
      } else {
        selectedStoreIds.remove(storeId);
      }
    }
    previewFor(currentState.getTargetDate(), requestId.incrementAndGet());
  }

  public void confirmImport() {
    ExportDay day = incoming;
    ImportUiState currentState = state.getValue();
    if (day == null
        || currentState == null
        || currentState.getTargetDate() == null
        || currentState.getPlan() == null) {
      return;
    }
    ImportPlan plan = currentState.getPlan();
    if (plan.incomingCount() == 0
        && plan.groups().stream()
            .noneMatch(g -> g.selected() && (g.signCount() > 0 || g.manualCacheCount() > 0))) {
      return;
    }
    int current = requestId.incrementAndGet();
    LocalDate targetDate = currentState.getTargetDate();
    state.postValue(ImportUiState.loading());
    final Set<String> selectedSnapshot;
    synchronized (selectedStoreIds) {
      selectedSnapshot = new HashSet<>(selectedStoreIds);
    }
    importDayUseCase
        .apply(day, targetDate, selectedSnapshot)
        .whenComplete(
            (result, error) -> {
              if (current != requestId.get()) {
                return;
              }
              if (error != null) {
                state.postValue(
                    ImportUiState.error(mapError(error, UiError.IMPORT_COMMIT_FAILED), plan));
                return;
              }
              events.postValue(new SingleEvent<>(new ImportUiEvent.Imported(result)));
            });
  }

  public void reportReadError() {
    incoming = null;
    requestId.incrementAndGet();
    state.postValue(ImportUiState.error(UiError.IMPORT_FAILED));
  }

  private void previewFor(LocalDate targetDate, int current) {
    state.postValue(ImportUiState.loading());
    final Set<String> selectedSnapshot;
    synchronized (selectedStoreIds) {
      selectedSnapshot = new HashSet<>(selectedStoreIds);
    }
    importDayUseCase
        .preview(incoming, targetDate, selectedSnapshot)
        .whenComplete(
            (plan, error) -> {
              if (current != requestId.get()) {
                return;
              }
              if (error != null) {
                state.postValue(ImportUiState.error(mapError(error, UiError.IMPORT_FAILED)));
                return;
              }
              state.postValue(ImportUiState.ready(plan));
            });
  }

  private static UiError mapError(Throwable error, UiError fallback) {
    Throwable cause = error;
    while (cause != null) {
      if (cause instanceof InvalidExchangeFileException) {
        return UiError.INVALID_IMPORT_FILE;
      }
      cause = cause.getCause();
    }
    return fallback;
  }
}
