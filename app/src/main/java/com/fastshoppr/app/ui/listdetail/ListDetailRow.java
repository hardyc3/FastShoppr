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
package com.fastshoppr.app.ui.listdetail;

import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.Store;

public sealed interface ListDetailRow
    permits ListDetailRow.StoreHeader,
        ListDetailRow.Item,
        ListDetailRow.AttentionHeader,
        ListDetailRow.AddItem {

  record StoreHeader(Store store, int itemCount) implements ListDetailRow {}

  record Item(ListItem item) implements ListDetailRow {}

  record AttentionHeader(String storeId) implements ListDetailRow {}

  record AddItem(Store store, String draftText, long generation) implements ListDetailRow {}
}
