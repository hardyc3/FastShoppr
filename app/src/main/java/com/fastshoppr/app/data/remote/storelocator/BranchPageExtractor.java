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
package com.fastshoppr.app.data.remote.storelocator;

import com.fastshoppr.app.domain.lookup.BranchPageScript;
import com.fastshoppr.app.domain.model.BranchPage;
import com.fastshoppr.app.domain.port.BranchPageParser;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import javax.inject.Inject;

/** Reads branch identity from the retailer page the user is viewing in the picker WebView. */
public final class BranchPageExtractor implements BranchPageParser {

  public static final String SCRIPT = BranchPageScript.SCRIPT;

  @Inject
  public BranchPageExtractor() {}

  public BranchPage parse(String jsValue) {
    JsonElement element = JsonParser.parseString(jsValue == null ? "null" : jsValue);
    if (!element.isJsonPrimitive()) {
      throw new IllegalArgumentException("Branch page extraction returned no data");
    }
    String json = element.getAsString();
    JsonObject object;
    try {
      object = JsonParser.parseString(json).getAsJsonObject();
    } catch (RuntimeException malformed) {
      throw new IllegalArgumentException("Branch page extraction returned invalid JSON", malformed);
    }
    String name = string(object, "name");
    if (name.isEmpty()) {
      throw new IllegalArgumentException("No branch name on this page");
    }
    return new BranchPage(
        name,
        string(object, "addressLine"),
        string(object, "city"),
        string(object, "state"),
        string(object, "postalCode"),
        string(object, "title"),
        string(object, "bodyText"));
  }

  private static String string(JsonObject object, String key) {
    JsonElement value = object.get(key);
    return value == null || value.isJsonNull() ? "" : value.getAsString().trim();
  }
}
