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
package com.fastshoppr.app.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.fastshoppr.app.data.remote.lookup.RateLimiter;
import com.fastshoppr.app.data.remote.lookup.StoreLookupSupport;
import com.fastshoppr.app.domain.error.AppError;
import com.fastshoppr.app.domain.lookup.StoreLookupRequest;
import com.fastshoppr.app.domain.lookup.StoreLookupResult;
import com.fastshoppr.app.domain.lookup.StoreLookupService;
import com.fastshoppr.app.domain.model.AisleCache;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.AisleSignMatch;
import com.fastshoppr.app.domain.model.ItemSource;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.model.RejectedAisleResult;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.AisleCacheRepository;
import com.fastshoppr.app.domain.repository.AisleLookupRepository;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.RejectedAisleResultRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.usecase.MatchItemToAisleSignUseCase;
import com.fastshoppr.app.testing.DirectExecutorService;
import com.fastshoppr.app.testing.FixedClock;
import com.fastshoppr.app.testing.FixedIdGenerator;
import com.google.gson.Gson;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class AisleLookupRepositoryRejectionTest {

  @Rule
  public final InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

  private FixedClock clock;
  private ListItemRepository itemRepo;
  private AisleCacheRepository cacheRepo;
  private StoreRepository storeRepo;
  private RejectedAisleResultRepository rejectionRepo;
  private AisleSignRepository signRepo;
  private MatchItemToAisleSignUseCase signMatcher;
  private StoreLookupService walmartService;
  private AisleLookupRepositoryImpl repo;
  private Store walmartStore;
  private Gson gson;

  @Before
  public void setUp() {
    clock = new FixedClock(1_000_000L);
    itemRepo = mock(ListItemRepository.class);
    cacheRepo = mock(AisleCacheRepository.class);
    storeRepo = mock(StoreRepository.class);
    rejectionRepo = mock(RejectedAisleResultRepository.class);
    signRepo = mock(AisleSignRepository.class);
    signMatcher = mock(MatchItemToAisleSignUseCase.class);
    walmartService = mock(StoreLookupService.class);
    when(walmartService.getBrand()).thenReturn(StoreBrand.WALMART);
    gson = new Gson();
    walmartStore =
        new Store(
            "store-wm",
            StoreBrand.WALMART,
            "Walmart",
            null,
            null,
            null,
            null,
            null,
            null,
            false,
            true,
            false,
            0L,
            0L);
    when(storeRepo.getById("store-wm")).thenReturn(walmartStore);
    when(signMatcher.isSignLookupEnabled()).thenReturn(false);
    repo =
        new AisleLookupRepositoryImpl(
            itemRepo,
            cacheRepo,
            storeRepo,
            clock,
            new FixedIdGenerator(),
            new RateLimiter(clock),
            new StoreLookupSupport(),
            Set.of(walmartService),
            signRepo,
            signMatcher,
            gson,
            rejectionRepo);
  }

  private ListItem item(String id, String text, LookupStatus status, LookupSource source) {
    return ListItem.builder()
        .id(id)
        .listId("list-1")
        .storeId("store-wm")
        .rawText(text)
        .displayName(text)
        .normalizedText(text)
        .targetDate(LocalDate.of(2026, 11, 12))
        .lookupStatus(status)
        .lookupSource(source)
        .source(ItemSource.TYPED)
        .sortPosition(0)
        .createdAt(1L)
        .updatedAt(1L)
        .build();
  }

  @Test
  public void rejectedCacheNotAppliedForceRefreshStillRefused() {
    when(rejectionRepo.findActiveByKey("store-wm", "milk", clock.nowMillis()))
        .thenReturn(
            List.of(
                new RejectedAisleResult(
                    "r1",
                    "store-wm",
                    "milk",
                    "store-wm\nmilk\nA1\n\nMilk",
                    clock.nowMillis(),
                    clock.nowMillis() + 90L * 24 * 60 * 60 * 1000L,
                    null)));
    // Network returns the same rejected aisle; applyNetworkResult must refuse it.
    when(walmartService.lookup(any(StoreLookupRequest.class)))
        .thenReturn(
            CompletableFuture.completedFuture(
                new StoreLookupResult.Found("A1", null, "Milk", null, 0.9f, LookupSource.WALMART_WEBVIEW)));

    repo = newRejectionAwareRepoWithService(walmartService);
    ListItem item = item("i2", "milk", LookupStatus.PENDING, null);
    when(itemRepo.getById("i2")).thenReturn(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i2", true, false);

    assertEquals(LookupStatus.NOT_FOUND, outcome.item.getLookupStatus());
    assertNull(outcome.item.getAisle());
    verify(cacheRepo, never()).find(anyString(), anyString()); // force refresh bypasses cache
  }

  @Test
  public void rejectedWebsiteNotApplied() {
    when(rejectionRepo.findActiveByKey("store-wm", "milk", clock.nowMillis()))
        .thenReturn(
            List.of(
                new RejectedAisleResult(
                    "r1", "store-wm", "milk", "store-wm\nmilk\nA1\n\nMilk", clock.nowMillis(),
                    clock.nowMillis() + 90L * 24 * 60 * 60 * 1000L, null)));
    when(storeRepo.getById("store-wm")).thenReturn(walmartStore);
    walmartService = mock(StoreLookupService.class);
    when(walmartService.getBrand()).thenReturn(StoreBrand.WALMART);
    when(walmartService.lookup(any(StoreLookupRequest.class)))
        .thenReturn(
            CompletableFuture.completedFuture(
                new StoreLookupResult.Found("A1", null, "Milk", null, 0.9f, LookupSource.WALMART_WEBVIEW)));

    repo = newRejectionAwareRepoWithService(walmartService);
    ListItem item = item("i3", "milk", LookupStatus.PENDING, null);
    when(itemRepo.getById("i3")).thenReturn(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i3", true, false);

    assertEquals(LookupStatus.NOT_FOUND, outcome.item.getLookupStatus());
    assertNull(outcome.item.getAisle());
    assertNull(outcome.item.getMatchedProductName());
  }

  @Test
  public void manualEntryNeverGatedByRejection() {
    when(rejectionRepo.findActiveByKey("store-wm", "milk", clock.nowMillis()))
        .thenReturn(
            List.of(
                new RejectedAisleResult(
                    "r1", "store-wm", "milk", "store-wm\nmilk\nA1\n\nMilk", clock.nowMillis(),
                    clock.nowMillis() + 90L * 24 * 60 * 60 * 1000L, null)));

    repo = newRejectionAwareRepo();
    ListItem item = item("i4", "milk", LookupStatus.FOUND, LookupSource.MANUAL);
    item = ListItem.builderFrom(item).aisle("A12").build();
    when(itemRepo.getById("i4")).thenReturn(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i4", true, false);

    assertEquals(LookupSource.MANUAL, outcome.item.getLookupSource());
    assertEquals("A12", outcome.item.getAisle());
    verify(walmartService, never()).lookup(any(StoreLookupRequest.class));
  }

  @Test
  public void differentFingerprintAcceptedAfterRejection() {
    // Existing rejection is for "milk -> A1 -> Milk"; a new lookup reports "milk -> B2 -> 2% Milk"
    // which has a different fingerprint and should be accepted.
    when(cacheRepo.find("store-wm", "milk")).thenReturn(null);
    when(rejectionRepo.findActiveByKey("store-wm", "milk", clock.nowMillis()))
        .thenReturn(
            List.of(
                new RejectedAisleResult(
                    "r1", "store-wm", "milk", "store-wm\nmilk\nA1\n\nMilk", clock.nowMillis(),
                    clock.nowMillis() + 90L * 24 * 60 * 60 * 1000L, null)));
    when(walmartService.lookup(any(StoreLookupRequest.class)))
        .thenReturn(
            CompletableFuture.completedFuture(
                new StoreLookupResult.Found("B2", null, "2% Milk", null, 0.9f, LookupSource.WALMART_WEBVIEW)));

    repo = newRejectionAwareRepoWithService(walmartService);
    ListItem item = item("i5", "milk", LookupStatus.PENDING, null);
    when(itemRepo.getById("i5")).thenReturn(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i5", true, false);

    assertEquals(LookupStatus.FOUND, outcome.item.getLookupStatus());
    assertEquals("B2", outcome.item.getAisle());
    assertEquals("2% Milk", outcome.item.getMatchedProductName());
  }

  private AisleLookupRepositoryImpl newRejectionAwareRepo() {
    return new AisleLookupRepositoryImpl(
        itemRepo,
        cacheRepo,
        storeRepo,
        clock,
        new FixedIdGenerator(),
        new RateLimiter(clock),
        new StoreLookupSupport(),
        Set.of(walmartService),
        signRepo,
        signMatcher,
        gson,
        rejectionRepo);
  }

  private AisleLookupRepositoryImpl newRejectionAwareRepoWithService(StoreLookupService service) {
    return new AisleLookupRepositoryImpl(
        itemRepo,
        cacheRepo,
        storeRepo,
        clock,
        new FixedIdGenerator(),
        new RateLimiter(clock),
        new StoreLookupSupport(),
        Set.of(service),
        signRepo,
        signMatcher,
        gson,
        rejectionRepo);
  }
}
