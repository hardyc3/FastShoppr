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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;
import com.fastshoppr.app.data.remote.lookup.RateLimiter;
import com.fastshoppr.app.data.remote.lookup.StoreLookupSupport;
import com.fastshoppr.app.domain.error.AppError;
import com.fastshoppr.app.domain.lookup.LookupCandidatesCodec;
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
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.observation.Observable;
import com.fastshoppr.app.domain.observation.Registration;
import com.fastshoppr.app.domain.repository.AisleCacheRepository;
import com.fastshoppr.app.domain.repository.AisleLookupRepository;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.usecase.MatchItemToAisleSignUseCase;
import com.fastshoppr.app.testing.FixedClock;
import com.fastshoppr.app.testing.FixedIdGenerator;
import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class AisleLookupRepositoryImplTest {

  @Rule
  public final InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

  private FixedClock clock;
  private FakeItemRepository itemRepo;
  private FakeCacheRepository cacheRepo;
  private FakeStoreRepository storeRepo;
  private CountingService walmartService;
  private AisleLookupRepositoryImpl repo;
  private Store walmartStore;

  @Before
  public void setUp() {
    clock = new FixedClock(1_000_000L);
    itemRepo = new FakeItemRepository();
    cacheRepo = new FakeCacheRepository();
    storeRepo = new FakeStoreRepository();
    walmartService = new CountingService(StoreBrand.WALMART);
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
    storeRepo.put(walmartStore);
    repo =
        new AisleLookupRepositoryImpl(
            itemRepo,
            cacheRepo,
            storeRepo,
            clock,
            new FixedIdGenerator(),
            new RateLimiter(clock),
            new StoreLookupSupport(),
            Set.of(walmartService));
  }

  @Test
  public void observableDeliversCurrentValueAndStopsAfterClose() {
    MutableLiveData<String> source = new MutableLiveData<>("initial");
    Observable<String> observable = new LiveDataObservable<>(source);
    List<String> values = new ArrayList<>();

    Registration registration = observable.subscribe(values::add);
    assertEquals(List.of("initial"), values);
    source.setValue("next");
    assertEquals(List.of("initial", "next"), values);

    registration.close();
    source.setValue("after-close");
    assertEquals(2, values.size());
  }

  @Test
  public void cacheHitAvoidsNetwork() {
    cacheRepo.put(
        new AisleCache(
            "c1",
            walmartStore.getId(),
            "milk",
            "A1",
            null,
            "Milk",
            null,
            0.9f,
            LookupSource.WALMART_WEBVIEW,
            clock.nowMillis(),
            clock.nowMillis() + 10_000L));
    ListItem item = item("i1", "milk", LookupStatus.PENDING, null);
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i1", false);

    assertTrue(outcome.fromCache);
    assertFalse(outcome.stale);
    assertEquals(0, walmartService.calls.get());
    assertEquals(LookupStatus.FOUND, outcome.item.getLookupStatus());
    assertEquals(LookupSource.CACHE, outcome.item.getLookupSource());
    assertEquals("A1", outcome.item.getAisle());
  }

  @Test
  public void manualPrecedenceSkipsLookup() {
    ListItem item = item("i2", "milk", LookupStatus.FOUND, LookupSource.MANUAL);
    item = ListItem.builderFrom(item).aisle("M1").build();
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i2", true);

    assertEquals(0, walmartService.calls.get());
    assertEquals(LookupSource.MANUAL, outcome.item.getLookupSource());
    assertEquals("M1", outcome.item.getAisle());
  }

  @Test
  public void manualCacheRowIsNotOverwrittenByForceRefresh() {
    cacheRepo.put(
        new AisleCache(
            "c-manual",
            walmartStore.getId(),
            "milk",
            "M9",
            null,
            null,
            null,
            null,
            LookupSource.MANUAL,
            clock.nowMillis() - 1000L,
            clock.nowMillis() + AisleCache.TTL_MILLIS));
    walmartService.result =
        new StoreLookupResult.Found("A1", null, "Milk", null, 0.9f, LookupSource.WALMART_WEBVIEW);
    ListItem item = item("i-manual-cache", "milk", LookupStatus.PENDING, null);
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i-manual-cache", true);

    assertEquals(0, walmartService.calls.get());
    assertEquals("M9", outcome.item.getAisle());
    assertEquals(LookupSource.MANUAL, outcome.item.getLookupSource());
    assertEquals(LookupSource.MANUAL, cacheRepo.find(walmartStore.getId(), "milk").getSource());
    assertEquals("M9", cacheRepo.find(walmartStore.getId(), "milk").getAisle());
  }

  @Test
  public void blockedResponseStopsAndMarksErrorWithoutRetry() {
    walmartService.result = new StoreLookupResult.Blocked("blocked");
    ListItem item = item("i3", "eggs", LookupStatus.PENDING, null);
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i3", false);

    assertTrue(outcome.blocked);
    assertEquals(1, walmartService.calls.get());
    assertEquals(LookupStatus.ERROR, outcome.item.getLookupStatus());
    assertTrue(outcome.item.getLookupError().startsWith("BLOCKED"));
  }

  @Test
  public void alternateQueriesUsedAfterNoResult() {
    walmartService.results = new ArrayList<>();
    walmartService.results.add(new StoreLookupResult.NotFound("no"));
    walmartService.results.add(
        new StoreLookupResult.Found(
            "B2", null, "2% Milk", null, 0.9f, LookupSource.WALMART_WEBVIEW));
    ListItem item = item("i4", "2 gallons milk", LookupStatus.PENDING, null);
    item =
        ListItem.builderFrom(item)
            .displayName("2 gallons milk")
            .normalizedText("2 gallons milk")
            .build();
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i4", false);

    assertEquals(2, walmartService.calls.get());
    assertEquals(LookupStatus.FOUND, outcome.item.getLookupStatus());
    assertEquals("B2", outcome.item.getAisle());
  }

  @Test
  public void staleCacheUsableOnNetworkUnavailable() {
    cacheRepo.put(
        new AisleCache(
            "c2",
            walmartStore.getId(),
            "bread",
            "C3",
            null,
            "Bread",
            null,
            0.8f,
            LookupSource.WALMART_WEBVIEW,
            clock.nowMillis() - 100_000L,
            clock.nowMillis() - 1L)); // expired
    walmartService.result = new StoreLookupResult.Error(new AppError.NetworkUnavailable("offline"));
    ListItem item = item("i5", "bread", LookupStatus.PENDING, null);
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i5", false);

    assertTrue(outcome.fromCache);
    assertTrue(outcome.stale);
    assertEquals(LookupSource.CACHE, outcome.item.getLookupSource());
    assertEquals("C3", outcome.item.getAisle());
    assertNotNull(outcome.item.getLookupError());
  }

  @Test
  public void errorAndBlockedPreserveKnownAisle() {
    walmartService.result = new StoreLookupResult.Blocked("blocked");
    ListItem item = item("i6", "eggs", LookupStatus.FOUND, LookupSource.WALMART_WEBVIEW);
    item = ListItem.builderFrom(item).aisle("B1").matchedProductName("Large Eggs").build();
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome blockedOutcome = repo.lookupItem("i6", true);
    assertEquals("B1", blockedOutcome.item.getAisle());
    assertEquals("Large Eggs", blockedOutcome.item.getMatchedProductName());
    assertEquals(LookupStatus.ERROR, blockedOutcome.item.getLookupStatus());

    walmartService.result = new StoreLookupResult.Error(new AppError.NetworkUnavailable("down"));
    // no expired cache present, so the error outcome stands; aisle must still be preserved
    AisleLookupRepository.LookupOutcome errorOutcome = repo.lookupItem("i6", true);
    assertEquals("B1", errorOutcome.item.getAisle());
    assertEquals("Large Eggs", errorOutcome.item.getMatchedProductName());
    assertEquals(LookupStatus.ERROR, errorOutcome.item.getLookupStatus());
  }

  @Test
  public void applyCandidateDoesNotOverwriteManualValue() {
    ListItem item = item("i7", "eggs", LookupStatus.FOUND, LookupSource.MANUAL);
    item = ListItem.builderFrom(item).aisle("M1").build();
    itemRepo.insert(item);

    ListItem updated =
        repo.applyCandidate(
            "i7",
            new StoreLookupResult.Found(
                "C2",
                "003",
                "Eggs",
                "https://www.walmart.com/ip/eggs/1",
                0.9f,
                LookupSource.WALMART_WEBVIEW));

    assertEquals("M1", updated.getAisle());
    assertEquals(LookupSource.MANUAL, updated.getLookupSource());
  }

  @Test
  public void applyCandidateConfirmsPickedMatch() {
    ListItem item = item("i8", "eggs", LookupStatus.NEEDS_REVIEW, LookupSource.WALMART_WEBVIEW);
    itemRepo.insert(item);

    ListItem updated =
        repo.applyCandidate(
            "i8",
            new StoreLookupResult.Found(
                "C2",
                "003",
                "Eggs",
                "https://www.walmart.com/ip/eggs/1",
                0.5f,
                LookupSource.WALMART_WEBVIEW));

    assertEquals(LookupStatus.FOUND, updated.getLookupStatus());
    assertNull(updated.getLookupError());
    assertEquals("C2", updated.getAisle());
    assertEquals("003", updated.getBay());
    assertEquals("Eggs", updated.getMatchedProductName());
  }

  @Test
  public void transientErrorIsRetriedTwiceThenGivesUp() {
    TransientErrorService service = new TransientErrorService();
    repo =
        new AisleLookupRepositoryImpl(
            itemRepo,
            cacheRepo,
            storeRepo,
            clock,
            new FixedIdGenerator(),
            new RateLimiter(clock),
            new StoreLookupSupport(),
            Set.of(service));
    ListItem item = item("i9", "eggs", LookupStatus.PENDING, null);
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i9", true);

    assertEquals(3, service.calls.get()); // initial + 2 retries (MAX_ATTEMPTS)
    assertEquals(LookupStatus.ERROR, outcome.item.getLookupStatus());
  }

  @Test
  public void blockedIsNeverRetried() {
    walmartService.result = new StoreLookupResult.Blocked("blocked");
    ListItem item = item("i10", "eggs", LookupStatus.PENDING, null);
    itemRepo.insert(item);

    repo.lookupItem("i10", true);

    assertEquals(1, walmartService.calls.get());
  }

  @Test
  public void multipleResultPersistsCandidatesForRowPicker() {
    walmartService.result =
        new StoreLookupResult.Multiple(
            List.of(
                new StoreLookupResult.Found(
                    "A1", null, "Milk A", null, 0.7f, LookupSource.WALMART_WEBVIEW),
                new StoreLookupResult.Found(
                    "A2", null, "Milk B", null, 0.6f, LookupSource.WALMART_WEBVIEW)));
    ListItem item = item("i11", "milk", LookupStatus.PENDING, null);
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i11", true);

    assertEquals(LookupStatus.NEEDS_REVIEW, outcome.item.getLookupStatus());
    List<StoreLookupResult.Found> candidates =
        LookupCandidatesCodec.decode(outcome.item.getMatchCandidatesJson());
    assertEquals(2, candidates.size());
    assertEquals("A2", candidates.get(1).getAisle());
  }

  @Test
  public void foundAfterMultipleClearsPersistedCandidates() {
    walmartService.results = new ArrayList<>();
    walmartService.results.add(
        new StoreLookupResult.Multiple(
            List.of(
                new StoreLookupResult.Found(
                    "A1", null, "Milk A", null, 0.7f, LookupSource.WALMART_WEBVIEW))));
    ListItem item = item("i12", "milk", LookupStatus.PENDING, null);
    itemRepo.insert(item);
    repo.lookupItem("i12", true);
    assertNotNull(itemRepo.getById("i12").getMatchCandidatesJson());

    walmartService.results = new ArrayList<>();
    walmartService.results.add(
        new StoreLookupResult.Found("A9", null, "Milk", null, 0.9f, LookupSource.WALMART_WEBVIEW));
    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i12", true);

    assertEquals(LookupStatus.FOUND, outcome.item.getLookupStatus());
    assertEquals(null, outcome.item.getMatchCandidatesJson());
  }

  @Test
  public void candidatesPersistAcrossCacheMiss() {
    // cache hit path must not keep stale candidate payloads either
    cacheRepo.put(
        new AisleCache(
            "c9",
            walmartStore.getId(),
            "milk",
            "B7",
            null,
            "Milk",
            null,
            0.9f,
            LookupSource.WALMART_WEBVIEW,
            clock.nowMillis(),
            clock.nowMillis() + 10_000L));
    ListItem item = item("i13", "milk", LookupStatus.NEEDS_REVIEW, LookupSource.WALMART_WEBVIEW);
    item = ListItem.builderFrom(item).matchCandidatesJson("[{\"aisle\":\"A1\"}]").build();
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i13", false);

    assertTrue(outcome.fromCache);
    assertEquals(null, outcome.item.getMatchCandidatesJson());
  }

  @Test
  public void repositoryReservesRateLimitSlotBeforeLookup() {
    CountingRateLimiter limiter = new CountingRateLimiter(clock);
    repo =
        new AisleLookupRepositoryImpl(
            itemRepo,
            cacheRepo,
            storeRepo,
            clock,
            new FixedIdGenerator(),
            limiter,
            new StoreLookupSupport(),
            Set.of(walmartService));
    ListItem item = item("i-rate", "milk", LookupStatus.PENDING, null);
    itemRepo.insert(item);

    repo.lookupItem("i-rate", true);

    assertEquals(1, limiter.calls.get());
  }

  @Test
  public void enabledSmithsBrandCallsItsOwnService() {
    Store smiths = store(StoreBrand.SMITHS, "store-smiths");
    storeRepo.put(smiths);
    CountingService smithsService = new CountingService(StoreBrand.SMITHS);
    smithsService.result =
        new StoreLookupResult.Found(
            "12", null, "Paper Towels", null, 0.9f, LookupSource.SMITHS_HTTP);
    repo =
        new AisleLookupRepositoryImpl(
            itemRepo,
            cacheRepo,
            storeRepo,
            clock,
            new FixedIdGenerator(),
            new RateLimiter(clock),
            new StoreLookupSupport(),
            Set.of(walmartService, smithsService));
    ListItem item = itemAtStore("i-smiths", "paper towels", smiths.getId());
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i-smiths", true);

    assertFalse(outcome.blocked);
    assertEquals(1, smithsService.calls.get());
    assertEquals(LookupStatus.FOUND, outcome.item.getLookupStatus());
    assertEquals(LookupSource.SMITHS_HTTP, outcome.item.getLookupSource());
    assertEquals("12", outcome.item.getAisle());
    assertEquals("paper towels", outcome.item.getRawText());
    assertEquals("paper towels", outcome.item.getDisplayName());
  }

  @Test
  public void enabledSmithsUsesItsServiceAndPreservesRawText() {
    Store smiths = store(StoreBrand.SMITHS, "store-smiths");
    storeRepo.put(smiths);
    CountingService smithsService = new CountingService(StoreBrand.SMITHS);
    smithsService.result = new StoreLookupResult.NotFound("No public aisle shown.");
    repo =
        new AisleLookupRepositoryImpl(
            itemRepo,
            cacheRepo,
            storeRepo,
            clock,
            new FixedIdGenerator(),
            new RateLimiter(clock),
            new StoreLookupSupport(),
            Set.of(walmartService, smithsService));
    ListItem item = itemAtStore("i-smiths", "milk", smiths.getId());
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i-smiths", true);

    assertEquals(1, smithsService.calls.get());
    assertTrue(outcome.result instanceof StoreLookupResult.NotFound);
    assertEquals(LookupStatus.NOT_FOUND, outcome.item.getLookupStatus());
    assertEquals("NOT_FOUND|No public aisle shown.", outcome.item.getLookupError());
    assertEquals("milk", outcome.item.getRawText());
    assertEquals("milk", outcome.item.getDisplayName());
  }

  @Test
  public void customStoreKeepsManualOnlyItemUnchanged() {
    Store custom = store(StoreBrand.CUSTOM, "store-custom");
    storeRepo.put(custom);
    ListItem item = itemAtStore("i-custom", "milk", custom.getId());
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i-custom", true);

    assertFalse(outcome.blocked);
    assertNull(outcome.result);
    assertEquals(LookupStatus.PENDING, outcome.item.getLookupStatus());
  }

  @Test
  public void cachedAisleIsReusedBeforeNetworkLookup() {
    Store smiths = store(StoreBrand.SMITHS, "store-smiths-cache");
    storeRepo.put(smiths);
    cacheRepo.put(
        new AisleCache(
            "c-smiths",
            smiths.getId(),
            "paper towels",
            "12",
            null,
            "Paper Towels",
            null,
            0.9f,
            LookupSource.MANUAL,
            clock.nowMillis(),
            clock.nowMillis() + 10_000L));
    ListItem item = itemAtStore("i-smiths-cache", "paper towels", smiths.getId());
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i-smiths-cache", false);

    assertTrue(outcome.fromCache);
    assertFalse(outcome.blocked);
    assertEquals("12", outcome.item.getAisle());
    assertEquals("paper towels", outcome.item.getRawText());
    assertEquals("paper towels", outcome.item.getDisplayName());
  }

  @Test
  public void lowConfidenceCacheHitStaysInReview() {
    Store smiths = store(StoreBrand.SMITHS, "store-smiths-review");
    storeRepo.put(smiths);
    cacheRepo.put(
        new AisleCache(
            "c-smiths-review",
            smiths.getId(),
            "paper towels",
            "12",
            null,
            "Paper Towels",
            null,
            0.55f,
            LookupSource.SMITHS_HTTP,
            clock.nowMillis(),
            clock.nowMillis() + 10_000L));
    ListItem item = itemAtStore("i-smiths-review", "paper towels", smiths.getId());
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i-smiths-review", false);

    assertTrue(outcome.fromCache);
    assertEquals(LookupStatus.NEEDS_REVIEW, outcome.item.getLookupStatus());
    assertNotNull(outcome.item.getLookupError());
  }

  @Test
  public void foundResultIsCachedForNinetyDays() {
    ListItem item = item("i-ttl", "milk", LookupStatus.PENDING, null);
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i-ttl", false);

    assertEquals(
        clock.nowMillis() + 90L * 24L * 60L * 60L * 1000L, outcome.cacheEntry.getExpiresAt());
    assertFalse(outcome.cacheEntry.isExpired(clock.nowMillis() + 89L * 24L * 60L * 60L * 1000L));
    assertTrue(outcome.cacheEntry.isExpired(clock.nowMillis() + 91L * 24L * 60L * 60L * 1000L));
  }

  @Test
  public void cacheIsScopedToStoreBrandEvenWhenStoreIdIsReused() {
    cacheRepo.put(
        new AisleCache(
            "c-wm",
            walmartStore.getId(),
            "paper towels",
            "A1",
            null,
            "Paper Towels",
            null,
            0.9f,
            LookupSource.WALMART_WEBVIEW,
            clock.nowMillis(),
            clock.nowMillis() + 10_000L));
    Store smiths = store(StoreBrand.SMITHS, walmartStore.getId());
    storeRepo.put(smiths);
    ListItem item = itemAtStore("i-separate", "paper towels", smiths.getId());
    itemRepo.insert(item);

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("i-separate", false);

    assertFalse(outcome.fromCache);
    assertTrue(outcome.result instanceof StoreLookupResult.Error);
    assertEquals(LookupStatus.ERROR, outcome.item.getLookupStatus());
  }

  @Test
  public void signMatchWinsOverCacheAndPersistsProvenanceWithoutChangingRawText() {
    AisleSign sign = aisleSign("sign-1", walmartStore.getId(), "A7", "milk");
    prepareSignAwareRepository(
        List.of(sign), new AisleSignMatch.Matched("sign-1", "A7", "3", 0.9f), true);
    cacheRepo.put(
        new AisleCache(
            "cached-milk",
            walmartStore.getId(),
            "milk",
            "B2",
            null,
            "Milk",
            null,
            0.9f,
            LookupSource.WALMART_WEBVIEW,
            clock.nowMillis(),
            clock.nowMillis() + 10_000L));
    itemRepo.insert(item("sign-win", "milk", LookupStatus.PENDING, null));

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("sign-win", false);

    assertEquals("A7", outcome.item.getAisle());
    assertEquals("3", outcome.item.getBay());
    assertEquals(LookupSource.AISLE_SIGN_RULE, outcome.item.getLookupSource());
    assertEquals("milk", outcome.item.getRawText());
    assertEquals(0, walmartService.calls.get());
    var provenance =
        JsonParser.parseString(outcome.item.getMatchCandidatesJson()).getAsJsonArray().get(0);
    assertEquals("sign-1", provenance.getAsJsonObject().get("signId").getAsString());
    assertEquals(0.9f, provenance.getAsJsonObject().get("confidence").getAsFloat(), 0.0f);
  }

  @Test
  public void signResultIsWrittenToAisleCache() {
    AisleSign sign = aisleSign("sign-cache", walmartStore.getId(), "C2", "bread");
    prepareSignAwareRepository(
        List.of(sign), new AisleSignMatch.Matched("sign-cache", "C2", null, 0.9f), true);
    itemRepo.insert(item("sign-cache-item", "bread", LookupStatus.PENDING, null));

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("sign-cache-item", false);

    assertEquals(LookupSource.AISLE_SIGN_RULE, outcome.item.getLookupSource());
    AisleCache cached = cacheRepo.find(walmartStore.getId(), "bread");
    assertNotNull(cached);
    assertEquals("C2", cached.getAisle());
    assertEquals(LookupSource.AISLE_SIGN_RULE, cached.getSource());
    assertEquals(0, walmartService.calls.get());
  }

  @Test
  public void activeSignCorpusFallsBackToCacheButNeverCallsRetailerForUnknownItem() {
    AisleSign sign = aisleSign("sign-2", walmartStore.getId(), "A7", "milk");
    prepareSignAwareRepository(List.of(sign), new AisleSignMatch.NoMatch(), true);
    cacheRepo.put(
        new AisleCache(
            "cached-bread",
            walmartStore.getId(),
            "bread",
            "B4",
            null,
            "Bread",
            null,
            0.9f,
            LookupSource.WALMART_WEBVIEW,
            clock.nowMillis(),
            clock.nowMillis() + 10_000L));
    itemRepo.insert(item("bread-cache", "bread", LookupStatus.PENDING, null));

    AisleLookupRepository.LookupOutcome cacheOutcome = repo.lookupItem("bread-cache", false);
    assertTrue(cacheOutcome.fromCache);
    assertEquals("B4", cacheOutcome.item.getAisle());

    itemRepo.insert(item("unknown-with-sign", "cereal", LookupStatus.PENDING, null));
    AisleLookupRepository.LookupOutcome unknown = repo.lookupItem("unknown-with-sign", false);
    assertEquals(LookupStatus.NOT_FOUND, unknown.item.getLookupStatus());
    assertNull(unknown.item.getAisle());
    assertEquals(0, walmartService.calls.get());
  }

  @Test
  public void disabledSignLookupRetainsCacheThenWebsiteBehavior() {
    AisleSign sign = aisleSign("sign-3", walmartStore.getId(), "A7", "milk");
    prepareSignAwareRepository(
        List.of(sign), new AisleSignMatch.Matched("sign-3", "A7", null, 0.9f), false);
    itemRepo.insert(item("sign-disabled", "milk", LookupStatus.PENDING, null));

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("sign-disabled", false);

    assertEquals(1, walmartService.calls.get());
    assertEquals(LookupSource.WALMART_WEBVIEW, outcome.item.getLookupSource());
    assertEquals("A1", outcome.item.getAisle());
  }

  @Test
  public void aiSourceIsStoredOnlyForValidatedAiMatch() {
    AisleSign sign = aisleSign("sign-ai", walmartStore.getId(), "12", "dairy");
    prepareSignAwareRepository(
        List.of(sign), new AisleSignMatch.Matched("sign-ai", "12", null, 0.8f, true), true);
    itemRepo.insert(item("ai-sign", "dairy", LookupStatus.PENDING, null));

    AisleLookupRepository.LookupOutcome outcome = repo.lookupItem("ai-sign", false, true);

    assertEquals(LookupSource.AISLE_SIGN_AI, outcome.item.getLookupSource());
    assertEquals(0, walmartService.calls.get());
  }

  private void prepareSignAwareRepository(
      List<AisleSign> signs, AisleSignMatch match, boolean enabled) {
    AisleSignRepository signRepository = mock(AisleSignRepository.class);
    MatchItemToAisleSignUseCase matcher = mock(MatchItemToAisleSignUseCase.class);
    when(matcher.isSignLookupEnabled()).thenReturn(enabled);
    when(signRepository.getActiveByStore(walmartStore.getId())).thenReturn(signs);
    when(matcher.match(anyString(), eq(signs), anyBoolean()))
        .thenReturn(CompletableFuture.completedFuture(match));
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
            signRepository,
            matcher,
            new Gson());
  }

  private static AisleSign aisleSign(String id, String storeId, String aisle, String category) {
    return new AisleSign(
        id, storeId, category, List.of(category.split("\\s+")), aisle, null, 0.9f, 1, 1, null);
  }

  private Store store(StoreBrand brand, String id) {
    return new Store(
        id, brand, brand.name(), null, null, null, null, null, null, false, true, false, 0L, 0L);
  }

  private ListItem item(String id, String text, LookupStatus status, LookupSource source) {
    return ListItem.builder()
        .id(id)
        .listId("list-1")
        .storeId(walmartStore.getId())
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

  private ListItem itemAtStore(String id, String text, String storeId) {
    return ListItem.builder()
        .id(id)
        .listId("list-1")
        .storeId(storeId)
        .rawText(text)
        .displayName(text)
        .normalizedText(text)
        .targetDate(LocalDate.of(2026, 11, 12))
        .lookupStatus(LookupStatus.PENDING)
        .source(ItemSource.TYPED)
        .sortPosition(0)
        .createdAt(1L)
        .updatedAt(1L)
        .build();
  }

  static class CountingRateLimiter extends RateLimiter {
    final AtomicInteger calls = new AtomicInteger();

    CountingRateLimiter(FixedClock clock) {
      super(clock);
    }

    @Override
    public void acquire(StoreBrand brand) {
      calls.incrementAndGet();
    }
  }

  static class CountingService implements StoreLookupService {
    final StoreBrand brand;
    final AtomicInteger calls = new AtomicInteger();
    StoreLookupResult result =
        new StoreLookupResult.Found("A1", null, "P", null, 0.9f, LookupSource.WALMART_WEBVIEW);
    List<StoreLookupResult> results;

    CountingService(StoreBrand brand) {
      this.brand = brand;
    }

    @Override
    public StoreBrand getBrand() {
      return brand;
    }

    @Override
    public CompletableFuture<StoreLookupResult> lookup(StoreLookupRequest request) {
      int i = calls.getAndIncrement();
      if (results != null && i < results.size()) {
        return CompletableFuture.completedFuture(results.get(i));
      }
      if (results != null && !results.isEmpty()) {
        return CompletableFuture.completedFuture(results.get(results.size() - 1));
      }
      return CompletableFuture.completedFuture(result);
    }
  }

  static class TransientErrorService implements StoreLookupService {
    final AtomicInteger calls = new AtomicInteger();

    @Override
    public StoreBrand getBrand() {
      return StoreBrand.WALMART;
    }

    @Override
    public CompletableFuture<StoreLookupResult> lookup(StoreLookupRequest request) {
      calls.incrementAndGet();
      return CompletableFuture.completedFuture(
          new StoreLookupResult.Error(new AppError.NetworkUnavailable("transient")));
    }
  }

  static class FakeItemRepository implements ListItemRepository {
    final Map<String, ListItem> items = new HashMap<>();

    @Override
    public Observable<List<ListItem>> observeByList(String listId) {
      return this::observeItems;
    }

    @Override
    public Observable<List<ListItem>> observeByListAndStore(String listId, String storeId) {
      return FakeItemRepository::observeEmptyItems;
    }

    @Override
    public Observable<ListItem> observeById(String id) {
      return observer -> observeItem(observer, id);
    }

    private Registration observeItems(Consumer<List<ListItem>> observer) {
      observer.accept(new ArrayList<>(items.values()));
      return () -> {};
    }

    private static Registration observeEmptyItems(Consumer<List<ListItem>> observer) {
      observer.accept(List.of());
      return () -> {};
    }

    private Registration observeItem(Consumer<ListItem> observer, String id) {
      observer.accept(items.get(id));
      return () -> {};
    }

    @Override
    public List<ListItem> getByList(String listId) {
      return new ArrayList<>(items.values());
    }

    @Override
    public ListItem getById(String id) {
      return items.get(id);
    }

    @Override
    public int nextSortPosition(String listId, String storeId) {
      return 0;
    }

    @Override
    public void insert(ListItem item) {
      items.put(item.getId(), item);
    }

    @Override
    public void update(ListItem item) {
      items.put(item.getId(), item);
    }

    @Override
    public void setChecked(String id, boolean checked) {}

    @Override
    public List<ListItem> getByListAndLookupStatuses(String listId, List<LookupStatus> statuses) {
      return items.values().stream()
          .filter(item -> statuses.contains(item.getLookupStatus()))
          .toList();
    }

    @Override
    public int setLookupStatuses(
        String listId, List<LookupStatus> fromStatuses, LookupStatus toStatus, long updatedAt) {
      int count = 0;
      for (ListItem item : new ArrayList<>(items.values())) {
        if (item.getListId().equals(listId) && fromStatuses.contains(item.getLookupStatus())) {
          items.put(
              item.getId(),
              ListItem.builderFrom(item).lookupStatus(toStatus).updatedAt(updatedAt).build());
          count++;
        }
      }
      return count;
    }

    @Override
    public void softDelete(String id) {}

    @Override
    public ListItem moveToDate(String itemId, LocalDate targetDate, String targetListName) {
      return null;
    }

    @Override
    public int moveUncheckedItemsToList(
        String sourceListId, String targetListId, LocalDate targetDate) {
      return 0;
    }

    @Override
    public int purgeDeletedBefore(long cutoffMillis) {
      return 0;
    }
  }

  static class FakeCacheRepository implements AisleCacheRepository {
    final Map<String, AisleCache> byKey = new HashMap<>();

    private String key(String storeId, String q) {
      return storeId + "|" + q;
    }

    @Override
    public AisleCache find(String storeId, String normalizedQuery) {
      return byKey.get(key(storeId, normalizedQuery));
    }

    @Override
    public void put(AisleCache cache) {
      byKey.put(key(cache.getStoreId(), cache.getNormalizedQuery()), cache);
    }

    @Override
    public void delete(String id) {}

    @Override
    public void deleteByStore(String storeId) {}

    @Override
    public int deleteByStoreAndQuery(String storeId, String normalizedQuery) {
      return byKey.remove(key(storeId, normalizedQuery)) == null ? 0 : 1;
    }

    @Override
    public int deleteExpired(long nowMillis) {
      return 0;
    }
  }

  static class FakeStoreRepository implements StoreRepository {
    final Map<String, Store> stores = new HashMap<>();

    void put(Store s) {
      stores.put(s.getId(), s);
    }

    @Override
    public Observable<List<Store>> observeActive() {
      return this::observeStores;
    }

    private Registration observeStores(Consumer<List<Store>> observer) {
      observer.accept(new ArrayList<>(stores.values()));
      return () -> {};
    }

    @Override
    public List<Store> getActive() {
      return new ArrayList<>(stores.values());
    }

    @Override
    public Store getById(String id) {
      return stores.get(id);
    }

    @Override
    public Store findByBrand(StoreBrand brand) {
      return null;
    }

    @Override
    public Store getDefault() {
      return null;
    }

    @Override
    public void save(Store store) {
      stores.put(store.getId(), store);
    }

    @Override
    public void setDefault(String id) {}

    @Override
    public void archive(String id) {}

    @Override
    public void restore(String id) {}

    @Override
    public void softDelete(String id) {}

    @Override
    public void restoreDeleted(String id) {}

    @Override
    public List<Store> getDeletedWithinRestoreWindow() {
      return List.of();
    }

    @Override
    public int purgeDeletedBefore(long cutoffMillis) {
      return 0;
    }

    @Override
    public void delete(String id) {}
  }
}
