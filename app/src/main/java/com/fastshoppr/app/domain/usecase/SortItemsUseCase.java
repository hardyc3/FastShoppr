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
package com.fastshoppr.app.domain.usecase;

import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.SortDirection;
import com.fastshoppr.app.domain.sort.ListItemComparator;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;

public final class SortItemsUseCase {

  @Inject
  public SortItemsUseCase() {}

  public List<ListItem> sort(List<ListItem> items, SortDirection direction) {
    List<ListItem> sorted = new ArrayList<>(items);
    sorted.sort(new ListItemComparator(direction));
    return List.copyOf(sorted);
  }
}
