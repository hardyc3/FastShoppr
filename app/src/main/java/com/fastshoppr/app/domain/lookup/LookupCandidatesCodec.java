/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.lookup;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.List;

/**
 * Serializes candidate matches from a {@code Multiple} result so they survive process death and can
 * be offered from the item row. Raw candidates carry retailer-provided text as untrusted data; they
 * are displayed as text and never executed. Implementations live in the data layer.
 */
public interface LookupCandidatesCodec {

  Gson GSON = new Gson();

  static String encode(List<StoreLookupResult.Found> candidates) {
    if (candidates == null || candidates.isEmpty()) {
      return null;
    }
    return GSON.toJson(candidates);
  }

  static List<StoreLookupResult.Found> decode(String json) {
    if (json == null || json.isBlank()) {
      return List.of();
    }
    try {
      Type type = new TypeToken<List<StoreLookupResult.Found>>() {}.getType();
      List<StoreLookupResult.Found> decoded = GSON.fromJson(json, type);
      return decoded == null ? List.of() : decoded;
    } catch (RuntimeException malformed) {
      return List.of();
    }
  }
}
