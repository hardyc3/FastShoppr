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
package com.fastshoppr.app.domain.concurrent;

/** Cancellable main-thread posting for ViewModels that must not construct Android handlers. */
public interface MainThreadScheduler {

  void post(Runnable action);

  void removeCallbacks(Runnable action);

  void removeAll();
}
