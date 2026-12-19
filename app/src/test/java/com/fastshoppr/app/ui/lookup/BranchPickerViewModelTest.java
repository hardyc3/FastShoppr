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
package com.fastshoppr.app.ui.lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;
import androidx.lifecycle.SavedStateHandle;
import com.fastshoppr.app.data.remote.storelocator.BranchPageExtractor;
import com.fastshoppr.app.domain.id.IdGenerator;
import com.fastshoppr.app.domain.model.BranchPage;
import com.fastshoppr.app.domain.model.NearbyStore;
import com.fastshoppr.app.domain.model.NearbyStoreSource;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.model.StoreLocatorPages;
import com.fastshoppr.app.domain.usecase.ForgetSelectedStoreUseCase;
import com.fastshoppr.app.domain.usecase.GetSelectedStoresUseCase;
import com.fastshoppr.app.domain.usecase.ParseBranchPageUseCase;
import com.fastshoppr.app.domain.usecase.SaveSelectedStoreUseCase;
import com.fastshoppr.app.testing.DirectExecutorService;
import com.fastshoppr.app.ui.common.SingleEvent;
import com.fastshoppr.app.ui.navigation.NavArguments;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

/** Tests the WebView branch-picker state machine without a real WebView or network. */
public final class BranchPickerViewModelTest {

  @Rule
  public final InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

  private SaveSelectedStoreUseCase saveSelectedStore;
  private ForgetSelectedStoreUseCase forgetSelectedStore;
  private GetSelectedStoresUseCase getSelectedStores;
  private BranchPageExtractor extractor;
  private BranchPickerViewModel viewModel;
  private RecordingEvents events;

  @Before
  public void setUp() {
    saveSelectedStore = mock(SaveSelectedStoreUseCase.class);
    forgetSelectedStore = mock(ForgetSelectedStoreUseCase.class);
    getSelectedStores = mock(GetSelectedStoresUseCase.class);
    extractor = new BranchPageExtractor();
    when(getSelectedStores.execute(any(StoreBrand.class))).thenReturn(null);
    when(forgetSelectedStore.execute(any(StoreBrand.class)))
        .thenReturn(CompletableFuture.completedFuture(null));
    events = new RecordingEvents();

    SavedStateHandle savedState = new SavedStateHandle();
    savedState.set(NavArguments.BRAND, StoreBrand.WALMART.name());
    viewModel =
        new BranchPickerViewModel(
            new ParseBranchPageUseCase(extractor),
            saveSelectedStore,
            forgetSelectedStore,
            getSelectedStores,
            mock(IdGenerator.class),
            Runnable::run,
            new DirectExecutorService(),
            savedState);
    viewModel.getEvents().observeForever(events);
  }

  @Test
  public void initialStateUsesRequestedBrandAndItsLocatorUrl() {
    BranchPickerViewModel.PickerState state = viewModel.getState().getValue();

    assertEquals(StoreBrand.WALMART, state.getBrand());
    assertEquals(StoreLocatorPages.locatorUrl(StoreBrand.WALMART), state.getLocatorUrl());
    assertNull(state.getSelected());
  }

  @Test
  public void selectBrandIgnoresUnsupportedOrCurrentBrand() {
    viewModel.selectBrand(StoreBrand.CUSTOM);
    assertEquals(StoreBrand.WALMART, viewModel.getState().getValue().getBrand());

    viewModel.selectBrand(StoreBrand.WALMART);
    assertEquals(StoreBrand.WALMART, viewModel.getState().getValue().getBrand());
    assertTrue(events.messages.isEmpty());
  }

  @Test
  public void selectBrandSwitchesLocatorPageAndClearsPendingBranch() {
    viewModel.previewCurrentPage(branchPageJson("Store One", "1 Main St", "Denver", "CO", "80202"));
    events.previews.clear();

    viewModel.selectBrand(StoreBrand.SMITHS);
    assertTrue(events.previews.isEmpty());
    assertEquals(StoreBrand.SMITHS, viewModel.getState().getValue().getBrand());
    assertEquals(
        StoreLocatorPages.locatorUrl(StoreBrand.SMITHS),
        viewModel.getState().getValue().getLocatorUrl());

    viewModel.savePendingBranch();
    verify(saveSelectedStore, never()).execute(any(NearbyStore.class));
  }

  @Test
  public void previewCurrentPageOffersExtractedBranchForConfirmation() {
    viewModel.previewCurrentPage(branchPageJson("Store One", "1 Main St", "Denver", "CO", "80202"));

    assertEquals(1, events.previews.size());
    BranchPage page = events.previews.get(0);
    assertEquals("Store One", page.name());
    assertEquals("1 Main St", page.addressLine());
    assertEquals("80202", page.postalCode());
    assertEquals("Store One\n1 Main St\nDenver CO", BranchPickerViewModel.describe(page));
  }

  @Test
  public void previewCurrentPageRejectsChallengeAndEmptyPages() {
    viewModel.previewCurrentPage(
        pageJson(
            "Access Denied",
            "",
            "",
            "",
            "",
            "Access Denied",
            "Robot or human verification required"));
    assertEquals(BranchPickerViewModel.PickerMessage.CHALLENGE_PAGE, events.messages.get(0));

    viewModel.previewCurrentPage(pageJson("", "", "", "", "", "", ""));
    assertEquals(BranchPickerViewModel.PickerMessage.EXTRACTION_FAILED, events.messages.get(1));
    assertTrue(events.previews.isEmpty());
  }

  @Test
  public void savePendingBranchPersistsConfirmedBranchAndPublishesEvent() {
    NearbyStore saved = branch("Saved Branch", "42 Federal Blvd", "Denver", "CO");
    when(getSelectedStores.execute(StoreBrand.WALMART)).thenReturn(saved);

    viewModel.previewCurrentPage(
        branchPageJson("Saved Branch", "42 Federal Blvd", "Denver", "CO", "80211"));
    viewModel.savePendingBranch();

    ArgumentCaptor<NearbyStore> captor = ArgumentCaptor.forClass(NearbyStore.class);
    verify(saveSelectedStore).execute(captor.capture());
    NearbyStore captured = captor.getValue();
    assertEquals(StoreBrand.WALMART, captured.getBrand());
    assertEquals("Saved Branch", captured.getName());
    assertEquals("42 Federal Blvd", captured.getAddressLine());
    assertEquals("Denver", captured.getCity());
    assertEquals("CO", captured.getState());
    assertNull(captured.getPostalCode());
    assertNull(captured.getLatitude());
    assertNull(captured.getLongitude());
    assertEquals(NearbyStoreSource.LOCATOR, captured.getSource());
    assertEquals(StoreBrand.WALMART, events.saveCompleted.get(0));
    assertEquals(saved, viewModel.getState().getValue().getSelected());
  }

  @Test
  public void saveWithoutPreviewShowsError() {
    viewModel.savePendingBranch();

    verify(saveSelectedStore, never()).execute(any(NearbyStore.class));
    assertEquals(BranchPickerViewModel.PickerMessage.EXTRACTION_FAILED, events.messages.get(0));
  }

  @Test
  public void forgetSelectedBranchClearsStateAndPublishesEvent() {
    when(getSelectedStores.execute(StoreBrand.WALMART)).thenReturn(null);

    viewModel.forgetSelectedBranch();

    verify(forgetSelectedStore).execute(StoreBrand.WALMART);
    assertNull(viewModel.getState().getValue().getSelected());
    assertEquals(StoreBrand.WALMART, events.branchRemoved.get(0));
  }

  @Test
  public void forgetWaitsForWebViewClearBeforePublishingRemoval() {
    CompletableFuture<Void> clear = new CompletableFuture<>();
    when(forgetSelectedStore.execute(StoreBrand.WALMART)).thenReturn(clear);

    viewModel.forgetSelectedBranch();

    assertTrue(events.branchRemoved.isEmpty());
    clear.complete(null);
    assertEquals(List.of(StoreBrand.WALMART), events.branchRemoved);
  }

  private static String branchPageJson(
      String name, String address, String city, String state, String postalCode) {
    return pageJson(name, address, city, state, postalCode, "Store details", "Open until 10pm");
  }

  private static String pageJson(
      String name,
      String address,
      String city,
      String state,
      String postalCode,
      String title,
      String bodyText) {
    String json =
        "{\"name\":\""
            + name
            + "\",\"addressLine\":\""
            + address
            + "\",\"city\":\""
            + city
            + "\",\"state\":\""
            + state
            + "\",\"postalCode\":\""
            + postalCode
            + "\",\"title\":\""
            + title
            + "\",\"bodyText\":\""
            + bodyText
            + "\"}";
    return new Gson().toJson(json);
  }

  private static NearbyStore branch(String name, String address, String city, String state) {
    return new NearbyStore(
        "walmart-1",
        StoreBrand.WALMART,
        name,
        address,
        city,
        state,
        null,
        null,
        null,
        NearbyStoreSource.LOCATOR);
  }

  private static final class RecordingEvents
      implements Observer<SingleEvent<BranchPickerViewModel.PickerEvent>> {

    private final List<BranchPage> previews = new ArrayList<>();
    private final List<BranchPickerViewModel.PickerMessage> messages = new ArrayList<>();
    private final List<StoreBrand> saveCompleted = new ArrayList<>();
    private final List<StoreBrand> branchRemoved = new ArrayList<>();

    @Override
    public void onChanged(SingleEvent<BranchPickerViewModel.PickerEvent> wrapper) {
      BranchPickerViewModel.PickerEvent event = wrapper.getContentIfNotHandled();
      if (event instanceof BranchPickerViewModel.PickerEvent.BranchPreview preview) {
        previews.add(preview.page());
      } else if (event instanceof BranchPickerViewModel.PickerEvent.SaveCompleted completed) {
        saveCompleted.add(completed.brand());
      } else if (event instanceof BranchPickerViewModel.PickerEvent.BranchRemoved removed) {
        branchRemoved.add(removed.brand());
      } else if (event instanceof BranchPickerViewModel.PickerEvent.ShowMessage message) {
        messages.add(message.message());
      }
    }
  }
}
