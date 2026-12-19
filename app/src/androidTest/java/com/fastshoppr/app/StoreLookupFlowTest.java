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
package com.fastshoppr.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.fragment.app.Fragment;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.remote.lookup.RateLimiter;
import com.fastshoppr.app.data.remote.lookup.StoreLookupSupport;
import com.fastshoppr.app.data.repository.AisleLookupRepositoryImpl;
import com.fastshoppr.app.di.PermissionModule;
import com.fastshoppr.app.domain.id.IdGenerator;
import com.fastshoppr.app.domain.lookup.StoreLookupResult;
import com.fastshoppr.app.domain.lookup.StoreLookupService;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.model.NearbyStore;
import com.fastshoppr.app.domain.model.NearbyStoreSource;
import com.fastshoppr.app.domain.model.PlatformPermission;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.port.PermissionRequester;
import com.fastshoppr.app.domain.port.PermissionStatus;
import com.fastshoppr.app.domain.repository.AisleCacheRepository;
import com.fastshoppr.app.domain.repository.AisleLookupRepository;
import com.fastshoppr.app.domain.repository.AisleLookupRepository.LookupOutcome;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.SelectedStoreRepository;
import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.testing.FakeClock;
import com.fastshoppr.app.testing.FakeStoreLookupService;
import com.fastshoppr.app.testing.StoreLabelMatchers;
import com.fastshoppr.app.ui.common.PermissionLauncherBinder;
import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import dagger.hilt.android.testing.UninstallModules;
import dagger.hilt.components.SingletonComponent;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.inject.Singleton;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@HiltAndroidTest
@RunWith(AndroidJUnit4.class)
@UninstallModules(PermissionModule.class)
public final class StoreLookupFlowTest {

  @Rule public final HiltAndroidRule hiltRule = new HiltAndroidRule(this);

  @Inject FastShopprDatabase database;
  @Inject ShoppingListRepository listRepository;
  @Inject ListItemRepository itemRepository;
  @Inject StoreRepository storeRepository;
  @Inject SelectedStoreRepository selectedStoreRepository;
  @Inject AisleCacheRepository cacheRepository;
  @Inject IdGenerator idGenerator;
  @Inject RateLimiter rateLimiter;
  @Inject StoreLookupSupport lookupSupport;
  @Inject FakeNotificationPermissionState permissionState;

  private AisleLookupRepository lookupRepository;

  @Before
  public void setUp() {
    hiltRule.inject();
    clearData();
    permissionState.setNotificationGranted(true);
    selectedStoreRepository.select(branch(StoreBrand.WALMART));
    selectedStoreRepository.select(branch(StoreBrand.SMITHS));

    Set<StoreLookupService> services = new HashSet<>();
    FakeStoreLookupService walmart = new FakeStoreLookupService(StoreBrand.WALMART);
    walmart.setAisle("milk", "A40");
    walmart.setAisle("eggs", "A28");
    services.add(walmart);
    FakeStoreLookupService smiths = new FakeStoreLookupService(StoreBrand.SMITHS);
    smiths.setAisle("milk", "B23");
    smiths.setAisle("eggs", "B17");
    services.add(smiths);

    lookupRepository =
        new AisleLookupRepositoryImpl(
            itemRepository,
            cacheRepository,
            storeRepository,
            new FakeClock(),
            idGenerator,
            rateLimiter,
            lookupSupport,
            services);
  }

  @After
  public void tearDown() {
    clearData();
  }

  @Test
  public void walmartLookupAssignsAisleFromFakeService() {
    LocalDate date = LocalDate.of(2026, 1, 15);
    ShoppingList list = listRepository.getOrCreate(date, "Walmart list", null, false);
    String listId = list.getId();

    Store store = storeRepository.findByBrand(StoreBrand.WALMART);
    ListItem item =
        ListItem.builder()
            .id("item-wm-milk")
            .listId(listId)
            .storeId(store.getId())
            .rawText("milk")
            .displayName("milk")
            .normalizedText("milk")
            .targetDate(date)
            .sortPosition(0)
            .createdAt(FakeClock.NOW)
            .updatedAt(FakeClock.NOW)
            .build();
    itemRepository.insert(item);

    ListItem before = itemRepository.getById("item-wm-milk");
    assertNull(before.getAisle());

    LookupOutcome outcome = lookupRepository.lookupItem("item-wm-milk", true);

    assertFalse(outcome.fromCache);
    assertNotNull(outcome.result);
    assertTrue(outcome.result instanceof StoreLookupResult.Found);

    ListItem after = itemRepository.getById("item-wm-milk");
    assertEquals("A40", after.getAisle());
    assertEquals(LookupStatus.FOUND, after.getLookupStatus());
    assertEquals(LookupSource.WALMART_WEBVIEW, after.getLookupSource());
    assertEquals("Fake product", after.getMatchedProductName());
  }

  @Test
  public void smithsLookupAssignsAisleFromFakeService() {
    LocalDate date = LocalDate.of(2026, 1, 15);
    ShoppingList list = listRepository.getOrCreate(date, "Smiths list", null, false);
    String listId = list.getId();

    Store store = storeRepository.findByBrand(StoreBrand.SMITHS);
    ListItem item =
        ListItem.builder()
            .id("item-sm-eggs")
            .listId(listId)
            .storeId(store.getId())
            .rawText("eggs")
            .displayName("eggs")
            .normalizedText("eggs")
            .targetDate(date)
            .sortPosition(0)
            .createdAt(FakeClock.NOW)
            .updatedAt(FakeClock.NOW)
            .build();
    itemRepository.insert(item);

    LookupOutcome outcome = lookupRepository.lookupItem("item-sm-eggs", true);

    assertFalse(outcome.fromCache);
    assertTrue(outcome.result instanceof StoreLookupResult.Found);

    ListItem after = itemRepository.getById("item-sm-eggs");
    assertEquals("B17", after.getAisle());
    assertEquals(LookupStatus.FOUND, after.getLookupStatus());
    assertEquals(LookupSource.SMITHS_HTTP, after.getLookupSource());
  }

  @Test
  public void manualItemIsNotOverwrittenByLookup() {
    LocalDate date = LocalDate.of(2026, 1, 15);
    ShoppingList list = listRepository.getOrCreate(date, "Manual list", null, false);
    String listId = list.getId();

    Store store = storeRepository.findByBrand(StoreBrand.WALMART);
    ListItem item =
        ListItem.builder()
            .id("item-manual")
            .listId(listId)
            .storeId(store.getId())
            .rawText("manual aisle item")
            .displayName("manual aisle item")
            .normalizedText("manual aisle item")
            .targetDate(date)
            .sortPosition(0)
            .aisle("M99")
            .bay("5")
            .lookupSource(LookupSource.MANUAL)
            .lookupStatus(LookupStatus.FOUND)
            .createdAt(FakeClock.NOW)
            .updatedAt(FakeClock.NOW)
            .build();
    itemRepository.insert(item);

    LookupOutcome outcome = lookupRepository.lookupItem("item-manual", true);

    ListItem after = itemRepository.getById("item-manual");
    assertEquals("M99", after.getAisle());
    assertEquals("5", after.getBay());
    assertEquals(LookupSource.MANUAL, after.getLookupSource());
    assertEquals(LookupStatus.FOUND, after.getLookupStatus());
  }

  @Test
  public void notFoundItemGetsNotFoundStatus() {
    LocalDate date = LocalDate.of(2026, 1, 15);
    ShoppingList list = listRepository.getOrCreate(date, "Not found list", null, false);
    String listId = list.getId();

    Store store = storeRepository.findByBrand(StoreBrand.WALMART);
    ListItem item =
        ListItem.builder()
            .id("item-unknown")
            .listId(listId)
            .storeId(store.getId())
            .rawText("nonexistent item xyz")
            .displayName("nonexistent item xyz")
            .normalizedText("nonexistent item xyz")
            .targetDate(date)
            .sortPosition(0)
            .createdAt(FakeClock.NOW)
            .updatedAt(FakeClock.NOW)
            .build();
    itemRepository.insert(item);

    LookupOutcome outcome = lookupRepository.lookupItem("item-unknown", true);

    assertFalse(outcome.fromCache);
    assertTrue(outcome.result instanceof StoreLookupResult.NotFound);

    ListItem after = itemRepository.getById("item-unknown");
    assertEquals(LookupStatus.NOT_FOUND, after.getLookupStatus());
    assertNull(after.getAisle());
  }

  @Test
  public void cachedResultIsReusedOnSecondLookup() {
    LocalDate date = LocalDate.of(2026, 1, 15);
    ShoppingList list = listRepository.getOrCreate(date, "Cache list", null, false);
    String listId = list.getId();

    Store store = storeRepository.findByBrand(StoreBrand.WALMART);
    ListItem item =
        ListItem.builder()
            .id("item-cache")
            .listId(listId)
            .storeId(store.getId())
            .rawText("milk")
            .displayName("milk")
            .normalizedText("milk")
            .targetDate(date)
            .sortPosition(0)
            .createdAt(FakeClock.NOW)
            .updatedAt(FakeClock.NOW)
            .build();
    itemRepository.insert(item);

    // First lookup hits the fake service (network)
    LookupOutcome first = lookupRepository.lookupItem("item-cache", true);
    assertFalse(first.fromCache);

    ListItem afterFirst = itemRepository.getById("item-cache");
    assertEquals("A40", afterFirst.getAisle());
    assertEquals(LookupStatus.FOUND, afterFirst.getLookupStatus());

    // Second lookup without forceRefresh should hit the cache
    LookupOutcome second = lookupRepository.lookupItem("item-cache", false);
    assertTrue(second.fromCache);

    ListItem afterSecond = itemRepository.getById("item-cache");
    assertEquals("A40", afterSecond.getAisle());
    assertEquals(LookupStatus.FOUND, afterSecond.getLookupStatus());
    assertEquals(LookupSource.CACHE, afterSecond.getLookupSource());
  }

  private void clearData() {
    database.runInTransaction(this::deleteAllRows);
    database.getOpenHelper().getWritableDatabase().execSQL("DELETE FROM stores WHERE isCustom = 1");
  }

  private void deleteAllRows() {
    database.userDataDao().deleteListItems();
    database.userDataDao().deleteCaptureSessions();
    database.userDataDao().deleteShoppingLists();
    database.userDataDao().deleteSchedules();
    database.userDataDao().deleteAisleCache();
  }

  private static NearbyStore branch(StoreBrand brand) {
    return new NearbyStore(
        "branch-" + brand.name(),
        brand,
        StoreLabelMatchers.label(brand) + " #123",
        "1 Main St",
        "Denver",
        "CO",
        null,
        null,
        null,
        NearbyStoreSource.LOCATOR);
  }

  /**
   * Fake permission state: notification permission is granted by default so {@code
   * LookupViewModel.checkNotificationPermission()} proceeds straight to {@code organizeNow()}
   * without showing a rationale dialog.
   */
  @Singleton
  public static final class FakeNotificationPermissionState implements PermissionStatus {

    private volatile boolean notificationGranted = false;

    @Inject
    FakeNotificationPermissionState() {}

    void setNotificationGranted(boolean granted) {
      notificationGranted = granted;
    }

    @Override
    public boolean isGranted(PlatformPermission permission) {
      return permission == PlatformPermission.POST_NOTIFICATIONS ? notificationGranted : true;
    }

    @Override
    public boolean shouldShowRationale(PlatformPermission permission) {
      return false;
    }
  }

  @Singleton
  public static final class FakeNotificationPermissionRequester
      implements PermissionRequester, PermissionLauncherBinder {

    private final FakeNotificationPermissionState state;

    @Inject
    FakeNotificationPermissionRequester(FakeNotificationPermissionState state) {
      this.state = state;
    }

    @Override
    public void request(PlatformPermission permission, Consumer<Boolean> result) {
      result.accept(state.isGranted(permission));
    }

    @Override
    public void bind(PlatformPermission permission, Fragment fragment) {}

    @Override
    public void unbind(PlatformPermission permission, Fragment fragment) {}
  }

  @Module
  @InstallIn(SingletonComponent.class)
  abstract static class FakePermissionModule {

    @Binds
    @Singleton
    abstract PermissionStatus bindPermissionStatus(FakeNotificationPermissionState implementation);

    @Binds
    @Singleton
    abstract PermissionRequester bindPermissionRequester(
        FakeNotificationPermissionRequester implementation);

    @Binds
    @Singleton
    abstract PermissionLauncherBinder bindPermissionLauncherBinder(
        FakeNotificationPermissionRequester implementation);
  }
}
