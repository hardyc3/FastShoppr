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

import android.app.Activity;
import android.content.Intent;
import android.content.IntentFilter;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.NfcAdapter;
import android.os.Parcelable;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

/** NDEF MIME transport for one JSON payload. Beam push is optional and reflective. */
public final class NfcJsonTransfer {

  public static final String MIME_TYPE = "application/json";
  public static final int MAX_PAYLOAD_BYTES = 32 * 1024;

  private static final Method PUSH_MESSAGE_METHOD = findPushMethod();

  private NfcJsonTransfer() {}

  public static boolean fitsNdef(String json) {
    return json != null && json.getBytes(StandardCharsets.UTF_8).length <= MAX_PAYLOAD_BYTES;
  }

  public static NdefMessage message(String json) {
    byte[] payload = json.getBytes(StandardCharsets.UTF_8);
    return new NdefMessage(new NdefRecord[] {NdefRecord.createMime(MIME_TYPE, payload)});
  }

  public static String read(Intent intent) {
    if (intent == null) {
      return null;
    }
    try {
      Parcelable[] raw = intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES);
      if (raw == null) {
        return null;
      }
      for (Parcelable parcelable : raw) {
        if (!(parcelable instanceof NdefMessage message)) {
          continue;
        }
        for (NdefRecord record : message.getRecords()) {
          if (isJsonRecord(record)) {
            byte[] payload = record.getPayload();
            if (payload == null || payload.length > MAX_PAYLOAD_BYTES) {
              return null;
            }
            return new String(payload, StandardCharsets.UTF_8);
          }
        }
      }
      return null;
    } catch (RuntimeException error) {
      return null;
    }
  }

  public static boolean setPushMessage(NfcAdapter adapter, NdefMessage message, Activity activity) {
    if (PUSH_MESSAGE_METHOD == null) {
      return false;
    }
    try {
      PUSH_MESSAGE_METHOD.invoke(adapter, message, activity, new Activity[0]);
      return true;
    } catch (ReflectiveOperationException | RuntimeException error) {
      return false;
    }
  }

  public static IntentFilter ndefFilter() {
    IntentFilter filter = new IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED);
    try {
      filter.addDataType(MIME_TYPE);
    } catch (IntentFilter.MalformedMimeTypeException error) {
      throw new IllegalStateException("Invalid NFC MIME filter", error);
    }
    return filter;
  }

  private static Method findPushMethod() {
    try {
      return NfcAdapter.class.getMethod(
          "setNdefPushMessage", NdefMessage.class, Activity.class, Activity[].class);
    } catch (NoSuchMethodException error) {
      return null;
    }
  }

  private static boolean isJsonRecord(NdefRecord record) {
    String type = new String(record.getType(), StandardCharsets.US_ASCII);
    return record.getTnf() == NdefRecord.TNF_MIME_MEDIA && MIME_TYPE.equals(type);
  }
}
