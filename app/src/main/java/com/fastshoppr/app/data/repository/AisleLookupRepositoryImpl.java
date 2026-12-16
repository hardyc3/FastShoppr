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

import com.fastshoppr.app.data.remote.lookup.LookupQueryNormalizer;
import com.fastshoppr.app.data.remote.lookup.RateLimiter;
import com.fastshoppr.app.data.remote.lookup.StoreLookupSupport;
import com.fastshoppr.app.domain.error.AppError;
import com.fastshoppr.app.domain.id.IdGenerator;
import com.fastshoppr.app.domain.lookup.LookupCandidatesCodec;
import com.fastshoppr.app.domain.lookup.StoreLookupRequest;
import com.fastshoppr.app.domain.lookup.StoreLookupResult;
import com.fastshoppr.app.domain.lookup.StoreLookupService;
import com.fastshoppr.app.domain.model.AisleCache;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.AisleSignMatch;
import com.fastshoppr.app.domain.model.ItemLocation;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupErrorCode;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.AisleCacheRepository;
import com.fastshoppr.app.domain.repository.AisleLookupRepository;
import com.fastshoppr.app.domain.repository.AisleLookupRepository.LookupOutcome;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.RejectedAisleResultRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.time.Clock;
import com.fastshoppr.app.domain.usecase.AisleResultFingerprint;
import com.fastshoppr.app.domain.usecase.LookupAisleQuery;
import com.fastshoppr.app.domain.usecase.MatchItemToAisleSignUseCase;
import com.fastshoppr.app.domain.model.RejectedAisleResult;
import com.google.gson.Gson;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public final class AisleLookupRepositoryImpl implements AisleLookupRepository {

  private static final int MAX_ATTEMPTS = 3; // initial + 2 retries for transient errors
  private static final long INITIAL_BACKOFF_MS = 500L;
  private static final long ITEM_DEADLINE_MILLIS = 30_000L;
  private static final Map<LookupSource, StoreBrand> CACHE_SOURCE_BRANDS =
      Map.of(
          LookupSource.WALMART_WEBVIEW, StoreBrand.WALMART,
          LookupSource.SMITHS_HTTP, StoreBrand.SMITHS);

  private final ListItemRepository itemRepository;
  private final AisleCacheRepository cacheRepository;
  private final StoreRepository storeRepository;
  private final Clock clock;
  private final IdGenerator idGenerator;
  private final RateLimiter rateLimiter;
  private final StoreLookupSupport lookupSupport;
  private final Map<StoreBrand, StoreLookupService> services;
  private final AisleSignRepository aisleSignRepository;
  private final MatchItemToAisleSignUseCase aisleSignMatcher;
  private final Gson gson;
  private final RejectedAisleResultRepository rejectionRepository;

  @Inject
  public AisleLookupRepositoryImpl(
      ListItemRepository itemRepository,
      AisleCacheRepository cacheRepository,
      StoreRepository storeRepository,
      Clock clock,
      IdGenerator idGenerator,
      RateLimiter rateLimiter,
      StoreLookupSupport lookupSupport,
      Set<StoreLookupService> serviceSet,
      AisleSignRepository aisleSignRepository,
      MatchItemToAisleSignUseCase aisleSignMatcher,
      Gson gson,
      com.fastshoppr.app.domain.repository.RejectedAisleResultRepository rejectionRepository) {
    this.itemRepository = itemRepository;
    this.cacheRepository = cacheRepository;
    this.storeRepository = storeRepository;
    this.clock = clock;
    this.idGenerator = idGenerator;
    this.rateLimiter = rateLimiter;
    this.lookupSupport = lookupSupport;
    this.aisleSignRepository = aisleSignRepository;
    this.aisleSignMatcher = aisleSignMatcher;
    this.gson = gson;
    this.rejectionRepository = java.util.Objects.requireNonNull(rejectionRepository, "rejectionRepository");
    this.services = new EnumMap<>(StoreBrand.class);
    for (StoreLookupService service : serviceSet) {
      services.put(service.getBrand(), service);
    }
  }

  /** Test convenience: no aisle-sign matching and no rejection gating. */
  public AisleLookupRepositoryImpl(
      ListItemRepository itemRepository,
      AisleCacheRepository cacheRepository,
      StoreRepository storeRepository,
      Clock clock,
      IdGenerator idGenerator,
      RateLimiter rateLimiter,
      StoreLookupSupport lookupSupport,
      Set<StoreLookupService> serviceSet) {
    this(
        itemRepository,
        cacheRepository,
        storeRepository,
        clock,
        idGenerator,
        rateLimiter,
        lookupSupport,
        serviceSet,
        null,
        null,
        null,
        NO_OP_REJECTIONS);
  }

  /** Test convenience: aisle-sign matching enabled, no rejection gating. */
  public AisleLookupRepositoryImpl(
      ListItemRepository itemRepository,
      AisleCacheRepository cacheRepository,
      StoreRepository storeRepository,
      Clock clock,
      IdGenerator idGenerator,
      RateLimiter rateLimiter,
      StoreLookupSupport lookupSupport,
      Set<StoreLookupService> serviceSet,
      AisleSignRepository aisleSignRepository,
      MatchItemToAisleSignUseCase aisleSignMatcher,
      Gson gson) {
    this(
        itemRepository,
        cacheRepository,
        storeRepository,
        clock,
        idGenerator,
        rateLimiter,
        lookupSupport,
        serviceSet,
        aisleSignRepository,
        aisleSignMatcher,
        gson,
        NO_OP_REJECTIONS);
  }

  private static final RejectedAisleResultRepository NO_OP_REJECTIONS =
      new RejectedAisleResultRepository() {
        @Override
        public List<RejectedAisleResult> findActiveByKey(
            String storeId, String normalizedQuery, long nowMillis) {
          return List.of();
        }

        @Override
        public void reject(RejectedAisleResult rejection) {}

        @Override
        public int deleteExpired(long nowMillis) {
          return 0;
        }

        @Override
        public void deleteByStore(String storeId) {}

        @Override
        public void softDeleteByStore(String storeId, long deletedAt) {}

        @Override
        public void restoreByStoreAndDeletedAt(String storeId, long deletedAt) {}

        @Override
        public void deleteAll() {}
      };

  @Override
  public ListItem applyCandidate(String itemId, StoreLookupResult.Found candidate) {
    ListItem item = itemRepository.getById(itemId);
    if (item == null) {
      throw new IllegalArgumentException("Item not found: " + itemId);
    }
    if (item.getLookupSource() == LookupSource.MANUAL) {
      // a manual value the user entered always wins over lookup candidates
      return item;
    }
    long now = clock.nowMillis();
    ItemLocation loc = ItemLocation.of(candidate.getAisle(), candidate.getBay());
    ListItem updated =
        ListItem.builderFrom(item)
            .aisle(loc.aisle())
            .bay(loc.bay())
            .matchedProductName(candidate.getProductName())
            .matchedProductUrl(candidate.getProductUrl())
            .matchConfidence(candidate.getConfidence())
            .lookupStatus(LookupStatus.FOUND)
            .lookupSource(candidate.getSource())
            .lookupError(null)
            .matchCandidatesJson(null)
            .updatedAt(now)
            .build();
    itemRepository.update(updated);
    return updated;
  }

  @Override
  public AisleLookupRepository.LookupOutcome lookupItem(String itemId, boolean forceRefresh) {
    return lookupItem(itemId, forceRefresh, false);
  }

  @Override
  public AisleLookupRepository.LookupOutcome lookupItem(
      String itemId, boolean forceRefresh, boolean foreground) {
    ListItem item = itemRepository.getById(itemId);
    if (item == null) {
      throw new IllegalArgumentException("Item not found: " + itemId);
    }
    if (item.getLookupSource() == LookupSource.MANUAL) {
      return LookupOutcome.unchanged(item, null);
    }

    long now = clock.nowMillis();
    Store store = storeRepository.getById(item.getStoreId());
    if (store == null || store.isDeleted()) {
      return unresolvedStoreOutcome(item, now);
    }
    String query = normalizeQuery(item);
    List<AisleSign> activeSigns = List.of();
    boolean hasSignCorpus = false;
    if (aisleSignRepository != null
        && aisleSignMatcher != null
        && aisleSignMatcher.isSignLookupEnabled()) {
      activeSigns = aisleSignRepository.getActiveByStore(store.getId());
      hasSignCorpus = !activeSigns.isEmpty();
      if (hasSignCorpus) {
        AisleSignMatch signMatch = matchSign(item.getDisplayName(), activeSigns, foreground);
        if (signMatch instanceof AisleSignMatch.Matched matched) {
          if (!isRejected(store.getId(), query, matched.aisle(), matched.bay(), null, now)) {
            LookupSource source =
                matched.aiGenerated() ? LookupSource.AISLE_SIGN_AI : LookupSource.AISLE_SIGN_RULE;
            ListItem updated = applySignMatch(item, matched, source, now);
            itemRepository.update(updated);
            putCache(
                store.getId(),
                query,
                matched.aisle(),
                matched.bay(),
                null,
                null,
                matched.confidence(),
                source,
                now);
            return LookupOutcome.unchanged(updated, null);
          }
          // rejected sign falls through; sign corpus below will mark not found/manual.
        }
      }
    }

    AisleCache cached = cacheRepository.find(store.getId(), query);
    if (cached != null && cacheMatchesBrand(cached, store)) {
      boolean manualCache = cached.getSource() == LookupSource.MANUAL;
      if (manualCache) {
        // Manual rows are authoritative until invalidation, TTL cleanup, or another manual write.
        ListItem updated = applyCacheHit(item, cached, cached.isExpired(now), now);
        itemRepository.update(updated);
        return cached.isExpired(now)
            ? LookupOutcome.fromStaleCache(updated, cached, foundFromCache(cached))
            : LookupOutcome.fromCache(updated, cached, foundFromCache(cached));
      }
      if (!forceRefresh) {
        if (isRejected(
            store.getId(),
            query,
            cached.getAisle(),
            cached.getBay(),
            cached.getMatchedProductName(),
            now)) {
          cacheRepository.deleteByStoreAndQuery(store.getId(), query);
        } else if (!cached.isExpired(now)) {
          ListItem updated = applyCacheHit(item, cached, false, now);
          itemRepository.update(updated);
          return LookupOutcome.fromCache(updated, cached, foundFromCache(cached));
        }
        // expired: try network, fall back to stale on offline error below.
      } else {
        // Force refresh: drop only rejected cache; stale/valid non-manual cache re-resolves.
        if (isRejected(
            store.getId(),
            query,
            cached.getAisle(),
            cached.getBay(),
            cached.getMatchedProductName(),
            now)) {
          cacheRepository.deleteByStoreAndQuery(store.getId(), query);
        }
      }
    }

    if (hasSignCorpus) {
      ListItem unresolved =
          ListItem.builderFrom(item)
              .aisle(null)
              .bay(null)
              .matchedProductName(null)
              .matchedProductUrl(null)
              .matchConfidence(null)
              .lookupStatus(LookupStatus.NOT_FOUND)
              .lookupSource(null)
              .lookupError("No confirmed aisle sign matched; enter an aisle manually.")
              .matchCandidatesJson(null)
              .updatedAt(clock.nowMillis())
              .build();
      itemRepository.update(unresolved);
      return LookupOutcome.unchanged(unresolved, new StoreLookupResult.NotFound("No sign match"));
    }

    if (lookupSupport.forBrand(store.getBrand()).mode == StoreLookupSupport.Mode.MANUAL_ONLY) {
      ListItem updated =
          updateItem(
              item,
              LookupStatus.PENDING,
              null,
              LookupErrorCode.MANUAL_AISLE_REQUIRED.store(null),
              null,
              null,
              null,
              null,
              null,
              now);
      itemRepository.update(updated);
      return LookupOutcome.unchanged(updated, null);
    }

    StoreLookupService service = services.get(store.getBrand());
    if (service == null) {
      ListItem updated =
          updateItem(
              item,
              LookupStatus.ERROR,
              item.getLookupSource(),
              LookupErrorCode.LOOKUP_NOT_AVAILABLE.store(null),
              null,
              null,
              null,
              null,
              null,
              now);
      itemRepository.update(updated);
      return LookupOutcome.unchanged(
          updated, new StoreLookupResult.Error(new AppError.LookupNotFound("No lookup service")));
    }

    markInProgress(item, now);
    long deadline = now + ITEM_DEADLINE_MILLIS;
    StoreLookupResult result = performNetworkLookup(service, store, item, query, deadline);
    return applyNetworkResult(itemId, store, query, result);
  }

  @Override
  public boolean matchAisleSign(String itemId, boolean foreground) {
    if (!foreground || aisleSignRepository == null || aisleSignMatcher == null) {
      return false;
    }
    ListItem item = itemRepository.getById(itemId);
    if (item == null || item.getLookupSource() == LookupSource.MANUAL) {
      return false;
    }
    Store store = storeRepository.getById(item.getStoreId());
    if (store == null || store.isDeleted() || !aisleSignMatcher.isSignLookupEnabled()) {
      return false;
    }
    List<AisleSign> activeSigns = aisleSignRepository.getActiveByStore(store.getId());
    if (activeSigns.isEmpty()) {
      return false;
    }
    AisleSignMatch match = matchSign(item.getDisplayName(), activeSigns, true);
    if (!(match instanceof AisleSignMatch.Matched matched)) {
      return false;
    }
    String query = normalizeQuery(item);
    long now = clock.nowMillis();
    if (isRejected(store.getId(), query, matched.aisle(), matched.bay(), null, now)) {
      return false;
    }
    LookupSource source =
        matched.aiGenerated() ? LookupSource.AISLE_SIGN_AI : LookupSource.AISLE_SIGN_RULE;
    itemRepository.update(applySignMatch(item, matched, source, now));
    putCache(
        store.getId(),
        query,
        matched.aisle(),
        matched.bay(),
        null,
        null,
        matched.confidence(),
        source,
        now);
    return true;
  }

  @Override
  public void cancelAisleSignMatching() {
    if (aisleSignMatcher != null) {
      aisleSignMatcher.cancel();
    }
  }

  private boolean cacheMatchesBrand(AisleCache cached, Store store) {
    Store cachedStore = storeRepository.getById(cached.getStoreId());
    if (cachedStore == null || cachedStore.getBrand() != store.getBrand()) {
      return false;
    }
    // A cache entry records the brand that produced it; never let another brand reuse it.
    StoreBrand sourceBrand = CACHE_SOURCE_BRANDS.get(cached.getSource());
    return sourceBrand == null || sourceBrand == store.getBrand();
  }

  private AisleLookupRepository.LookupOutcome applyNetworkResult(
      String itemId, Store store, String query, StoreLookupResult result) {
    long now = clock.nowMillis();
    ListItem item = itemRepository.getById(itemId);
    if (item == null || item.getLookupSource() == LookupSource.MANUAL) {
      return LookupOutcome.unchanged(item, result);
    }

    if (result instanceof StoreLookupResult.Found found) {
      if (isRejected(
          store.getId(), query, found.getAisle(), found.getBay(), found.getProductName(), now)) {
        return rejectOrNoMatch(item, store, query, now, result);
      }
      AisleCache cache = putCache(store.getId(), query, found, now);
      ListItem updated = applyFound(item, found, now);
      itemRepository.update(updated);
      return LookupOutcome.fromNetwork(updated, cache, result);
    }

    if (result instanceof StoreLookupResult.Multiple multiple) {
      ListItem updated =
          ListItem.builderFrom(item)
              .lookupStatus(LookupStatus.NEEDS_REVIEW)
              .lookupSource(null)
              .lookupError(LookupErrorCode.MULTIPLE_MATCHES.store(null))
              .matchCandidatesJson(LookupCandidatesCodec.encode(multiple.getCandidates()))
              .updatedAt(now)
              .build();
      itemRepository.update(updated);
      return LookupOutcome.unchanged(updated, result);
    }

    if (result instanceof StoreLookupResult.NotFound notFound) {
      ListItem updated =
          updateItem(
              item,
              LookupStatus.NOT_FOUND,
              null,
              LookupErrorCode.NOT_FOUND.store(safeMessage(notFound.getReason(), null)),
              null,
              null,
              null,
              null,
              null,
              now);
      itemRepository.update(updated);
      return LookupOutcome.unchanged(updated, result);
    }

    if (result instanceof StoreLookupResult.Blocked blocked) {
      String msg = LookupErrorCode.BLOCKED.store(safeMessage(blocked.getReason(), null));
      ListItem updated =
          updateItem(item, LookupStatus.ERROR, null, msg, null, null, null, null, null, now);
      itemRepository.update(updated);
      return LookupOutcome.blocked(updated, result);
    }

    if (result instanceof StoreLookupResult.Error err) {
      AisleCache stale = cacheRepository.find(store.getId(), query);
      boolean staleUsable =
          stale != null
              && stale.isExpired(now)
              && !isRejected(
                  store.getId(),
                  query,
                  stale.getAisle(),
                  stale.getBay(),
                  stale.getMatchedProductName(),
                  now)
              && isOfflineError(err.getError());
      if (staleUsable) {
        ListItem updated = applyCacheHit(item, stale, true, now);
        itemRepository.update(updated);
        return LookupOutcome.fromStaleCache(updated, stale, result);
      }
      ListItem updated =
          updateItem(
              item,
              LookupStatus.ERROR,
              null,
              messageForError(err.getError()),
              null,
              null,
              null,
              null,
              null,
              now);
      itemRepository.update(updated);
      return LookupOutcome.unchanged(updated, result);
    }

    ListItem updated =
        updateItem(
            item, LookupStatus.ERROR, null, "Lookup failed.", null, null, null, null, null, now);
    itemRepository.update(updated);
    return LookupOutcome.unchanged(updated, result);
  }

  private AisleLookupRepository.LookupOutcome unresolvedStoreOutcome(ListItem item, long now) {
    ListItem updated =
        updateItem(
            item,
            LookupStatus.ERROR,
            item.getLookupSource(),
            LookupErrorCode.STORE_GONE.store(null),
            null,
            null,
            null,
            null,
            null,
            now);
    itemRepository.update(updated);
    return LookupOutcome.unchanged(
        updated, new StoreLookupResult.Error(new AppError.LookupNotFound("Unknown store")));
  }

  private AisleSignMatch matchSign(String itemText, List<AisleSign> signs, boolean foreground) {
    try {
      return aisleSignMatcher
          .match(itemText, signs, foreground)
          .get(ITEM_DEADLINE_MILLIS, TimeUnit.MILLISECONDS);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      return new AisleSignMatch.Unavailable();
    } catch (ExecutionException | TimeoutException | RuntimeException exception) {
      return new AisleSignMatch.Unavailable();
    }
  }

  private ListItem applySignMatch(
      ListItem item, AisleSignMatch.Matched matched, LookupSource source, long now) {
    String provenance =
        gson == null
            ? null
            : gson.toJson(
                List.of(
                    Map.of(
                        "signId", matched.signId(),
                        "confidence", matched.confidence(),
                        "aisle", matched.aisle())));
    return ListItem.builderFrom(item)
        .aisle(matched.aisle())
        .bay(matched.bay())
        .matchedProductName(null)
        .matchedProductUrl(null)
        .matchConfidence(matched.confidence())
        .lookupStatus(LookupStatus.FOUND)
        .lookupSource(source)
        .lookupError(null)
        .matchCandidatesJson(provenance)
        .updatedAt(now)
        .build();
  }

  private StoreLookupResult performNetworkLookup(
      StoreLookupService service, Store store, ListItem item, String primaryQuery, long deadline) {
    List<String> queries = LookupQueryNormalizer.alternates(item.getDisplayName());
    if (queries.isEmpty()) {
      queries = List.of(primaryQuery);
    }
    StoreLookupResult last = new StoreLookupResult.NotFound("No query");
    for (int i = 0; i < queries.size(); i++) {
      if (clock.nowMillis() >= deadline) {
        return new StoreLookupResult.Error(
            new AppError.NetworkUnavailable("Lookup exceeded the per-item time limit."));
      }
      String q = queries.get(i);
      last = lookupWithRetries(service, store, item, q, deadline);
      if (last instanceof StoreLookupResult.Found
          || last instanceof StoreLookupResult.Multiple
          || last instanceof StoreLookupResult.Blocked) {
        return last;
      }
      // Alternate queries only after no result.
      if (!(last instanceof StoreLookupResult.NotFound)) {
        return last;
      }
    }
    return last;
  }

  private StoreLookupResult lookupWithRetries(
      StoreLookupService service, Store store, ListItem item, String query, long deadline) {
    StoreLookupResult last = null;
    for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
      if (clock.nowMillis() >= deadline) {
        return new StoreLookupResult.Error(
            new AppError.NetworkUnavailable("Lookup exceeded the per-item time limit."));
      }
      try {
        rateLimiter.acquire(store.getBrand());
        StoreLookupRequest request =
            new StoreLookupRequest(item.getRawText(), item.getDisplayName(), query, store);
        long waitMs = Math.max(1L, deadline - clock.nowMillis());
        last = service.lookup(request).get(waitMs, TimeUnit.MILLISECONDS);
      } catch (ExecutionException e) {
        last = new StoreLookupResult.Error(new AppError.NetworkUnavailable("Lookup failed"));
      } catch (TimeoutException e) {
        last = new StoreLookupResult.Error(new AppError.NetworkUnavailable("Lookup timed out."));
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return new StoreLookupResult.Error(new AppError.UnknownError("Lookup interrupted."));
      } catch (RuntimeException e) {
        last = new StoreLookupResult.Error(new AppError.UnknownError("Lookup failed"));
      }

      if (last instanceof StoreLookupResult.Blocked) {
        return last; // do not retry blocked
      }
      if (last instanceof StoreLookupResult.Error err && isTransient(err.getError())) {
        if (attempt < MAX_ATTEMPTS - 1) {
          sleepBackoff(attempt);
          continue;
        }
        return last;
      }
      return last == null
          ? new StoreLookupResult.Error(new AppError.UnknownError("No result"))
          : last;
    }
    return last == null
        ? new StoreLookupResult.Error(new AppError.UnknownError("No result"))
        : last;
  }

  private void sleepBackoff(int attempt) {
    long delay = INITIAL_BACKOFF_MS * (1L << attempt);
    try {
      Thread.sleep(delay);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private boolean isTransient(AppError error) {
    return error instanceof AppError.NetworkUnavailable || error instanceof AppError.RateLimited;
  }

  private boolean isOfflineError(AppError error) {
    return error instanceof AppError.NetworkUnavailable;
  }

  private void markInProgress(ListItem item, long now) {
    ListItem updated =
        ListItem.builderFrom(item)
            .lookupStatus(LookupStatus.IN_PROGRESS)
            .lookupError(null)
            .updatedAt(now)
            .build();
    itemRepository.update(updated);
  }

  private ListItem applyCacheHit(ListItem item, AisleCache cache, boolean stale, long now) {
    boolean lowConfidence = cache.getConfidence() != null && cache.getConfidence() < 0.6f;
    LookupStatus status = lowConfidence ? LookupStatus.NEEDS_REVIEW : LookupStatus.FOUND;
    String error =
        lowConfidence
            ? LookupErrorCode.LOW_CONFIDENCE.store(null)
            : stale ? LookupErrorCode.STALE_CACHE.store(null) : null;
    LookupSource source =
        cache.getSource() == LookupSource.MANUAL ? LookupSource.MANUAL : LookupSource.CACHE;
    return ListItem.builderFrom(item)
        .aisle(cache.getAisle())
        .matchCandidatesJson(null)
        .bay(cache.getBay())
        .matchedProductName(cache.getMatchedProductName())
        .matchedProductUrl(cache.getMatchedProductUrl())
        .matchConfidence(cache.getConfidence())
        .lookupStatus(status)
        .lookupSource(source)
        .lookupError(error)
        .updatedAt(now)
        .build();
  }

  private ListItem applyFound(ListItem item, StoreLookupResult.Found found, long now) {
    boolean lowConfidence = found.getConfidence() != null && found.getConfidence() < 0.6f;
    LookupStatus status = lowConfidence ? LookupStatus.NEEDS_REVIEW : LookupStatus.FOUND;
    String error = lowConfidence ? LookupErrorCode.LOW_CONFIDENCE.store(null) : null;
    ItemLocation loc = ItemLocation.of(found.getAisle(), found.getBay());
    return ListItem.builderFrom(item)
        .aisle(loc.aisle())
        .bay(loc.bay())
        .matchCandidatesJson(null)
        .matchedProductName(found.getProductName())
        .matchedProductUrl(found.getProductUrl())
        .matchConfidence(found.getConfidence())
        .lookupStatus(status)
        .lookupSource(found.getSource())
        .lookupError(error)
        .updatedAt(now)
        .build();
  }

  private ListItem updateItem(
      ListItem item,
      LookupStatus status,
      LookupSource source,
      String error,
      String aisle,
      String bay,
      String matchedName,
      String matchedUrl,
      Float confidence,
      long now) {
    // Preserve previously known aisle/match values on failure outcomes; only replace them
    // when the caller provides a value (a successful lookup or explicit clear).
    ListItem.Builder builder = ListItem.builderFrom(item);
    if (aisle != null) {
      builder.aisle(aisle);
    }
    if (bay != null) {
      builder.bay(bay);
    }
    if (matchedName != null) {
      builder.matchedProductName(matchedName);
    }
    if (matchedUrl != null) {
      builder.matchedProductUrl(matchedUrl);
    }
    if (confidence != null) {
      builder.matchConfidence(confidence);
    }
    return builder
        .lookupStatus(status)
        .lookupSource(source)
        .lookupError(error)
        .matchCandidatesJson(null)
        .updatedAt(now)
        .build();
  }

  private AisleCache putCache(
      String storeId, String query, StoreLookupResult.Found found, long now) {
    return putCache(
        storeId,
        query,
        found.getAisle(),
        found.getBay(),
        found.getProductName(),
        found.getProductUrl(),
        found.getConfidence(),
        found.getSource() == null ? LookupSource.CACHE : found.getSource(),
        now);
  }

  private AisleCache putCache(
      String storeId,
      String query,
      String aisle,
      String bay,
      String productName,
      String productUrl,
      Float confidence,
      LookupSource source,
      long now) {
    AisleCache existing = cacheRepository.find(storeId, query);
    // Manual rows are authoritative; automatic/sign must not overwrite them.
    if (existing != null && existing.getSource() == LookupSource.MANUAL) {
      return existing;
    }
    String id = existing != null ? existing.getId() : idGenerator.newId();
    AisleCache row =
        new AisleCache(
            id,
            storeId,
            query,
            aisle,
            bay,
            productName,
            productUrl,
            confidence,
            source == null ? LookupSource.CACHE : source,
            now,
            AisleCache.expiresAt(now));
    cacheRepository.put(row);
    return row;
  }

  private StoreLookupResult foundFromCache(AisleCache cache) {
    return new StoreLookupResult.Found(
        cache.getAisle(),
        cache.getBay(),
        cache.getMatchedProductName(),
        cache.getMatchedProductUrl(),
        cache.getConfidence(),
        LookupSource.CACHE);
  }

  private boolean isRejected(
      String storeId, String query, String aisle, String bay, String productName, long now) {
    String fp = AisleResultFingerprint.of(storeId, query, aisle, bay, productName);
    for (RejectedAisleResult r : rejectionRepository.findActiveByKey(storeId, query, now)) {
      if (fp.equals(r.getFingerprint())) {
        return true;
      }
    }
    return false;
  }

  private LookupOutcome rejectOrNoMatch(
      ListItem item, Store store, String query, long now, StoreLookupResult fallback) {
    // Spec: becomes NEEDS_REVIEW with manual entry available, or keeps existing NOT_FOUND when no
    // candidates.
    boolean hadCandidates =
        item.getMatchCandidatesJson() != null && !item.getMatchCandidatesJson().trim().isEmpty();
    LookupStatus finalStatus = hadCandidates ? LookupStatus.NEEDS_REVIEW : LookupStatus.NOT_FOUND;
    if (fallback instanceof StoreLookupResult.Multiple) {
      finalStatus = LookupStatus.NEEDS_REVIEW;
    }
    String error =
        finalStatus == LookupStatus.NOT_FOUND
            ? LookupErrorCode.NOT_FOUND.store(
                "No aisle found. A reported aisle was marked incorrect.")
            : LookupErrorCode.LOW_CONFIDENCE.store(
                "Reported aisle was marked incorrect. Enter aisle manually.");
    cacheRepository.deleteByStoreAndQuery(store.getId(), query);
    ListItem updated =
        ListItem.builderFrom(item)
            .aisle(null)
            .bay(null)
            .matchedProductName(null)
            .matchedProductUrl(null)
            .matchConfidence(null)
            .lookupStatus(finalStatus)
            .lookupSource(null)
            .lookupError(error)
            .matchCandidatesJson(
                finalStatus == LookupStatus.NEEDS_REVIEW ? item.getMatchCandidatesJson() : null)
            .updatedAt(now)
            .build();
    itemRepository.update(updated);
    return LookupOutcome.unchanged(updated, fallback);
  }

  private String normalizeQuery(ListItem item) {
    return LookupAisleQuery.normalize(item);
  }

  private static String safeMessage(String value, String fallback) {
    if (value == null || value.trim().isEmpty()) {
      return fallback;
    }
    return value.trim();
  }

  private static String messageForError(AppError error) {
    if (error instanceof AppError.NetworkUnavailable) {
      return LookupErrorCode.NETWORK_UNAVAILABLE.store(null);
    }
    if (error instanceof AppError.RateLimited) {
      return LookupErrorCode.RATE_LIMITED.store(null);
    }
    if (error instanceof AppError.AccessBlocked) {
      return LookupErrorCode.BLOCKED.store(null);
    }
    if (error instanceof AppError.ParserFailed) {
      return LookupErrorCode.PARSER_FAILED.store(null);
    }
    if (error instanceof AppError.LookupNotFound n) {
      return safeMessage(n.message(), "No aisle found for this item.");
    }
    if (error instanceof AppError.UnknownError u) {
      return safeMessage(u.message(), "Lookup failed.");
    }
    return "Lookup failed.";
  }
}
