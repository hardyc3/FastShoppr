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

import com.fastshoppr.app.domain.model.BranchPage;
import com.fastshoppr.app.domain.port.BranchPageParser;
import javax.inject.Inject;

/** Converts a retailer locator WebView payload into a domain branch page. */
public final class ParseBranchPageUseCase {

  private final BranchPageParser parser;

  @Inject
  public ParseBranchPageUseCase(BranchPageParser parser) {
    this.parser = parser;
  }

  public BranchPage parse(String jsValue) {
    return parser.parse(jsValue);
  }
}
