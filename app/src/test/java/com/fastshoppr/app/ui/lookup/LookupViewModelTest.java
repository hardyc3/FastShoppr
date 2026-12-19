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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;
import com.fastshoppr.app.domain.model.ItemSource;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.model.NearbyStore;
import com.fastshoppr.app.domain.model.NearbyStoreSource;
import com.fastshoppr.app.domain.model.OrganizingProgress;
import com.fastshoppr.app.domain.model.PermissionAction;
import com.fastshoppr.app.domain.model.PlatformPermission;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.notification.NotificationPermissionStatus;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.SettingsRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.usecase.GetSelectedStoresUseCase;
import com.fastshoppr.app.domain.usecase.RequestPermissionUseCase;
import com.fastshoppr.app.testing.FakePermissionPorts;
import com.fastshoppr.app.testing.FixedClock;
import com.fastshoppr.app.ui.common.SingleEvent;
import com.fastshoppr.app.ui.navigation.NavArguments;
import com.fastshoppr.app.work.OrganizingProgressStore;
import com.fastshoppr.app.work.OrganizingScheduler;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public final class LookupViewModelTest {

  @Rule
  public final InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

  private final ListItemRepository itemRepository = mock(ListItemRepository.class);
  private final StoreRepository storeRepository = mock(StoreRepository.class);
  private final SettingsRepository settingsRepository = mock(SettingsRepository.class);
  private final GetSelectedStoresUseCase getSelectedStores = mock(GetSelectedStoresUseCase.class);
  private final OrganizingScheduler scheduler = mock(OrganizingScheduler.class);
  private final OrganizingProgressStore progressStore = new OrganizingProgressStore();
  private final NotificationPermissionStatus notificationPermissionStatus =
      mock(NotificationPermissionStatus.class);
  private final StoreContextFormatter formatter =
      new StoreContextFormatter() {
        @Override
        public String savedBranchesHeader() {
          return "Saved branches:";
        }

        @Override
        public String savedBranchLine(StoreBrand brand, String storeLabel) {
          return brand.getDisplayName() + ": " + storeLabel;
        }
      };

  private LookupViewModel viewModel;
  private final FakePermissionPorts.Status permissionStatus =
      new FakePermissionPorts.Status(false, false);
  private final FakePermissionPorts.Requester permissionRequester =
      new FakePermissionPorts.Requester();

  @Before
  public void setUp() {
    when(itemRepository.getByList("list-1"))
        .thenReturn(List.of(item("item-1", "store-1"), item("item-2", "store-2")));
    when(storeRepository.getById("store-1")).thenReturn(store());
    when(storeRepository.getById("store-2")).thenReturn(smithsStore());
    when(getSelectedStores.execute()).thenReturn(Map.of());
    when(notificationPermissionStatus.isRuntimePermissionRequired()).thenReturn(true);
    viewModel =
        new LookupViewModel(
            itemRepository,
            storeRepository,
            settingsRepository,
            getSelectedStores,
            formatter,
            scheduler,
            progressStore,
            DIRECT_EXECUTOR,
            notificationPermissionStatus,
            permissionStatus,
            permissionRequester,
            new RequestPermissionUseCase(),
            new FixedClock(0L),
            new SavedStateHandle(Map.of(NavArguments.LIST_ID, "list-1")));
  }

  @Test
  public void progressFromBackgroundThreadIsPostedToLiveData() throws InterruptedException {
    OrganizingProgress expected = new OrganizingProgress("list-1", 1, 2, "Blocked", false, false);
    AtomicReference<Throwable> failure = new AtomicReference<>();
    AtomicReference<String> observedStatus = new AtomicReference<>();
    CountDownLatch observed = new CountDownLatch(1);
    viewModel
        .getProgress()
        .observeForever(value -> recordProgress(value, observedStatus, observed));

    Thread thread = new Thread(() -> updateProgress(expected, failure));
    thread.start();
    thread.join();

    assertNull(failure.get());
    assertTrue(observed.await(1, TimeUnit.SECONDS));
    assertEquals(expected.status, observedStatus.get());
  }

  @Test
  public void permissionCheckShowsRationaleThenRequestsAndRoutesPermanentDenialToSettings() {
    List<PermissionAction> actions = new ArrayList<>();
    viewModel
        .getPermissionActions()
        .observeForever(event -> recordPermissionAction(event, actions));

    permissionStatus.set(false, false);
    viewModel.checkNotificationPermission();
    assertEquals(List.of(PermissionAction.RATIONALE), actions);

    viewModel.rationaleAccepted();
    assertEquals(List.of(PlatformPermission.POST_NOTIFICATIONS), permissionRequester.requests);

    permissionRequester.result(false);
    assertEquals(List.of(PermissionAction.RATIONALE, PermissionAction.SETTINGS), actions);
    verify(scheduler).organizeNow("list-1");
  }

  @Test
  public void rationaleAcceptedRequestsPermissionEvenWhenRationaleFlagRemainsTrue() {
    List<PermissionAction> actions = new ArrayList<>();
    viewModel
        .getPermissionActions()
        .observeForever(event -> recordPermissionAction(event, actions));

    permissionStatus.set(false, true);
    viewModel.checkNotificationPermission();
    viewModel.rationaleAccepted();

    assertEquals(List.of(PermissionAction.RATIONALE), actions);
    assertEquals(List.of(PlatformPermission.POST_NOTIFICATIONS), permissionRequester.requests);
  }

  @Test
  public void notificationPermissionCheckUsesDomainPortAndSkipsRequestOnOlderDevices() {
    when(notificationPermissionStatus.isRuntimePermissionRequired()).thenReturn(false);
    viewModel.checkNotificationPermission();

    verify(scheduler).organizeNow("list-1");
  }

  @Test
  public void loadContextAppendsSavedStoresForBrandsOnTheList() {
    NearbyStore walmart =
        new NearbyStore(
            "123",
            StoreBrand.WALMART,
            "Walmart Supercenter",
            "1 Main St",
            null,
            null,
            null,
            null,
            null,
            NearbyStoreSource.LOCATOR);
    NearbyStore smiths =
        new NearbyStore(
            "456",
            StoreBrand.SMITHS,
            "Smiths #456",
            null,
            null,
            null,
            null,
            null,
            null,
            NearbyStoreSource.LOCATOR);
    NearbyStore custom =
        new NearbyStore(
            "789",
            StoreBrand.CUSTOM,
            "Corner Market #789",
            null,
            null,
            null,
            null,
            null,
            null,
            NearbyStoreSource.LOCATOR);
    when(getSelectedStores.execute())
        .thenReturn(
            Map.of(
                StoreBrand.WALMART, walmart,
                StoreBrand.SMITHS, smiths,
                StoreBrand.CUSTOM, custom));

    viewModel.loadContext();

    String context = viewModel.getStoreContext().getValue();
    assertTrue(context.contains("Walmart: Walmart Supercenter — 1 Main St"));
    assertFalse(context.contains("Walmart — 1 Main St\n"));
    assertTrue(context.contains("Smiths: Smiths #456"));
    assertFalse(context.contains("Corner Market #789"));
  }

  @Test
  public void loadContextKeepsBaseStoreWhenNoBranchIsSaved() {
    viewModel.loadContext();

    assertEquals("Walmart — 1 Main St", viewModel.getStoreContext().getValue());
  }

  @Test
  public void presentBrandWithoutSavedBranchBlocksFirstUse() {
    viewModel.loadContext();

    assertEquals(StoreBrand.WALMART, viewModel.getMissingBranch().getValue());
    assertEquals(Boolean.FALSE, viewModel.getBranchesReady().getValue());
    assertEquals(Boolean.FALSE, viewModel.getBranchCheckDone().getValue());
  }

  @Test
  public void savedBranchesForPresentBrandsAllowFirstUse() {
    when(getSelectedStores.execute())
        .thenReturn(
            Map.of(
                StoreBrand.WALMART,
                branch(StoreBrand.WALMART),
                StoreBrand.SMITHS,
                branch(StoreBrand.SMITHS)));

    viewModel.loadContext();

    assertNull(viewModel.getMissingBranch().getValue());
    assertEquals(Boolean.TRUE, viewModel.getBranchesReady().getValue());
    assertEquals(Boolean.TRUE, viewModel.getBranchCheckDone().getValue());
  }

  @Test
  public void missingBranchFollowsLocatorBrandOrder() {
    when(getSelectedStores.execute())
        .thenReturn(Map.of(StoreBrand.WALMART, branch(StoreBrand.WALMART)));

    viewModel.loadContext();

    assertEquals(StoreBrand.SMITHS, viewModel.getMissingBranch().getValue());
    assertEquals(Boolean.FALSE, viewModel.getBranchesReady().getValue());
  }

  @Test
  public void customStoreDoesNotRequireLocatorBranch() {
    when(itemRepository.getByList("list-1")).thenReturn(List.of(item("item-1", "store-custom")));
    when(storeRepository.getById("store-custom")).thenReturn(customStore());

    viewModel.loadContext();

    assertNull(viewModel.getMissingBranch().getValue());
    assertEquals(Boolean.TRUE, viewModel.getBranchesReady().getValue());
    assertEquals(Boolean.TRUE, viewModel.getBranchCheckDone().getValue());
  }

  private static void recordProgress(
      OrganizingProgress value,
      AtomicReference<String> observedStatus,
      CountDownLatch observed) {
    if (value != null) {
      observedStatus.set(value.status);
      observed.countDown();
    }
  }

  private void updateProgress(OrganizingProgress expected, AtomicReference<Throwable> failure) {
    try {
      progressStore.update(expected);
    } catch (Throwable error) {
      failure.set(error);
    }
  }

  private static void recordPermissionAction(
      SingleEvent<PermissionAction> event, List<PermissionAction> actions) {
    PermissionAction action = event == null ? null : event.getContentIfNotHandled();
    if (action != null) {
      actions.add(action);
    }
  }

  private static NearbyStore branch(StoreBrand brand) {
    return new NearbyStore(
        brand.name(),
        brand,
        brand.getDisplayName() + " #123",
        "1 Main St",
        null,
        null,
        null,
        null,
        null,
        NearbyStoreSource.LOCATOR);
  }

  private static Store customStore() {
    return new Store(
        "store-custom",
        StoreBrand.CUSTOM,
        "My shop",
        null,
        null,
        null,
        null,
        null,
        null,
        false,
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
        .normalizedText("milk")
        .targetDate(LocalDate.of(2026, 11, 20))
        .lookupStatus(LookupStatus.PENDING)
        .source(ItemSource.TYPED)
        .sortPosition(0)
        .createdAt(1L)
        .updatedAt(1L)
        .build();
  }

  private static Store store() {
    return new Store(
        "store-1",
        StoreBrand.WALMART,
        "Walmart",
        "1 Main St",
        null,
        null,
        null,
        null,
        null,
        false,
        false,
        false,
        1L,
        1L);
  }

  private static Store smithsStore() {
    return new Store(
        "store-2",
        StoreBrand.SMITHS,
        "Smiths",
        "2 Market St",
        null,
        null,
        null,
        null,
        null,
        false,
        false,
        false,
        1L,
        1L);
  }

  private static final AbstractExecutorService DIRECT_EXECUTOR =
      new AbstractExecutorService() {
        @Override
        public void shutdown() {}

        @Override
        public List<Runnable> shutdownNow() {
          return List.of();
        }

        @Override
        public boolean isShutdown() {
          return false;
        }

        @Override
        public boolean isTerminated() {
          return false;
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) {
          return true;
        }

        @Override
        public void execute(Runnable command) {
          command.run();
        }
      };
}
