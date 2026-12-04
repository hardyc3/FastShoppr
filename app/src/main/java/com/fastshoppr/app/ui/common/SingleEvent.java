/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.ui.common;

import java.util.concurrent.atomic.AtomicBoolean;

public final class SingleEvent<T> {

  private final T content;
  private final AtomicBoolean handled = new AtomicBoolean(false);

  public SingleEvent(T content) {
    this.content = content;
  }

  public T getContentIfNotHandled() {
    return handled.compareAndSet(false, true) ? content : null;
  }
}
