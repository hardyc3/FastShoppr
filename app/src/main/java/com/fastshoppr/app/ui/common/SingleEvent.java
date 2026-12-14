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
