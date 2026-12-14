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
package com.fastshoppr.app.domain.ai;

import com.fastshoppr.app.domain.model.AisleSign;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Builds a bounded prompt that can only select from user-confirmed aisle signs. */
public final class AisleSignPromptBuilder {

  public static final int MAX_SIGNS = 20;
  public static final int MAX_CATEGORY_CHARS = 200;
  public static final int MAX_ITEM_CHARS = 200;

  public static final String SYSTEM_INSTRUCTION =
      "Match the shopping item only to one of the supplied user-confirmed aisle signs. "
          + "Never invent or alter an aisle. Return JSON only with fields aisle, confidence, "
          + "and signId. If no supplied sign applies, return an empty aisle and signId with "
          + "confidence 0.";

  private final Gson gson;

  public AisleSignPromptBuilder(Gson gson) {
    this.gson = gson;
  }

  public String build(String itemText, List<AisleSign> signs) {
    Map<String, Object> input = new LinkedHashMap<>();
    input.put("item", truncate(itemText, MAX_ITEM_CHARS));
    List<Map<String, String>> boundedSigns = new ArrayList<>();
    if (signs != null) {
      for (AisleSign sign : signs.subList(0, Math.min(signs.size(), MAX_SIGNS))) {
        Map<String, String> row = new LinkedHashMap<>();
        row.put("signId", sign.getId());
        row.put("aisle", sign.getAisle());
        row.put("bay", sign.getBay() == null ? "" : sign.getBay());
        row.put(
            "categories",
            truncate(String.join(" ", sign.getNormalizedTokens()), MAX_CATEGORY_CHARS));
        boundedSigns.add(row);
      }
    }
    input.put("signs", boundedSigns);
    return gson.toJson(input);
  }

  private static String truncate(String value, int maxLength) {
    if (value == null) {
      return "";
    }
    String trimmed = value.trim();
    return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
  }
}
