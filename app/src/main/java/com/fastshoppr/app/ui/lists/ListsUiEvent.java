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

import com.fastshoppr.app.domain.model.ExportedDay;
import com.fastshoppr.app.domain.model.OverduePrompt;
import com.fastshoppr.app.ui.common.UiError;
import com.fastshoppr.app.ui.common.UiMessage;

public sealed interface ListsUiEvent
    permits ListsUiEvent.OpenList,
        ListsUiEvent.ShowError,
        ListsUiEvent.ShowMessage,
        ListsUiEvent.ShowOverduePrompt,
        ListsUiEvent.ExportReady {

  record OpenList(String listId) implements ListsUiEvent {}

  record ShowError(UiError error) implements ListsUiEvent {}

  record ShowMessage(UiMessage message) implements ListsUiEvent {}

  record ShowOverduePrompt(OverduePrompt prompt) implements ListsUiEvent {}

  record ExportReady(ExportedDay exported) implements ListsUiEvent {}
}
