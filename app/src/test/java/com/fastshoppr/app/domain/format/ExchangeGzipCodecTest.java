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
package com.fastshoppr.app.domain.format;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.fastshoppr.app.domain.error.InvalidExchangeFileException;
import java.nio.charset.StandardCharsets;
import org.junit.Test;

public final class ExchangeGzipCodecTest {

  @Test
  public void roundTrip() {
    String json = "{\"date\":\"2026-12-21\",\"stores\":[]}";
    byte[] compressed = ExchangeGzipCodec.compress(json);
    assertTrue(ExchangeGzipCodec.isGzip(compressed));
    assertEquals(json, ExchangeGzipCodec.decompress(compressed));
  }

  @Test
  public void plainJsonRejected() {
    byte[] plain = "{\"date\":\"2026-12-21\"}".getBytes(StandardCharsets.UTF_8);
    assertThrows(InvalidExchangeFileException.class, () -> ExchangeGzipCodec.decompress(plain));
  }

  @Test
  public void invalidGzipRejected() {
    byte[] bad = new byte[] {(byte) 0x1f, (byte) 0x8b, 0x00, 0x01};
    assertThrows(InvalidExchangeFileException.class, () -> ExchangeGzipCodec.decompress(bad));
  }

  @Test
  public void oversizedCompressedRejected() {
    byte[] big = new byte[ExchangeGzipCodec.MAX_COMPRESSED_BYTES + 1];
    big[0] = (byte) 0x1f;
    big[1] = (byte) 0x8b;
    assertThrows(InvalidExchangeFileException.class, () -> ExchangeGzipCodec.decompress(big));
  }
}
