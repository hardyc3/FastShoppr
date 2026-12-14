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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.fastshoppr.app.domain.model.AisleSign;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public final class AisleSignPromptBuilderTest {

  @Test
  public void capsItemSignCountAndCategoryText() {
    List<AisleSign> signs = new ArrayList<>();
    String category = "c".repeat(250);
    for (int index = 0; index < 22; index++) {
      signs.add(
          new AisleSign(
              "sign-" + index, "store", category, List.of(category), "12", null, 1f, 1, 1, null));
    }
    String prompt = new AisleSignPromptBuilder(new Gson()).build("i".repeat(250), signs);
    JsonObject json = JsonParser.parseString(prompt).getAsJsonObject();
    JsonArray rows = json.getAsJsonArray("signs");

    assertEquals(AisleSignPromptBuilder.MAX_SIGNS, rows.size());
    assertEquals(AisleSignPromptBuilder.MAX_ITEM_CHARS, json.get("item").getAsString().length());
    assertEquals(
        AisleSignPromptBuilder.MAX_CATEGORY_CHARS,
        rows.get(0).getAsJsonObject().get("categories").getAsString().length());
    assertTrue(AisleSignPromptBuilder.SYSTEM_INSTRUCTION.contains("Never invent"));
  }
}
