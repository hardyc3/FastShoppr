/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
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
