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
package com.fastshoppr.app.ui.settings;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.SortDirection;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.text.TextNormalizer;
import com.fastshoppr.app.domain.time.Clock;
import com.fastshoppr.app.domain.usecase.DeleteAisleSignUseCase;
import com.fastshoppr.app.domain.usecase.ListAisleSignsUseCase;
import com.fastshoppr.app.ui.common.SingleEvent;
import com.fastshoppr.app.ui.navigation.NavArguments;
import dagger.hilt.android.lifecycle.HiltViewModel;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import javax.inject.Inject;

@HiltViewModel
public final class AisleSignsViewModel extends ViewModel {

  public record UiState(String storeName, List<AisleSign> signs, boolean loading, boolean failed) {}

  private final String storeId;
  private final StoreRepository storeRepository;
  private final AisleSignRepository signRepository;
  private final ListAisleSignsUseCase listSigns;
  private final DeleteAisleSignUseCase deleteSign;
  private final Clock clock;
  private final ExecutorService executor;
  private final MutableLiveData<UiState> state =
      new MutableLiveData<>(new UiState("", List.of(), true, false));
  private final MutableLiveData<SingleEvent<Boolean>> operationEvent = new MutableLiveData<>();

  @Inject
  public AisleSignsViewModel(
      SavedStateHandle savedStateHandle,
      StoreRepository storeRepository,
      AisleSignRepository signRepository,
      ListAisleSignsUseCase listSigns,
      DeleteAisleSignUseCase deleteSign,
      Clock clock,
      ExecutorService executor) {
    this.storeId = savedStateHandle.get(NavArguments.STORE_ID);
    this.storeRepository = storeRepository;
    this.signRepository = signRepository;
    this.listSigns = listSigns;
    this.deleteSign = deleteSign;
    this.clock = clock;
    this.executor = executor;
  }

  public LiveData<UiState> getState() {
    return state;
  }

  public LiveData<SingleEvent<Boolean>> getOperationEvent() {
    return operationEvent;
  }

  public String getStoreId() {
    return storeId;
  }

  public void load() {
    UiState current = state.getValue();
    state.postValue(
        new UiState(
            current == null ? "" : current.storeName(),
            current == null ? List.of() : current.signs(),
            true,
            false));
    executor.execute(this::loadInBackground);
  }

  private void loadInBackground() {
    try {
      String storeName = storeRepository.getById(storeId).getName();
      List<AisleSign> signs = listSigns.execute(storeId, SortDirection.ASC);
      state.postValue(new UiState(storeName, signs, false, false));
    } catch (RuntimeException error) {
      state.postValue(new UiState("", List.of(), false, true));
    }
  }

  public void delete(String signId) {
    executor.execute(() -> deleteInBackground(signId));
  }

  private void deleteInBackground(String signId) {
    try {
      deleteSign.execute(signId);
      operationEvent.postValue(new SingleEvent<>(true));
      load();
    } catch (RuntimeException error) {
      operationEvent.postValue(new SingleEvent<>(false));
    }
  }

  public void update(String signId, String aisle, String bay, String categoryText) {
    executor.execute(() -> updateInBackground(signId, aisle, bay, categoryText));
  }

  private void updateInBackground(String signId, String aisle, String bay, String categoryText) {
    try {
      AisleSign existing = signRepository.getById(signId);
      if (existing == null || existing.isDeleted()) {
        throw new IllegalArgumentException("Aisle sign is no longer active");
      }
      String normalized = TextNormalizer.normalizeForLookup(categoryText);
      List<String> tokens =
          normalized.isBlank() ? List.of() : Arrays.asList(normalized.split("\\s+"));
      signRepository.update(
          new AisleSign(
              existing.getId(),
              existing.getStoreId(),
              existing.getRawOcrText(),
              tokens,
              aisle,
              bay,
              existing.getConfidence(),
              existing.getCreatedAt(),
              clock.nowMillis(),
              null));
      operationEvent.postValue(new SingleEvent<>(true));
      load();
    } catch (RuntimeException error) {
      operationEvent.postValue(new SingleEvent<>(false));
    }
  }
}
