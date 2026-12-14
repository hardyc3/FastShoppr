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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
import com.fastshoppr.app.domain.lookup.StoreLookupRequest;
import com.fastshoppr.app.domain.lookup.StoreLookupService;
import com.fastshoppr.app.domain.model.AisleCache;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.AisleSignMatch;
import com.fastshoppr.app.domain.model.ItemSource;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.AisleCacheRepository;
import com.fastshoppr.app.domain.repository.AisleLookupRepository;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.usecase.MatchItemToAisleSignUseCase;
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

public class AisleLookupRepositorySignTest {

  @Rule
  public final InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

  private FixedClock clock;
  private ListItemRepository itemRepo;
  private AisleCacheRepository cacheRepo;
  private StoreRepository storeRepo;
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
    when(signMatcher.isSignLookupEnabled()).thenReturn(true);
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
            gson);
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

  private AisleSign sign(String aisle) {
    return new AisleSign(
        "s1",
        "store-wm",
        aisle + " Dairy",
        List.of(aisle, "dairy"),
        aisle,
        null,
        0.9f,
        1L,
        1L,
        null);
  }

  @Test
  public void manualItemSkipsSignCorpusAndWebsite() {
    ListItem item = item("i1", "milk", LookupStatus.FOUND, LookupSource.MANUAL);
    item = ListItem.builderFrom(item).aisle("M1").build();
    when(itemRepo.getById("i1")).thenReturn(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i1", true, false);

    assertEquals(LookupSource.MANUAL, outcome.item.getLookupSource());
    assertEquals("M1", outcome.item.getAisle());
    verify(signRepo, never()).getActiveByStore(anyString());
    verify(signMatcher, never()).match(eq("milk"), anyList(), eq(false));
    verify(walmartService, never()).lookup(any(StoreLookupRequest.class));
  }

  @Test
  public void signMatchWinsOverCacheAndWebsite() {
    ListItem item = item("i2", "milk", LookupStatus.PENDING, null);
    when(itemRepo.getById("i2")).thenReturn(item);
    AisleSign sign = sign("12");
    when(signRepo.getActiveByStore("store-wm")).thenReturn(List.of(sign));
    when(signMatcher.match(eq("milk"), eq(List.of(sign)), eq(false)))
        .thenReturn(
            CompletableFuture.completedFuture(
                new AisleSignMatch.Matched("s1", "12", null, 0.9f, false)));

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i2", false, false);

    assertEquals(LookupStatus.FOUND, outcome.item.getLookupStatus());
    assertEquals(LookupSource.AISLE_SIGN_RULE, outcome.item.getLookupSource());
    assertEquals("12", outcome.item.getAisle());
    verify(cacheRepo, never()).find(anyString(), anyString());
    verify(walmartService, never()).lookup(any(StoreLookupRequest.class));
  }

  @Test
  public void signCorpusNoMatchSkipsWebsiteLookup() {
    ListItem item = item("i3", "milk", LookupStatus.PENDING, null);
    when(itemRepo.getById("i3")).thenReturn(item);
    AisleSign sign = sign("12");
    when(signRepo.getActiveByStore("store-wm")).thenReturn(List.of(sign));
    when(signMatcher.match(eq("milk"), eq(List.of(sign)), eq(false)))
        .thenReturn(CompletableFuture.completedFuture(new AisleSignMatch.NoMatch()));

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i3", false, false);

    assertEquals(LookupStatus.NOT_FOUND, outcome.item.getLookupStatus());
    assertNull(outcome.item.getLookupSource());
    // Sign corpus is consulted first; cache is consulted next on a sign NoMatch, but the retailer
    // website is never called when an active sign corpus exists.
    verify(cacheRepo, atLeastOnce()).find(anyString(), anyString());
    verify(walmartService, never()).lookup(any(StoreLookupRequest.class));
  }

  @Test
  public void noSignCorpusFallsThroughToCacheThenWebsite() {
    ListItem item = item("i4", "milk", LookupStatus.PENDING, null);
    when(itemRepo.getById("i4")).thenReturn(item);
    when(signRepo.getActiveByStore("store-wm")).thenReturn(List.of());
    when(cacheRepo.find("store-wm", "milk"))
        .thenReturn(
            new AisleCache(
                "c1",
                "store-wm",
                "milk",
                "A1",
                null,
                "Milk",
                null,
                0.9f,
                LookupSource.WALMART_WEBVIEW,
                clock.nowMillis(),
                clock.nowMillis() + 10_000L));

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i4", false, false);

    assertEquals(LookupStatus.FOUND, outcome.item.getLookupStatus());
    assertTrue(outcome.fromCache);
    assertEquals(LookupSource.CACHE, outcome.item.getLookupSource());
    assertEquals("A1", outcome.item.getAisle());
    verify(walmartService, never()).lookup(any(StoreLookupRequest.class));
  }

  @Test
  public void signResultIsNotWrittenToAisleCache() {
    ListItem item = item("i5", "milk", LookupStatus.PENDING, null);
    when(itemRepo.getById("i5")).thenReturn(item);
    AisleSign sign = sign("12");
    when(signRepo.getActiveByStore("store-wm")).thenReturn(List.of(sign));
    when(signMatcher.match(eq("milk"), eq(List.of(sign)), eq(false)))
        .thenReturn(
            CompletableFuture.completedFuture(
                new AisleSignMatch.Matched("s1", "12", null, 0.9f, false)));

    repo.lookupItem("i5", false, false);

    verify(cacheRepo, never()).find(anyString(), anyString());
    verify(cacheRepo, never()).put(any(AisleCache.class));
    verify(walmartService, never()).lookup(any(StoreLookupRequest.class));
  }

  @Test
  public void aiSignMatchStampsAISLE_SIGN_AI() {
    ListItem item = item("i6", "milk", LookupStatus.PENDING, null);
    when(itemRepo.getById("i6")).thenReturn(item);
    AisleSign sign = sign("12");
    when(signRepo.getActiveByStore("store-wm")).thenReturn(List.of(sign));
    when(signMatcher.match(eq("milk"), eq(List.of(sign)), eq(true)))
        .thenReturn(
            CompletableFuture.completedFuture(
                new AisleSignMatch.Matched("s1", "12", null, 0.9f, true)));

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i6", false, true);

    assertEquals(LookupStatus.FOUND, outcome.item.getLookupStatus());
    assertEquals(LookupSource.AISLE_SIGN_AI, outcome.item.getLookupSource());
    assertEquals("12", outcome.item.getAisle());
    assertTrue(outcome.item.getMatchCandidatesJson() != null);
    verify(walmartService, never()).lookup(any(StoreLookupRequest.class));
  }
}
