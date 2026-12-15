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
package com.fastshoppr.app.data.concurrent;

import android.os.Handler;
import android.os.Looper;
import com.fastshoppr.app.domain.concurrent.MainThreadScheduler;

/** Android main-looper scheduler used by ViewModels that need cancellable callbacks. */
public final class AndroidMainThreadScheduler implements MainThreadScheduler {

  private final Handler handler;

  public AndroidMainThreadScheduler() {
    this(new Handler(Looper.getMainLooper()));
  }

  AndroidMainThreadScheduler(Handler handler) {
    this.handler = handler;
  }

  @Override
  public void post(Runnable action) {
    handler.post(action);
  }

  @Override
  public void removeCallbacks(Runnable action) {
    handler.removeCallbacks(action);
  }

  @Override
  public void removeAll() {
    handler.removeCallbacksAndMessages(null);
  }
}
