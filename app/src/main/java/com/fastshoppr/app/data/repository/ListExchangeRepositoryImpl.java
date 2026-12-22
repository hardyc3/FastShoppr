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
import com.fastshoppr.app.data.local.dao.ListItemDao;
import com.fastshoppr.app.data.local.dao.ShoppingListDao;
import com.fastshoppr.app.data.local.dao.StoreDao;
import com.fastshoppr.app.data.local.entity.ListItemEntity;
import com.fastshoppr.app.data.local.entity.ShoppingListEntity;
import com.fastshoppr.app.data.local.entity.StoreEntity;
import com.fastshoppr.app.data.repository.mappers.ListItemMapper;
import com.fastshoppr.app.data.repository.mappers.ShoppingListMapper;
import com.fastshoppr.app.domain.id.IdGenerator;
import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ExportListItem;
import com.fastshoppr.app.domain.model.ImportPlan;
import com.fastshoppr.app.domain.model.ImportResult;
import com.fastshoppr.app.domain.model.ItemSource;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.model.ShoppingList;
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
  private final Clock clock;
  private final IdGenerator idGenerator;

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
    this.clock = clock;
    this.idGenerator = idGenerator;
  }

  @Override
  public ExportDay loadDay(LocalDate day) {
    String date = day.format(DATE_FORMAT);
    Map<String, ExportDay.Store> groups = new LinkedHashMap<>();
    for (ShoppingListEntity list : listDao.getNonDeletedByDate(date)) {
      for (ListItemEntity entity : itemDao.getByList(list.id)) {
        ListItem item = ListItemMapper.toDomain(entity);
        ExportDay.Store group =
            groups.computeIfAbsent(
                item.getStoreId(), storeId -> new ExportDay.Store(storeId, new ArrayList<>()));
        group.items.add(ExportListItem.from(item));
      }
    }
    List<ExportDay.Store> stores = new ArrayList<>(groups.values());
    stores.sort(Comparator.comparing(store -> store.storeId));
    return ExportDay.of(day, stores);
  }

  @Override
  public ImportPlan planImport(ExportDay incoming, LocalDate targetDate) {
    Map<String, String> storeNames = activeStoreNames();
    UnionEvaluation evaluation = evaluateUnion(incoming, localKeysFor(targetDate), storeNames);
    List<ImportPlan.StoreGroup> groups = new ArrayList<>();
    for (StoreOutcome outcome : evaluation.outcomes()) {
      groups.add(
          new ImportPlan.StoreGroup(
              outcome.storeId(), storeNames.get(outcome.storeId()), outcome.previews()));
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
      ExportDay incoming, LocalDate targetDate, String defaultListName) {
    return database.runInTransaction(
        () -> commitInTransaction(incoming, targetDate, defaultListName));
  }

  private ImportResult commitInTransaction(
      ExportDay incoming, LocalDate targetDate, String defaultListName) {
    UnionEvaluation evaluation =
        evaluateUnion(incoming, localKeysFor(targetDate), activeStoreNames());
    int additionCount = 0;
    for (StoreOutcome outcome : evaluation.outcomes()) {
      additionCount += outcome.additions().size();
    }
    if (additionCount == 0) {
      return new ImportResult(0, evaluation.conflictCount(), false, evaluation.skippedStoreCount());
    }

    String date = targetDate.format(DATE_FORMAT);
    ShoppingListEntity list = listDao.findActiveByDate(date);
    boolean listCreated = list == null;
    if (listCreated) {
      long now = clock.nowMillis();
      ShoppingList draft =
          new ShoppingList(
              idGenerator.newId(), defaultListName, targetDate, null, false, false, null, now, now);
      list = ShoppingListMapper.toEntity(draft);
      listDao.insert(list);
    }

    String listId = list.id;
    Map<String, Integer> nextPositions = new HashMap<>();
    int added = 0;
    long now = clock.nowMillis();
    for (StoreOutcome outcome : evaluation.outcomes()) {
      for (ExportListItem incomingItem : outcome.additions()) {
        int sortPosition =
            nextPositions.computeIfAbsent(
                outcome.storeId(),
                storeId -> {
                  Integer max = itemDao.getMaxSortPosition(listId, storeId);
                  return max == null ? 0 : max + 1;
                });
        nextPositions.put(outcome.storeId(), sortPosition + 1);
        itemDao.insert(
            ListItemMapper.toEntity(
                buildItem(listId, outcome.storeId(), incomingItem, targetDate, sortPosition, now)));
        added++;
      }
    }
    return new ImportResult(
        added, evaluation.conflictCount(), listCreated, evaluation.skippedStoreCount());
  }

  private UnionEvaluation evaluateUnion(
      ExportDay incoming, Set<String> localKeys, Map<String, String> storeNames) {
    Set<String> seen = new HashSet<>(localKeys);
    List<StoreOutcome> outcomes = new ArrayList<>();
    int incomingCount = 0;
    int conflictCount = 0;
    int skippedStoreCount = 0;
    for (ExportDay.Store store : sortedStores(incoming)) {
      if (!storeNames.containsKey(store.storeId)) {
        skippedStoreCount++;
        continue;
      }
      List<ImportPlan.ItemPreview> previews = new ArrayList<>();
      List<ExportListItem> additions = new ArrayList<>();
      for (ExportListItem item : store.items) {
        incomingCount++;
        boolean conflict = !seen.add(key(store.storeId, item.rawText));
        if (conflict) {
          conflictCount++;
        } else {
          additions.add(item);
        }
        previews.add(
            new ImportPlan.ItemPreview(
                item.rawText, item.displayName, item.aisle, item.bay, conflict));
      }
      outcomes.add(new StoreOutcome(store.storeId, previews, additions));
    }
    return new UnionEvaluation(outcomes, incomingCount, conflictCount, skippedStoreCount);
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

  private Set<String> localKeysFor(LocalDate date) {
    String formatted = date.format(DATE_FORMAT);
    Set<String> keys = new HashSet<>();
    for (ShoppingListEntity list : listDao.getNonDeletedByDate(formatted)) {
      for (ListItemEntity item : itemDao.getByList(list.id)) {
        keys.add(key(item.storeId, item.rawText));
      }
    }
    return keys;
  }

  private Map<String, String> activeStoreNames() {
    Map<String, String> names = new HashMap<>();
    for (StoreEntity store : storeDao.getActive()) {
      names.put(store.id, store.name);
    }
    return names;
  }

  private static List<ExportDay.Store> sortedStores(ExportDay incoming) {
    List<ExportDay.Store> stores = new ArrayList<>(incoming.stores);
    stores.sort(Comparator.comparing(store -> store.storeId));
    return stores;
  }

  private static String key(String storeId, String rawText) {
    return storeId + KEY_SEPARATOR + rawText;
  }

  private record StoreOutcome(
      String storeId, List<ImportPlan.ItemPreview> previews, List<ExportListItem> additions) {}

  private record UnionEvaluation(
      List<StoreOutcome> outcomes, int incomingCount, int conflictCount, int skippedStoreCount) {}
}
