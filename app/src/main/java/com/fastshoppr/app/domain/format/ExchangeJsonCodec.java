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
import com.fastshoppr.app.domain.model.ExportDay;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;

/** Gson codec for the transient exchange schema. Null export fields stay in the payload. */
public final class ExchangeJsonCodec {

  private static final Gson GSON = new GsonBuilder().serializeNulls().create();

  private ExchangeJsonCodec() {}

  public static String toJson(ExportDay day) {
    return GSON.toJson(day);
  }

  public static ExportDay fromJson(String json) {
    if (json == null || json.isBlank()) {
      throw new InvalidExchangeFileException("File is empty");
    }
    ExportDay day;
    try {
      day = GSON.fromJson(json, ExportDay.class);
    } catch (JsonSyntaxException | IllegalStateException error) {
      throw new InvalidExchangeFileException("File is not valid JSON", error);
    }
    if (day == null) {
      throw new InvalidExchangeFileException("File has no shopping day");
    }
    try {
      day.validate();
    } catch (IllegalArgumentException error) {
      throw new InvalidExchangeFileException("File has invalid item data", error);
    }
    return day;
  }
}
