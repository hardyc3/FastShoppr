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

public sealed interface ImportUiEvent permits ImportUiEvent.Imported {

  record Imported(ImportResult result) implements ImportUiEvent {}
}
