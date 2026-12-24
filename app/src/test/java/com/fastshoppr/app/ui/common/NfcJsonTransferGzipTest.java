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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class NfcJsonTransferGzipTest {

  @Test
  public void fitsNdefUsesCompressedBytes() {
    assertTrue(NfcJsonTransfer.fitsNdef(new byte[32 * 1024]));
    assertFalse(NfcJsonTransfer.fitsNdef(new byte[32 * 1024 + 1]));
    assertFalse(NfcJsonTransfer.fitsNdef(null));
  }
}
