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
import com.fastshoppr.app.domain.model.AisleSignCandidate;
import com.fastshoppr.app.domain.model.RecognizedLine;
import com.fastshoppr.app.domain.port.CaptureImageStorage;
import com.fastshoppr.app.domain.repository.ImageTextRecognitionRepository;
import com.fastshoppr.app.domain.usecase.CaptureAisleSignsUseCase;
import com.fastshoppr.app.domain.usecase.SaveAisleSignsUseCase;
import com.fastshoppr.app.ui.common.SingleEvent;
import com.fastshoppr.app.ui.navigation.NavArguments;
import dagger.hilt.android.lifecycle.HiltViewModel;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.inject.Inject;

@HiltViewModel
public final class AisleSignCaptureViewModel extends ViewModel {

  public enum Error {
    OCR_FAILED,
    EMPTY_OCR,
    SAVE_FAILED,
    AISLE_REQUIRED
  }

  public record UiState(
      List<AisleSignCandidate> candidates, boolean recognizing, boolean saving, Error error) {}

  private final String storeId;
  private final ImageTextRecognitionRepository recognitionRepository;
  private final CaptureImageStorage imageStore;
  private final SaveAisleSignsUseCase saveSigns;
  private final CaptureAisleSignsUseCase captureSigns;
  private final ExecutorService executor;
  private final MutableLiveData<UiState> state =
      new MutableLiveData<>(new UiState(List.of(), false, false, null));
  private final MutableLiveData<SingleEvent<Boolean>> finishedEvent = new MutableLiveData<>();

  private String imagePath;
  private long generation;
  private final AtomicBoolean saving = new AtomicBoolean(false);

  @Inject
  public AisleSignCaptureViewModel(
      SavedStateHandle savedStateHandle,
      ImageTextRecognitionRepository recognitionRepository,
      CaptureImageStorage imageStore,
      CaptureAisleSignsUseCase captureSigns,
      SaveAisleSignsUseCase saveSigns,
      ExecutorService executor) {
    this.storeId = savedStateHandle.get(NavArguments.STORE_ID);
    this.recognitionRepository = recognitionRepository;
    this.imageStore = imageStore;
    this.captureSigns = captureSigns;
    this.saveSigns = saveSigns;
    this.executor = executor;
  }

  public LiveData<UiState> getState() {
    return state;
  }

  public LiveData<SingleEvent<Boolean>> getFinishedEvent() {
    return finishedEvent;
  }

  public void onPhotoCaptured(String path) {
    if (saving.get()) {
      return;
    }
    if (path == null || path.isBlank()) {
      state.setValue(new UiState(List.of(), false, false, Error.OCR_FAILED));
      return;
    }
    discardCurrentImage();
    imagePath = path;
    long request = ++generation;
    state.postValue(new UiState(List.of(), true, false, null));
    recognitionRepository
        .recognize(path)
        .whenCompleteAsync(
            (lines, error) -> handleRecognitionResult(request, path, lines, error), executor);
  }

  private void handleRecognitionResult(
      long request, String path, List<RecognizedLine> lines, Throwable error) {
    if (request != generation) {
      imageStore.delete(path);
      return;
    }
    if (error != null) {
      imageStore.delete(path);
      imagePath = null;
      state.postValue(new UiState(List.of(), false, false, Error.OCR_FAILED));
      return;
    }
    List<AisleSignCandidate> candidates = captureSigns.execute(lines == null ? List.of() : lines);
    if (candidates.isEmpty()) {
      imageStore.delete(path);
      imagePath = null;
      state.postValue(new UiState(List.of(), false, false, Error.EMPTY_OCR));
      return;
    }
    state.postValue(new UiState(candidates, false, false, null));
  }

  public void save(List<SaveAisleSignsUseCase.AisleSignCandidateDraft> drafts) {
    if (saving.get()) {
      return;
    }
    if (drafts == null
        || drafts.isEmpty()
        || drafts.stream().anyMatch(d -> d.aisle() == null || d.aisle().isBlank())) {
      state.postValue(new UiState(currentCandidates(), false, false, Error.AISLE_REQUIRED));
      return;
    }
    if (!saving.compareAndSet(false, true)) {
      return;
    }
    state.postValue(new UiState(currentCandidates(), false, true, null));
    executor.execute(() -> executeSave(drafts));
  }

  private void executeSave(List<SaveAisleSignsUseCase.AisleSignCandidateDraft> drafts) {
    try {
      saveSigns.execute(storeId, drafts);
      discardCurrentImage();
      state.postValue(new UiState(List.of(), false, false, null));
      finishedEvent.postValue(new SingleEvent<>(true));
    } catch (RuntimeException error) {
      state.postValue(new UiState(currentCandidates(), false, false, Error.SAVE_FAILED));
      finishedEvent.postValue(new SingleEvent<>(false));
    } finally {
      saving.set(false);
    }
  }

  public void discard() {
    generation++;
    discardCurrentImage();
    finishedEvent.postValue(new SingleEvent<>(true));
  }

  private List<AisleSignCandidate> currentCandidates() {
    UiState current = state.getValue();
    return current == null ? List.of() : current.candidates();
  }

  private void discardCurrentImage() {
    if (imagePath != null) {
      imageStore.delete(imagePath);
      imagePath = null;
    }
  }

  @Override
  protected void onCleared() {
    generation++;
    discardCurrentImage();
    recognitionRepository.close();
  }
}
