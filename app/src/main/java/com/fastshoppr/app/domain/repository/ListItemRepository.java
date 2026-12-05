/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.repository;

import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.observation.Observable;
import java.time.LocalDate;
import java.util.List;

public interface ListItemRepository {

  Observable<List<ListItem>> observeByList(String listId);

  Observable<List<ListItem>> observeByListAndStore(String listId, String storeId);

  Observable<ListItem> observeById(String id);

  List<ListItem> getByList(String listId);

  ListItem getById(String id);

  List<ListItem> getByListAndLookupStatuses(String listId, List<LookupStatus> statuses);

  int nextSortPosition(String listId, String storeId);

  void insert(ListItem item);

  void update(ListItem item);

  void setChecked(String id, boolean checked);

  /** Bulk lookup-state transition used by the organizing runtime, excluding manual items. */
  int setLookupStatuses(
      String listId, List<LookupStatus> fromStatuses, LookupStatus toStatus, long updatedAt);

  void softDelete(String id);

  ListItem moveToDate(String itemId, LocalDate targetDate, String targetListName);

  int moveUncheckedItemsToList(String sourceListId, String targetListId, LocalDate targetDate);

  int purgeDeletedBefore(long cutoffMillis);
}
