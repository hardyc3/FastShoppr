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
package com.fastshoppr.app.ui.lists;

import com.fastshoppr.app.domain.model.ShoppingListSummary;

public sealed interface ListRow permits ListRow.SectionHeader, ListRow.ListEntry {

  enum Section {
    UPCOMING,
    PAST,
    ARCHIVED
  }

  record SectionHeader(Section section) implements ListRow {}

  record ListEntry(ShoppingListSummary summary) implements ListRow {}
}
