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
package com.fastshoppr.app.ui.lookup;

import com.fastshoppr.app.domain.model.StoreBrand;

/** Formats saved-branch context text with localized resources. */
public interface StoreContextFormatter {

  String savedBranchesHeader();

  String savedBranchLine(StoreBrand brand, String storeLabel);
}
