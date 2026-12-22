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

import java.util.concurrent.atomic.AtomicReference;
import javax.inject.Inject;
import javax.inject.Singleton;

/** Holds one foreground NFC payload between activity receipt and import screen consumption. */
@Singleton
public final class NfcPayloadHolder {

  private final AtomicReference<String> payload = new AtomicReference<>();

  @Inject
  public NfcPayloadHolder() {}

  public void set(String json) {
    payload.set(json);
  }

  public String take() {
    return payload.getAndSet(null);
  }
}
