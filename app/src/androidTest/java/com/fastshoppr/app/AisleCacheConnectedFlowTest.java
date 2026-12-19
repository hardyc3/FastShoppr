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

import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.remote.lookup.RateLimiter;
import com.fastshoppr.app.data.remote.lookup.StoreLookupSupport;
import com.fastshoppr.app.data.repository.AisleLookupRepositoryImpl;
import com.fastshoppr.app.domain.id.IdGenerator;
import com.fastshoppr.app.domain.model.AisleCache;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.model.RejectedAisleResult;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.AisleCacheRepository;
import com.fastshoppr.app.domain.repository.AisleLookupRepository;
import com.fastshoppr.app.domain.repository.AisleLookupRepository.LookupOutcome;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.RejectedAisleResultRepository;
import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.time.Clock;
import com.fastshoppr.app.domain.usecase.ApplyManualAisleUseCase;
import com.fastshoppr.app.domain.usecase.MarkAisleIncorrectUseCase;
import com.fastshoppr.app.testing.FakeClock;
import com.fastshoppr.app.testing.FakeStoreLookupService;
import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import javax.inject.Inject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@HiltAndroidTest
@RunWith(AndroidJUnit4.class)
public final class AisleCacheConnectedFlowTest {

  @Rule public final HiltAndroidRule hiltRule = new HiltAndroidRule(this);

  @Inject FastShopprDatabase database;
  @Inject ShoppingListRepository listRepository;
  @Inject ListItemRepository itemRepository;
  @Inject StoreRepository storeRepository;
  @Inject AisleCacheRepository cacheRepository;
  @Inject RejectedAisleResultRepository rejectionRepository;
  @Inject IdGenerator idGenerator;
  @Inject RateLimiter rateLimiter;
  @Inject StoreLookupSupport lookupSupport;

  private MutableClock clock;
  private FakeStoreLookupService walmartService;
  private AisleLookupRepository lookupRepository;
  private MarkAisleIncorrectUseCase markIncorrect;
  private ExecutorService executor;

  @Before
  public void setUp() {
    hiltRule.inject();
    clearData();
    clock = new MutableClock(FakeClock.NOW);
    walmartService = new FakeStoreLookupService(StoreBrand.WALMART);
    walmartService.setAisle("eggs", "A40");
    lookupRepository =
        new AisleLookupRepositoryImpl(
            itemRepository,
            cacheRepository,
            storeRepository,
            clock,
            idGenerator,
            rateLimiter,
            lookupSupport,
            Set.of(walmartService),
            null,
            null,
            null,
            rejectionRepository);
    ApplyManualAisleUseCase applyManual =
        new ApplyManualAisleUseCase(itemRepository, cacheRepository, clock, idGenerator);
    executor = Executors.newSingleThreadExecutor();
    markIncorrect =
        new MarkAisleIncorrectUseCase(
            itemRepository,
            cacheRepository,
            rejectionRepository,
            applyManual,
            idGenerator,
            clock,
            executor);
  }

  @After
  public void tearDown() {
    clearData();
    executor.shutdownNow();
  }

  @Test
  public void cacheHitCorrectionAndRefreshEnforceRejectionWithoutExtraNetwork() throws Exception {
    Store walmart = storeRepository.findByBrand(StoreBrand.WALMART);
    LocalDate date = LocalDate.of(2026, 1, 15);
    ShoppingList list = listRepository.getOrCreate(date, "Cache flow", null, false);
    itemRepository.insert(item("item-first", list.getId(), walmart.getId(), "eggs", date, 0));
    itemRepository.insert(item("item-second", list.getId(), walmart.getId(), "eggs", date, 1));

    LookupOutcome first = lookupRepository.lookupItem("item-first", false);
    assertFalse(first.fromCache);
    assertEquals(1, walmartService.getLookupCount());
    ListItem firstAfterLookup = itemRepository.getById("item-first");
    assertEquals("A40", firstAfterLookup.getAisle());
    assertEquals(LookupStatus.FOUND, firstAfterLookup.getLookupStatus());
    assertEquals(LookupSource.WALMART_WEBVIEW, firstAfterLookup.getLookupSource());
    assertEquals("eggs", firstAfterLookup.getRawText());
    AisleCache cached = cacheRepository.find(walmart.getId(), "eggs");
    assertNotNull(cached);
    assertEquals(clock.nowMillis(), cached.getFetchedAt());
    assertEquals(clock.nowMillis() + AisleCache.TTL_MILLIS, cached.getExpiresAt());

    LookupOutcome second = lookupRepository.lookupItem("item-second", false);
    assertTrue(second.fromCache);
    assertEquals(1, walmartService.getLookupCount());
    ListItem secondAfterCacheHit = itemRepository.getById("item-second");
    assertEquals("A40", secondAfterCacheHit.getAisle());
    assertEquals(LookupStatus.FOUND, secondAfterCacheHit.getLookupStatus());
    assertEquals(LookupSource.CACHE, secondAfterCacheHit.getLookupSource());
    assertEquals("eggs", secondAfterCacheHit.getRawText());

    ListItem corrected = markIncorrect.mark("item-second", "C12", null).get();
    assertEquals("C12", corrected.getAisle());
    assertEquals(LookupStatus.FOUND, corrected.getLookupStatus());
    assertEquals(LookupSource.MANUAL, corrected.getLookupSource());
    assertEquals("eggs", corrected.getRawText());
    AisleCache manualCache = cacheRepository.find(walmart.getId(), "eggs");
    assertNotNull(manualCache);
    assertEquals("C12", manualCache.getAisle());
    assertEquals(LookupSource.MANUAL, manualCache.getSource());
    List<RejectedAisleResult> rejections =
        rejectionRepository.findActiveByKey(walmart.getId(), "eggs", clock.nowMillis());
    assertEquals(1, rejections.size());

    lookupRepository.lookupItem("item-second", true);
    assertEquals(1, walmartService.getLookupCount());
    ListItem afterManualRefresh = itemRepository.getById("item-second");
    assertEquals("C12", afterManualRefresh.getAisle());
    assertEquals(LookupSource.MANUAL, afterManualRefresh.getLookupSource());

    ListItem cleared = markIncorrect.mark("item-first", null, null).get();
    assertNull(cleared.getAisle());
    assertNull(cleared.getBay());
    assertNull(cleared.getMatchedProductName());
    assertEquals(LookupStatus.NOT_FOUND, cleared.getLookupStatus());
    assertEquals("eggs", cleared.getRawText());
    assertNull(cacheRepository.find(walmart.getId(), "eggs"));
    assertEquals(
        1, rejectionRepository.findActiveByKey(walmart.getId(), "eggs", clock.nowMillis()).size());

    LookupOutcome refresh = lookupRepository.lookupItem("item-first", true);
    assertFalse(refresh.fromCache);
    assertEquals(2, walmartService.getLookupCount());
    ListItem afterRefresh = itemRepository.getById("item-first");
    assertNull(afterRefresh.getAisle());
    assertNull(afterRefresh.getMatchedProductName());
    assertEquals(LookupStatus.NOT_FOUND, afterRefresh.getLookupStatus());
    assertNull(afterRefresh.getLookupSource());
    assertNull(cacheRepository.find(walmart.getId(), "eggs"));
    assertEquals("eggs", afterRefresh.getRawText());

    ListItem correctedFirst = markIncorrect.mark("item-first", "D4", null).get();
    assertEquals("D4", correctedFirst.getAisle());
    assertEquals(LookupStatus.FOUND, correctedFirst.getLookupStatus());
    assertEquals(LookupSource.MANUAL, correctedFirst.getLookupSource());
    lookupRepository.lookupItem("item-first", true);
    assertEquals(2, walmartService.getLookupCount());
    ListItem finalItem = itemRepository.getById("item-first");
    assertEquals("D4", finalItem.getAisle());
    assertEquals(LookupSource.MANUAL, finalItem.getLookupSource());
    assertEquals("eggs", finalItem.getRawText());
    AisleCache finalCache = cacheRepository.find(walmart.getId(), "eggs");
    assertNotNull(finalCache);
    assertEquals("D4", finalCache.getAisle());
    assertEquals(LookupSource.MANUAL, finalCache.getSource());
  }

  private static ListItem item(
      String id, String listId, String storeId, String text, LocalDate date, int sortPosition) {
    return ListItem.builder()
        .id(id)
        .listId(listId)
        .storeId(storeId)
        .rawText(text)
        .displayName(text)
        .normalizedText(text)
        .targetDate(date)
        .lookupStatus(LookupStatus.PENDING)
        .sortPosition(sortPosition)
        .createdAt(FakeClock.NOW)
        .updatedAt(FakeClock.NOW)
        .build();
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
    database.userDataDao().deleteRejectedAisleResults();
  }

  private static final class MutableClock implements Clock {

    private final AtomicLong now;

    private MutableClock(long start) {
      this.now = new AtomicLong(start);
    }

    @Override
    public long nowMillis() {
      return now.get();
    }
  }
}
