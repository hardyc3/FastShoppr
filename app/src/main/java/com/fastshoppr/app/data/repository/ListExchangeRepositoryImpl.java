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

import com.fastshoppr.app.data.local.FastShopprDatabase;
import com.fastshoppr.app.data.local.dao.AisleCacheDao;
import com.fastshoppr.app.data.local.dao.AisleSignDao;
import com.fastshoppr.app.data.local.dao.ListItemDao;
import com.fastshoppr.app.data.local.dao.ShoppingListDao;
import com.fastshoppr.app.data.local.dao.StoreDao;
import com.fastshoppr.app.data.local.entity.AisleCacheEntity;
import com.fastshoppr.app.data.local.entity.AisleSignEntity;
import com.fastshoppr.app.data.local.entity.ListItemEntity;
import com.fastshoppr.app.data.local.entity.ShoppingListEntity;
import com.fastshoppr.app.data.local.entity.StoreEntity;
import com.fastshoppr.app.data.repository.mappers.ListItemMapper;
import com.fastshoppr.app.data.repository.mappers.ShoppingListMapper;
import com.fastshoppr.app.domain.id.IdGenerator;
import com.fastshoppr.app.domain.model.ExportAisleSign;
import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ExportListItem;
import com.fastshoppr.app.domain.model.ExportManualCache;
import com.fastshoppr.app.domain.model.ExportStore;
import com.fastshoppr.app.domain.model.ImportPlan;
import com.fastshoppr.app.domain.model.ImportResult;
import com.fastshoppr.app.domain.model.ItemSource;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.ListExchangeRepository;
import com.fastshoppr.app.domain.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public final class ListExchangeRepositoryImpl implements ListExchangeRepository {

  private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;
  private static final String KEY_SEPARATOR = "\u001f";

  private final FastShopprDatabase database;
  private final ShoppingListDao listDao;
  private final ListItemDao itemDao;
  private final StoreDao storeDao;
  private final AisleSignDao aisleSignDao;
  private final AisleCacheDao aisleCacheDao;
  private final Clock clock;
  private final IdGenerator idGenerator;
  private final AisleExchangeMerger aisleExchangeMerger;

  @Inject
  public ListExchangeRepositoryImpl(
      FastShopprDatabase database,
      ShoppingListDao listDao,
      ListItemDao itemDao,
      StoreDao storeDao,
      Clock clock,
      IdGenerator idGenerator) {
    this.database = database;
    this.listDao = listDao;
    this.itemDao = itemDao;
    this.storeDao = storeDao;
    this.aisleSignDao = database.aisleSignDao();
    this.aisleCacheDao = database.aisleCacheDao();
    this.clock = clock;
    this.idGenerator = idGenerator;
    this.aisleExchangeMerger =
        new AisleExchangeMerger(aisleSignDao, aisleCacheDao, clock, idGenerator);
  }

  @Override
  public ExportDay loadDay(LocalDate day, boolean includeStoreData) {
    String date = day.format(DATE_FORMAT);
    List<ShoppingListEntity> lists = listDao.getNonDeletedByDate(date);
    List<String> listIds = new ArrayList<>();
    for (ShoppingListEntity list : lists) {
      listIds.add(list.id);
    }
    Map<String, List<ExportListItem>> itemsByStore = new LinkedHashMap<>();
    List<ListItemEntity> entities = listIds.isEmpty() ? List.of() : itemDao.getByListIds(listIds);
    for (ListItemEntity entity : entities) {
      ListItem item = ListItemMapper.toDomain(entity);
      itemsByStore
          .computeIfAbsent(item.getStoreId(), ignored -> new ArrayList<>())
          .add(ExportListItem.from(item));
    }
    List<String> storeIds = new ArrayList<>(itemsByStore.keySet());
    storeIds.sort(Comparator.naturalOrder());

    Map<String, StoreEntity> storesById = new HashMap<>();
    if (!storeIds.isEmpty()) {
      for (StoreEntity store : storeDao.getByIds(storeIds)) {
        storesById.put(store.id, store);
      }
    }
    Map<String, List<ExportAisleSign>> signsByStore = new HashMap<>();
    Map<String, List<ExportManualCache>> manualByStore = new HashMap<>();
    if (includeStoreData && !storeIds.isEmpty()) {
      for (AisleSignEntity sign : aisleSignDao.getActiveByStoreIds(storeIds)) {
        signsByStore
            .computeIfAbsent(sign.storeId, ignored -> new ArrayList<>())
            .add(
                new ExportAisleSign(
                    sign.aisle,
                    sign.bay,
                    sign.rawOcrText,
                    sign.normalizedTokensJson,
                    sign.confidence));
      }
      for (AisleCacheEntity row :
          aisleCacheDao.getByStoreIdsAndSource(storeIds, LookupSource.MANUAL)) {
        manualByStore
            .computeIfAbsent(row.storeId, ignored -> new ArrayList<>())
            .add(
                new ExportManualCache(
                    row.normalizedQuery,
                    row.aisle,
                    row.bay,
                    row.matchedProductName,
                    row.matchedProductUrl,
                    row.confidence));
      }
    }

    List<ExportDay.Store> stores = new ArrayList<>();
    for (String storeId : storeIds) {
      StoreEntity store = storesById.get(storeId);
      ExportStore descriptor = store == null ? null : ExportStore.from(toDomainStore(store));
      List<ExportAisleSign> signs =
          includeStoreData ? signsByStore.getOrDefault(storeId, List.of()) : null;
      List<ExportManualCache> manual =
          includeStoreData ? manualByStore.getOrDefault(storeId, List.of()) : null;
      stores.add(new ExportDay.Store(itemsByStore.get(storeId), descriptor, signs, manual));
    }
    return ExportDay.of(day, stores);
  }

  @Override
  public ImportPlan planImport(
      ExportDay incoming, LocalDate targetDate, Set<String> selectedStoreIds) {
    Set<String> selected = selectedStoreIds == null ? Set.of() : new HashSet<>(selectedStoreIds);
    List<StoreEntity> activeStores = storeDao.getActive();
    Map<String, String> activeStoreNames = new HashMap<>();
    for (StoreEntity store : activeStores) {
      activeStoreNames.put(store.id, store.name);
    }
    Map<String, StoreResolution> resolutions = resolveStores(incoming, activeStores);
    Set<String> localKeys = localKeysFor(targetDate);
    UnionEvaluation evaluation = evaluateUnion(incoming, localKeys, resolutions, selected);
    List<ImportPlan.StoreGroup> groups = new ArrayList<>();
    for (StoreOutcome outcome : evaluation.outcomes()) {
      String name = outcome.displayName();
      if (name == null && outcome.localStoreId() != null) {
        name = activeStoreNames.get(outcome.localStoreId());
      }
      groups.add(
          new ImportPlan.StoreGroup(
              outcome.sourceStoreId(),
              name,
              outcome.previews(),
              outcome.available(),
              selected.contains(outcome.sourceStoreId()) && outcome.available(),
              outcome.newStore(),
              outcome.signCount(),
              outcome.manualCacheCount()));
    }
    return new ImportPlan(
        incoming.sourceDate(),
        targetDate,
        groups,
        evaluation.incomingCount(),
        evaluation.conflictCount(),
        evaluation.incomingCount() - evaluation.conflictCount(),
        evaluation.skippedStoreCount());
  }

  @Override
  public ImportResult commitImport(
      ExportDay incoming,
      LocalDate targetDate,
      String defaultListName,
      Set<String> selectedStoreIds) {
    return database.runInTransaction(
        () -> commitInTransaction(incoming, targetDate, defaultListName, selectedStoreIds));
  }

  private ImportResult commitInTransaction(
      ExportDay incoming,
      LocalDate targetDate,
      String defaultListName,
      Set<String> selectedStoreIds) {
    Set<String> selected = selectedStoreIds == null ? Set.of() : new HashSet<>(selectedStoreIds);
    List<StoreEntity> activeStores = storeDao.getActive();
    Map<String, StoreResolution> resolutions = resolveStores(incoming, activeStores);
    Set<String> localKeys = localKeysFor(targetDate);
    UnionEvaluation evaluation = evaluateUnion(incoming, localKeys, resolutions, selected);

    Map<String, String> resolvedStoreIds = new HashMap<>();
    for (StoreOutcome outcome : evaluation.outcomes()) {
      if (!outcome.selected() || !outcome.available()) {
        continue;
      }
      String localStoreId = outcome.localStoreId();
      if (localStoreId == null) {
        localStoreId = createCustomStore(outcome.storePayload());
      } else if (outcome.undeleteStore()) {
        storeDao.restoreDeletedIfPresent(localStoreId, clock.nowMillis());
      }
      resolvedStoreIds.put(outcome.sourceStoreId(), localStoreId);
    }

    int additionCount = 0;
    for (StoreOutcome outcome : evaluation.outcomes()) {
      if (outcome.selected() && outcome.available()) {
        additionCount += outcome.additions().size();
      }
    }
    int signsAdded = 0;
    int signsKept = 0;
    int cacheAdded = 0;
    int cacheKept = 0;
    long now = clock.nowMillis();
    boolean listCreated = false;

    if (additionCount > 0) {
      String date = targetDate.format(DATE_FORMAT);
      ShoppingListEntity list = listDao.findActiveByDate(date);
      listCreated = list == null;
      if (listCreated) {
        ShoppingList draft =
            new ShoppingList(
                idGenerator.newId(),
                defaultListName,
                targetDate,
                null,
                false,
                false,
                null,
                now,
                now);
        list = ShoppingListMapper.toEntity(draft);
        listDao.insert(list);
      }
      String listId = list.id;
      Map<String, Integer> nextPositions = new HashMap<>();
      List<com.fastshoppr.app.data.local.entity.ListItemEntity> toInsert = new ArrayList<>();
      for (StoreOutcome outcome : evaluation.outcomes()) {
        if (!outcome.selected() || !outcome.available()) {
          continue;
        }
        String localStoreId = resolvedStoreIds.get(outcome.sourceStoreId());
        if (localStoreId == null) {
          continue;
        }
        for (ExportListItem incomingItem : outcome.additions()) {
          int sortPosition =
              nextPositions.computeIfAbsent(
                  localStoreId,
                  storeId -> {
                    Integer max = itemDao.getMaxSortPosition(listId, storeId);
                    return max == null ? 0 : max + 1;
                  });
          nextPositions.put(localStoreId, sortPosition + 1);
          toInsert.add(
              ListItemMapper.toEntity(
                  buildItem(listId, localStoreId, incomingItem, targetDate, sortPosition, now)));
        }
      }
      if (!toInsert.isEmpty()) {
        itemDao.insertAll(toInsert);
      }
    }

    for (StoreOutcome outcome : evaluation.outcomes()) {
      if (!outcome.selected() || !outcome.available()) {
        continue;
      }
      String localStoreId = resolvedStoreIds.get(outcome.sourceStoreId());
      if (localStoreId == null) {
        continue;
      }
      AisleExchangeMerger.MergeCount signMerge =
          aisleExchangeMerger.mergeSigns(localStoreId, outcome.signs());
      signsAdded += signMerge.added();
      signsKept += signMerge.kept();
      AisleExchangeMerger.MergeCount cacheMerge =
          aisleExchangeMerger.mergeManualCache(localStoreId, outcome.manualCache());
      cacheAdded += cacheMerge.added();
      cacheKept += cacheMerge.kept();
    }

    return new ImportResult(
        additionCount,
        evaluation.conflictCount(),
        listCreated,
        evaluation.skippedStoreCount(),
        signsAdded,
        signsKept,
        cacheAdded,
        cacheKept);
  }

  private Map<String, StoreResolution> resolveStores(
      ExportDay incoming, List<StoreEntity> activeStores) {
    Map<StoreBrand, StoreEntity> byBrand = new HashMap<>();
    List<StoreEntity> activeCustom = new ArrayList<>();
    for (StoreEntity store : activeStores) {
      if (!store.isCustom && store.brand != null) {
        byBrand.putIfAbsent(store.brand, store);
      }
      if (store.isCustom) {
        activeCustom.add(store);
      }
    }
    activeCustom.sort(Comparator.comparing(s -> s.id));
    List<StoreEntity> deletedCustom = null;

    Map<String, StoreResolution> out = new LinkedHashMap<>();
    List<ExportDay.Store> groups = sortedStores(incoming);
    for (int i = 0; i < groups.size(); i++) {
      String key = String.valueOf(i);
      ExportStore descriptor = groups.get(i).store;
      if (descriptor == null) {
        out.put(key, StoreResolution.unavailable());
        continue;
      }
      StoreBrand brand;
      try {
        brand = StoreBrand.valueOf(descriptor.brand);
      } catch (RuntimeException error) {
        out.put(key, StoreResolution.unavailable());
        continue;
      }
      if (brand == StoreBrand.WALMART || brand == StoreBrand.SMITHS) {
        StoreEntity local = byBrand.get(brand);
        if (local != null) {
          out.put(key, StoreResolution.available(local.id, local.name, false));
        } else {
          out.put(key, StoreResolution.unavailable());
        }
        continue;
      }
      String incomingName = descriptor.name == null ? "" : descriptor.name.trim();
      StoreEntity match = null;
      for (StoreEntity candidate : activeCustom) {
        if (candidate.name != null && candidate.name.trim().equals(incomingName)) {
          match = candidate;
          break;
        }
      }
      if (match != null) {
        out.put(key, StoreResolution.available(match.id, match.name, false));
        continue;
      }
      if (deletedCustom == null) {
        deletedCustom = storeDao.getDeletedCustom();
        deletedCustom.sort(Comparator.comparing(s -> s.id));
      }
      StoreEntity deletedMatch = null;
      for (StoreEntity candidate : deletedCustom) {
        if (candidate.name != null && candidate.name.trim().equals(incomingName)) {
          deletedMatch = candidate;
          break;
        }
      }
      if (deletedMatch != null) {
        out.put(key, StoreResolution.undelete(deletedMatch.id, deletedMatch.name));
      } else {
        out.put(key, StoreResolution.createNew(incomingName));
      }
    }
    return out;
  }

  private Set<String> localKeysFor(LocalDate date) {
    String formatted = date.format(DATE_FORMAT);
    List<ShoppingListEntity> lists = listDao.getNonDeletedByDate(formatted);
    if (lists.isEmpty()) {
      return new HashSet<>();
    }
    List<String> listIds = new ArrayList<>(lists.size());
    for (ShoppingListEntity list : lists) {
      listIds.add(list.id);
    }
    Set<String> keys = new HashSet<>();
    for (ListItemEntity item : itemDao.getByListIds(listIds)) {
      keys.add(key(item.storeId, item.rawText));
    }
    return keys;
  }

  private UnionEvaluation evaluateUnion(
      ExportDay incoming,
      Set<String> localKeys,
      Map<String, StoreResolution> resolutions,
      Set<String> selected) {
    Set<String> seen = new HashSet<>(localKeys);
    List<StoreOutcome> outcomes = new ArrayList<>();
    int incomingCount = 0;
    int conflictCount = 0;
    int skippedStoreCount = 0;
    List<ExportDay.Store> groups = sortedStores(incoming);
    for (int i = 0; i < groups.size(); i++) {
      ExportDay.Store store = groups.get(i);
      String storeKey = String.valueOf(i);
      StoreResolution resolution = resolutions.get(storeKey);
      boolean available = resolution != null && resolution.available;
      boolean isSelected = selected.contains(storeKey) && available;
      if (!available) {
        skippedStoreCount++;
      }
      List<ImportPlan.ItemPreview> previews = new ArrayList<>();
      List<ExportListItem> additions = new ArrayList<>();
      String localStoreId = available ? resolution.localStoreId : null;
      String conflictStoreId = localStoreId != null ? localStoreId : storeKey;
      for (ExportListItem item : store.items) {
        if (isSelected) {
          incomingCount++;
          boolean conflict = !seen.add(key(conflictStoreId, item.rawText));
          if (conflict) {
            conflictCount++;
          } else {
            additions.add(item);
          }
          previews.add(
              new ImportPlan.ItemPreview(
                  item.rawText, item.displayName, item.aisle, item.bay, conflict, false));
        } else {
          previews.add(
              new ImportPlan.ItemPreview(
                  item.rawText, item.displayName, item.aisle, item.bay, false, true));
        }
      }
      int signCount = store.signs == null ? 0 : store.signs.size();
      int manualCount = store.manualCache == null ? 0 : store.manualCache.size();
      outcomes.add(
          new StoreOutcome(
              storeKey,
              localStoreId,
              displayName(store, resolution),
              previews,
              additions,
              available,
              isSelected,
              resolution != null && resolution.createNew,
              resolution != null && resolution.undelete,
              signCount,
              manualCount,
              store.store,
              store.signs == null ? List.of() : store.signs,
              store.manualCache == null ? List.of() : store.manualCache));
    }
    return new UnionEvaluation(outcomes, incomingCount, conflictCount, skippedStoreCount);
  }

  private static String displayName(ExportDay.Store store, StoreResolution resolution) {
    if (resolution != null && resolution.displayName != null && !resolution.displayName.isBlank()) {
      return resolution.displayName;
    }
    if (store.store != null && store.store.name != null && !store.store.name.isBlank()) {
      return store.store.name;
    }
    return "Store";
  }

  private String createCustomStore(ExportStore descriptor) {
    long now = clock.nowMillis();
    String id = idGenerator.newId();
    String name =
        descriptor != null && descriptor.name != null ? descriptor.name.trim() : "Imported store";
    StoreBrand brand = StoreBrand.CUSTOM;
    if (descriptor != null && descriptor.brand != null) {
      try {
        StoreBrand parsed = StoreBrand.valueOf(descriptor.brand);
        if (parsed == StoreBrand.CUSTOM) {
          brand = StoreBrand.CUSTOM;
        }
      } catch (RuntimeException ignored) {
        // keep CUSTOM
      }
    }
    StoreEntity entity =
        new StoreEntity(
            id,
            brand,
            name,
            descriptor == null ? null : descriptor.addressLine,
            descriptor == null ? null : descriptor.city,
            descriptor == null ? null : descriptor.state,
            descriptor == null ? null : descriptor.postalCode,
            null,
            null,
            true,
            false,
            false,
            null,
            now,
            now);
    storeDao.upsert(entity);
    return id;
  }

  private ListItem buildItem(
      String listId,
      String storeId,
      ExportListItem incoming,
      LocalDate targetDate,
      int sortPosition,
      long now) {
    boolean hasLocation = incoming.aisle != null && !incoming.aisle.trim().isEmpty();
    LookupStatus lookupStatus = hasLocation ? LookupStatus.FOUND : LookupStatus.PENDING;
    LookupSource lookupSource = hasLocation ? LookupSource.MANUAL : null;
    return ListItem.builder()
        .id(idGenerator.newId())
        .listId(listId)
        .storeId(storeId)
        .rawText(incoming.rawText)
        .displayName(incoming.displayName)
        .normalizedText(incoming.normalizedText)
        .quantity(incoming.quantity)
        .targetDate(targetDate)
        .aisle(incoming.aisle)
        .bay(incoming.bay)
        .matchedProductName(incoming.matchedProductName)
        .lookupStatus(lookupStatus)
        .lookupSource(lookupSource)
        .source(ItemSource.TYPED)
        .isChecked(false)
        .sortPosition(sortPosition)
        .deletedAt(null)
        .createdAt(now)
        .updatedAt(now)
        .build();
  }

  private static List<ExportDay.Store> sortedStores(ExportDay incoming) {
    return new ArrayList<>(incoming.stores);
  }

  private static String key(String storeId, String rawText) {
    return storeId + KEY_SEPARATOR + rawText;
  }

  private static com.fastshoppr.app.domain.model.Store toDomainStore(StoreEntity entity) {
    return new com.fastshoppr.app.domain.model.Store(
        entity.id,
        entity.brand,
        entity.name,
        entity.addressLine,
        entity.city,
        entity.state,
        entity.postalCode,
        entity.latitude,
        entity.longitude,
        entity.isCustom,
        entity.isDefault,
        entity.isArchived,
        entity.deletedAt,
        entity.createdAt,
        entity.updatedAt);
  }

  private record StoreResolution(
      boolean available,
      String localStoreId,
      String displayName,
      boolean createNew,
      boolean undelete) {
    static StoreResolution available(String localStoreId, String displayName, boolean createNew) {
      return new StoreResolution(true, localStoreId, displayName, createNew, false);
    }

    static StoreResolution undelete(String localStoreId, String displayName) {
      return new StoreResolution(true, localStoreId, displayName, false, true);
    }

    static StoreResolution createNew(String displayName) {
      return new StoreResolution(true, null, displayName, true, false);
    }

    static StoreResolution unavailable() {
      return new StoreResolution(false, null, null, false, false);
    }
  }

  private record StoreOutcome(
      String sourceStoreId,
      String localStoreId,
      String displayName,
      List<ImportPlan.ItemPreview> previews,
      List<ExportListItem> additions,
      boolean available,
      boolean selected,
      boolean newStore,
      boolean undeleteStore,
      int signCount,
      int manualCacheCount,
      ExportStore storePayload,
      List<ExportAisleSign> signs,
      List<ExportManualCache> manualCache) {}

  private record UnionEvaluation(
      List<StoreOutcome> outcomes, int incomingCount, int conflictCount, int skippedStoreCount) {}
}
