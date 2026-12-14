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

import com.fastshoppr.app.ui.common.UiError;

public sealed interface ItemEditUiEvent permits ItemEditUiEvent.Saved, ItemEditUiEvent.ShowError {

  record Saved() implements ItemEditUiEvent {}

  record ShowError(UiError error) implements ItemEditUiEvent {}
}
