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

import com.fastshoppr.app.domain.error.InvalidExchangeFileException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Gzip wrapper for exchange JSON with size caps to bound memory. */
public final class ExchangeGzipCodec {

  public static final int MAX_COMPRESSED_BYTES = 1024 * 1024;
  public static final int MAX_DECOMPRESSED_BYTES = 2 * 1024 * 1024;

  private ExchangeGzipCodec() {}

  public static byte[] compress(String json) {
    if (json == null) {
      throw new InvalidExchangeFileException("File is empty");
    }
    byte[] source = json.getBytes(StandardCharsets.UTF_8);
    if (source.length > MAX_DECOMPRESSED_BYTES) {
      throw new InvalidExchangeFileException("Export is too large");
    }
    try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
      gzip.write(source);
      gzip.finish();
      byte[] compressed = bytes.toByteArray();
      if (compressed.length > MAX_COMPRESSED_BYTES) {
        throw new InvalidExchangeFileException("Export is too large");
      }
      return compressed;
    } catch (IOException error) {
      throw new IllegalStateException("Could not compress export file", error);
    }
  }

  public static String decompress(byte[] compressed) {
    if (compressed == null || compressed.length == 0) {
      throw new InvalidExchangeFileException("File is empty");
    }
    if (compressed.length > MAX_COMPRESSED_BYTES) {
      throw new InvalidExchangeFileException("File is too large");
    }
    if (!isGzip(compressed)) {
      throw new InvalidExchangeFileException("File is not a supported FastShoppr export");
    }
    try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buffer = new byte[8192];
      int read;
      int total = 0;
      while ((read = gzip.read(buffer)) != -1) {
        total += read;
        if (total > MAX_DECOMPRESSED_BYTES) {
          throw new InvalidExchangeFileException("File is too large");
        }
        out.write(buffer, 0, read);
      }
      return new String(out.toByteArray(), StandardCharsets.UTF_8);
    } catch (InvalidExchangeFileException error) {
      throw error;
    } catch (IOException error) {
      throw new InvalidExchangeFileException("File is not a supported FastShoppr export", error);
    }
  }

  public static boolean isGzip(byte[] bytes) {
    return bytes != null
        && bytes.length >= 2
        && (bytes[0] & 0xff) == 0x1f
        && (bytes[1] & 0xff) == 0x8b;
  }
}
