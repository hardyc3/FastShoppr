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
import androidx.lifecycle.ViewModel;
import com.fastshoppr.app.domain.ai.ItemNameCleanerCoordinator;
import com.fastshoppr.app.domain.model.AiAvailability;
import com.fastshoppr.app.domain.model.InkData;
import com.fastshoppr.app.domain.model.NearbyStore;
import com.fastshoppr.app.domain.model.RecognizedLine;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.InkRecognitionRepository;
import com.fastshoppr.app.domain.repository.SettingsRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.usecase.DeleteAllDataUseCase;
import com.fastshoppr.app.domain.usecase.ForgetSelectedStoreUseCase;
import com.fastshoppr.app.domain.usecase.GetSelectedStoresUseCase;
import com.fastshoppr.app.ui.common.SingleEvent;
import dagger.hilt.android.lifecycle.HiltViewModel;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import javax.inject.Inject;

@HiltViewModel
public final class SettingsViewModel extends ViewModel {

  public enum AiStatus {
    CHECKING,
    AVAILABLE,
    DOWNLOADABLE,
    DOWNLOADING,
    UNAVAILABLE,
    QUOTA_EXCEEDED,
    DOWNLOAD_FAILED
  }

  public enum StoreMessage {
    STORE_REMOVED,
    STORE_CLEAR_FAILED
  }

  public enum InkModelDeleteStatus {
    IDLE,
    DELETING,
    DELETED,
    FAILED
  }

  private static final InkRecognitionRepository NO_OP_INK_REPOSITORY =
      new InkRecognitionRepository() {
        @Override
        public void prepareModel(ModelListener listener) {
          listener.onReady();
        }

        @Override
        public CompletableFuture<List<RecognizedLine>> recognize(InkData ink) {
          return CompletableFuture.completedFuture(List.of());
        }

        @Override
        public void close() {}
      };

  public static final class SettingsUiState {
    private final boolean aiCleanupEnabled;
    private final boolean signLookupEnabled;
    private final boolean aisleSignAiEnabled;
    private final AiStatus aiStatus;
    private final long downloadedBytes;
    private final Map<StoreBrand, NearbyStore> selectedStores;
    private final List<Store> stores;
    private final List<Store> deletedStores;
    private final InkModelDeleteStatus inkModelDeleteStatus;

    SettingsUiState(
        boolean aiCleanupEnabled,
        boolean signLookupEnabled,
        boolean aisleSignAiEnabled,
        AiStatus aiStatus,
        long downloadedBytes,
        Map<StoreBrand, NearbyStore> selectedStores,
        List<Store> stores,
        List<Store> deletedStores,
        InkModelDeleteStatus inkModelDeleteStatus) {
      this.aiCleanupEnabled = aiCleanupEnabled;
      this.signLookupEnabled = signLookupEnabled;
      this.aisleSignAiEnabled = aisleSignAiEnabled;
      this.aiStatus = aiStatus;
      this.downloadedBytes = downloadedBytes;
      this.selectedStores = selectedStores;
      this.stores = stores;
      this.deletedStores = deletedStores;
      this.inkModelDeleteStatus = inkModelDeleteStatus;
    }

    public boolean isAiCleanupEnabled() {
      return aiCleanupEnabled;
    }

    public AiStatus getAiStatus() {
      return aiStatus;
    }

    public boolean isSignLookupEnabled() {
      return signLookupEnabled;
    }

    public boolean isAisleSignAiEnabled() {
      return aisleSignAiEnabled;
    }

    public long getDownloadedBytes() {
      return downloadedBytes;
    }

    public Map<StoreBrand, NearbyStore> getSelectedStores() {
      return selectedStores;
    }

    public List<Store> getStores() {
      return stores;
    }

    public List<Store> getDeletedStores() {
      return deletedStores;
    }

    public InkModelDeleteStatus getInkModelDeleteStatus() {
      return inkModelDeleteStatus;
    }
  }

  private final SettingsRepository settingsRepository;
  private final ItemNameCleanerCoordinator cleanerCoordinator;
  private final DeleteAllDataUseCase deleteAllDataUseCase;
  private final ForgetSelectedStoreUseCase forgetSelectedStore;
  private final GetSelectedStoresUseCase getSelectedStores;
  private final InkRecognitionRepository inkRecognitionRepository;
  private final StoreRepository storeRepository;
  private final ExecutorService executor;

  private final MutableLiveData<SettingsUiState> state = new MutableLiveData<>();
  private final MutableLiveData<SingleEvent<Boolean>> deleteEvent = new MutableLiveData<>();
  private final MutableLiveData<SingleEvent<StoreMessage>> storeMessageEvent =
      new MutableLiveData<>();
  private final MutableLiveData<SingleEvent<Boolean>> inkModelDeleteEvent = new MutableLiveData<>();

  private boolean aiCleanupEnabled;
  private boolean signLookupEnabled;
  private boolean aisleSignAiEnabled;
  private AiStatus aiStatus = AiStatus.CHECKING;
  private long downloadedBytes;
  private Map<StoreBrand, NearbyStore> selectedStores = Collections.emptyMap();
  private List<Store> stores = List.of();
  private List<Store> deletedStores = List.of();
  private InkModelDeleteStatus inkModelDeleteStatus = InkModelDeleteStatus.IDLE;
  private int generation;

  public SettingsViewModel(
      SettingsRepository settingsRepository,
      ItemNameCleanerCoordinator cleanerCoordinator,
      DeleteAllDataUseCase deleteAllDataUseCase,
      ForgetSelectedStoreUseCase forgetSelectedStore,
      GetSelectedStoresUseCase getSelectedStores,
      InkRecognitionRepository inkRecognitionRepository) {
    this(
        settingsRepository,
        cleanerCoordinator,
        deleteAllDataUseCase,
        forgetSelectedStore,
        getSelectedStores,
        inkRecognitionRepository,
        null,
        null);
  }

  public SettingsViewModel(
      SettingsRepository settingsRepository,
      ItemNameCleanerCoordinator cleanerCoordinator,
      DeleteAllDataUseCase deleteAllDataUseCase,
      ForgetSelectedStoreUseCase forgetSelectedStore,
      GetSelectedStoresUseCase getSelectedStores,
      InkRecognitionRepository inkRecognitionRepository,
      StoreRepository storeRepository) {
    this(
        settingsRepository,
        cleanerCoordinator,
        deleteAllDataUseCase,
        forgetSelectedStore,
        getSelectedStores,
        inkRecognitionRepository,
        storeRepository,
        null);
  }

  public SettingsViewModel(
      SettingsRepository settingsRepository,
      ItemNameCleanerCoordinator cleanerCoordinator,
      DeleteAllDataUseCase deleteAllDataUseCase,
      ForgetSelectedStoreUseCase forgetSelectedStore,
      GetSelectedStoresUseCase getSelectedStores,
      InkRecognitionRepository inkRecognitionRepository,
      ExecutorService executor) {
    this(
        settingsRepository,
        cleanerCoordinator,
        deleteAllDataUseCase,
        forgetSelectedStore,
        getSelectedStores,
        inkRecognitionRepository,
        null,
        executor);
  }

  @Inject
  public SettingsViewModel(
      SettingsRepository settingsRepository,
      ItemNameCleanerCoordinator cleanerCoordinator,
      DeleteAllDataUseCase deleteAllDataUseCase,
      ForgetSelectedStoreUseCase forgetSelectedStore,
      GetSelectedStoresUseCase getSelectedStores,
      InkRecognitionRepository inkRecognitionRepository,
      StoreRepository storeRepository,
      ExecutorService executor) {
    this.settingsRepository = settingsRepository;
    this.cleanerCoordinator = cleanerCoordinator;
    this.deleteAllDataUseCase = deleteAllDataUseCase;
    this.forgetSelectedStore = forgetSelectedStore;
    this.getSelectedStores = getSelectedStores;
    this.inkRecognitionRepository = inkRecognitionRepository;
    this.storeRepository = storeRepository;
    this.executor = executor;
    this.aiCleanupEnabled = settingsRepository.isAiCleanupEnabled();
    this.signLookupEnabled = settingsRepository.isSignLookupEnabled();
    this.aisleSignAiEnabled = settingsRepository.isAisleSignAiEnabled();
    refreshStoreState();
    state.setValue(currentState());
  }

  /** Kept for callers that do not manage ink models; Hilt uses the six-argument constructor. */
  public SettingsViewModel(
      SettingsRepository settingsRepository,
      ItemNameCleanerCoordinator cleanerCoordinator,
      DeleteAllDataUseCase deleteAllDataUseCase,
      ForgetSelectedStoreUseCase forgetSelectedStore,
      GetSelectedStoresUseCase getSelectedStores,
      ExecutorService executor) {
    this(
        settingsRepository,
        cleanerCoordinator,
        deleteAllDataUseCase,
        forgetSelectedStore,
        getSelectedStores,
        NO_OP_INK_REPOSITORY,
        null,
        executor);
  }

  public SettingsViewModel(
      SettingsRepository settingsRepository,
      ItemNameCleanerCoordinator cleanerCoordinator,
      DeleteAllDataUseCase deleteAllDataUseCase,
      ForgetSelectedStoreUseCase forgetSelectedStore,
      GetSelectedStoresUseCase getSelectedStores,
      StoreRepository storeRepository) {
    this(
        settingsRepository,
        cleanerCoordinator,
        deleteAllDataUseCase,
        forgetSelectedStore,
        getSelectedStores,
        NO_OP_INK_REPOSITORY,
        storeRepository,
        null);
  }

  public LiveData<SettingsUiState> getState() {
    return state;
  }

  public LiveData<SingleEvent<Boolean>> getDeleteEvent() {
    return deleteEvent;
  }

  public LiveData<SingleEvent<StoreMessage>> getStoreMessageEvent() {
    return storeMessageEvent;
  }

  public LiveData<SingleEvent<Boolean>> getInkModelDeleteEvent() {
    return inkModelDeleteEvent;
  }

  /** Deletes the downloaded handwriting model asynchronously; other settings stay usable. */
  public void deleteInkModel() {
    if (inkModelDeleteStatus == InkModelDeleteStatus.DELETING) {
      return;
    }
    inkModelDeleteStatus = InkModelDeleteStatus.DELETING;
    publish();
    try {
      inkRecognitionRepository
          .deleteDownloadedModel()
          .whenComplete((ignored, error) -> handleInkModelDeleteResult(error));
    } catch (RuntimeException error) {
      inkModelDeleteStatus = InkModelDeleteStatus.FAILED;
      publish();
      inkModelDeleteEvent.postValue(new SingleEvent<>(false));
    }
  }

  private void handleInkModelDeleteResult(Throwable error) {
    inkModelDeleteStatus =
        error == null ? InkModelDeleteStatus.DELETED : InkModelDeleteStatus.FAILED;
    publish();
    inkModelDeleteEvent.postValue(new SingleEvent<>(error == null));
  }

  /** Refreshes saved branches after returning from the branch-picker screen. */
  public void refresh() {
    refreshStoreState();
    publish();
  }

  /** Clears local data after the user confirms the destructive action. */
  public void deleteAllData() {
    deleteAllDataUseCase.execute().whenComplete((ignored, error) -> handleDeleteAllResult(error));
  }

  private void handleDeleteAllResult(Throwable error) {
    deleteEvent.postValue(new SingleEvent<>(error == null));
    if (error == null) {
      aiCleanupEnabled = settingsRepository.isAiCleanupEnabled();
      signLookupEnabled = settingsRepository.isSignLookupEnabled();
      aisleSignAiEnabled = settingsRepository.isAisleSignAiEnabled();
      refreshStoreState();
      publish();
    }
  }

  public void load() {
    aiStatus = AiStatus.CHECKING;
    publish();
    final int requestGeneration = ++generation;
    cleanerCoordinator
        .availability()
        .whenComplete(
            (availability, error) ->
                handleAvailabilityResult(requestGeneration, availability, error));
  }

  private void handleAvailabilityResult(
      int requestGeneration, AiAvailability availability, Throwable error) {
    if (requestGeneration != generation) {
      return;
    }
    aiStatus = mapAvailability(availability, error);
    publish();
  }

  public void setAiCleanupEnabled(boolean enabled) {
    aiCleanupEnabled = enabled;
    settingsRepository.setAiCleanupEnabled(enabled);
    publish();
  }

  public void setSignLookupEnabled(boolean enabled) {
    signLookupEnabled = enabled;
    settingsRepository.setSignLookupEnabled(enabled);
    publish();
  }

  public void setAisleSignAiEnabled(boolean enabled) {
    aisleSignAiEnabled = enabled;
    settingsRepository.setAisleSignAiEnabled(enabled);
    publish();
  }

  /** Downloads the model only after a user action and reports progress. */
  public void downloadModel() {
    if (aiStatus != AiStatus.DOWNLOADABLE) {
      return;
    }
    aiStatus = AiStatus.DOWNLOADING;
    downloadedBytes = 0;
    publish();
    final int requestGeneration = ++generation;
    cleanerCoordinator
        .downloadModel(bytes -> handleDownloadProgress(requestGeneration, bytes))
        .whenComplete((ignored, error) -> handleDownloadComplete(requestGeneration, error));
  }

  private void handleDownloadProgress(int requestGeneration, long bytes) {
    if (requestGeneration != generation) {
      return;
    }
    downloadedBytes = bytes;
    publish();
  }

  private void handleDownloadComplete(int requestGeneration, Throwable error) {
    if (requestGeneration != generation) {
      return;
    }
    if (error != null) {
      aiStatus = AiStatus.DOWNLOAD_FAILED;
      publish();
      return;
    }
    load();
  }

  public void forgetStore(StoreBrand brand) {
    forgetSelectedStore
        .execute(brand)
        .whenComplete((ignored, error) -> handleForgetStoreResult(error));
  }

  private void handleForgetStoreResult(Throwable error) {
    if (error != null) {
      storeMessageEvent.postValue(new SingleEvent<>(StoreMessage.STORE_CLEAR_FAILED));
      return;
    }
    refreshStoreState();
    publish();
    storeMessageEvent.postValue(new SingleEvent<>(StoreMessage.STORE_REMOVED));
  }

  /** Soft-deletes a store and its aisle signs. Runs off the main thread. */
  public void softDeleteStore(String storeId) {
    executor.execute(() -> softDeleteStoreInBackground(storeId));
  }

  private void softDeleteStoreInBackground(String storeId) {
    try {
      storeRepository.softDelete(storeId);
      refreshStoreState();
      publish();
      storeMessageEvent.postValue(new SingleEvent<>(StoreMessage.STORE_REMOVED));
    } catch (RuntimeException error) {
      storeMessageEvent.postValue(new SingleEvent<>(StoreMessage.STORE_CLEAR_FAILED));
    }
  }

  /** Restores a soft-deleted store and its aisle signs within the 30-day window. */
  public void restoreDeletedStore(String storeId) {
    executor.execute(() -> restoreDeletedStoreInBackground(storeId));
  }

  private void restoreDeletedStoreInBackground(String storeId) {
    try {
      storeRepository.restoreDeleted(storeId);
      refreshStoreState();
      publish();
      storeMessageEvent.postValue(new SingleEvent<>(StoreMessage.STORE_REMOVED));
    } catch (RuntimeException error) {
      storeMessageEvent.postValue(new SingleEvent<>(StoreMessage.STORE_CLEAR_FAILED));
    }
  }

  private void refreshStoreState() {
    selectedStores = getSelectedStores.execute();
    if (storeRepository != null) {
      if (executor == null) {
        stores = List.copyOf(storeRepository.getActive());
        deletedStores = List.copyOf(storeRepository.getDeletedWithinRestoreWindow());
      } else {
        executor.execute(this::refreshStoreStateInBackground);
      }
    }
  }

  private void refreshStoreStateInBackground() {
    stores = List.copyOf(storeRepository.getActive());
    deletedStores = List.copyOf(storeRepository.getDeletedWithinRestoreWindow());
    publish();
  }

  private AiStatus mapAvailability(AiAvailability availability, Throwable error) {
    if (error != null || availability == null) {
      return AiStatus.UNAVAILABLE;
    }
    if (availability instanceof AiAvailability.Available) {
      return AiStatus.AVAILABLE;
    }
    if (availability instanceof AiAvailability.Downloadable) {
      return AiStatus.DOWNLOADABLE;
    }
    if (availability instanceof AiAvailability.Downloading) {
      return AiStatus.DOWNLOADING;
    }
    if (availability instanceof AiAvailability.QuotaExceeded) {
      return AiStatus.QUOTA_EXCEEDED;
    }
    return AiStatus.UNAVAILABLE;
  }

  private void publish() {
    state.postValue(currentState());
  }

  private SettingsUiState currentState() {
    return new SettingsUiState(
        aiCleanupEnabled,
        signLookupEnabled,
        aisleSignAiEnabled,
        aiStatus,
        downloadedBytes,
        selectedStores,
        stores,
        deletedStores,
        inkModelDeleteStatus);
  }

  @Override
  protected void onCleared() {
    generation++;
  }
}
