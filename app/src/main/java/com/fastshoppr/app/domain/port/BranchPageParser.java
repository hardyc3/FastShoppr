/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.port;

import com.fastshoppr.app.domain.model.BranchPage;

/** Parses the raw value returned by the retailer locator WebView script. */
public interface BranchPageParser {

  BranchPage parse(String jsValue);
}
