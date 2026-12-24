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

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import javax.inject.Inject;
import javax.inject.Singleton;

/** Holds the most recent foreground NFC payload as a consume-once live event. */
@Singleton
public final class NfcPayloadHolder {

  private final MutableLiveData<SingleEvent<byte[]>> payload = new MutableLiveData<>();

  @Inject
  public NfcPayloadHolder() {}

  public void set(byte[] bytes) {
    payload.postValue(new SingleEvent<>(bytes));
  }

  public LiveData<SingleEvent<byte[]>> getPayload() {
    return payload;
  }
}
