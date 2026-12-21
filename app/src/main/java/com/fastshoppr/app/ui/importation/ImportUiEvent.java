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
package com.fastshoppr.app.ui.importation;

import com.fastshoppr.app.domain.model.ImportResult;
import com.fastshoppr.app.ui.common.UiError;
import com.fastshoppr.app.ui.common.UiMessage;

public sealed interface ImportUiEvent
    permits ImportUiEvent.ShowError, ImportUiEvent.ShowMessage, ImportUiEvent.Imported {

  record ShowError(UiError error) implements ImportUiEvent {}

  record ShowMessage(UiMessage message) implements ImportUiEvent {}

  record Imported(ImportResult result) implements ImportUiEvent {}
}
