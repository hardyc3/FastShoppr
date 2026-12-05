/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.concurrent;

/** Cancellable main-thread posting for ViewModels that must not construct Android handlers. */
public interface MainThreadScheduler {

  void post(Runnable action);

  void removeCallbacks(Runnable action);

  void removeAll();
}
