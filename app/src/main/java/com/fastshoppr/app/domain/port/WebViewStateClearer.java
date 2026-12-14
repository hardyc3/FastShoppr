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
package com.fastshoppr.app.domain.port;

import java.util.concurrent.CompletableFuture;

/** Clears retailer WebView state such as cookies and DOM storage. */
public interface WebViewStateClearer {

  /** Completes only after cookie and DOM removal has finished. */
  CompletableFuture<Void> clearAll();
}
