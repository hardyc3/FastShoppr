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
import com.fastshoppr.app.domain.model.AisleSignMatch;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import java.util.List;

/** Rejects malformed or out-of-corpus GenAI output before it can affect item lookup. */
public final class AisleSignOutputValidator {

  private static final float MIN_CONFIDENCE = 0.6f;

  private final Gson gson;

  public AisleSignOutputValidator(Gson gson) {
    this.gson = gson;
  }

  public AisleSignMatch validate(String output, List<AisleSign> signs) {
    String json = extractJson(output);
    if (json == null) {
      return new AisleSignMatch.Unavailable();
    }
    ModelResponse response;
    try {
      response = gson.fromJson(json, ModelResponse.class);
    } catch (JsonSyntaxException | IllegalStateException exception) {
      return new AisleSignMatch.Unavailable();
    }
    if (response == null
        || response.aisle == null
        || response.signId == null
        || response.confidence == null
        || !Float.isFinite(response.confidence)
        || response.confidence < 0.0f
        || response.confidence > 1.0f) {
      return new AisleSignMatch.Unavailable();
    }
    AisleSign matchingSign = null;
    for (AisleSign sign : signs) {
      if (sign.getId().equals(response.signId) && sign.getAisle().equals(response.aisle)) {
        matchingSign = sign;
        break;
      }
    }
    if (matchingSign == null) {
      return new AisleSignMatch.Unavailable();
    }
    if (response.confidence < MIN_CONFIDENCE) {
      return new AisleSignMatch.NoMatch();
    }
    return new AisleSignMatch.Matched(
        matchingSign.getId(),
        matchingSign.getAisle(),
        matchingSign.getBay() == null ? "" : matchingSign.getBay(),
        response.confidence,
        true);
  }

  private static String extractJson(String output) {
    if (output == null) {
      return null;
    }
    String trimmed = output.trim();
    // Gson must parse the whole candidate; the brace pre-check only rejects obviously non-JSON
    // output (no opening/closing brace). Balanced-brace extraction guards against trailing
    // garbage or fenced code blocks reaching the strict parser.
    int start = trimmed.indexOf('{');
    if (start < 0 || !trimmed.endsWith("}")) {
      return null;
    }
    int depth = 0;
    int end = -1;
    for (int i = start; i < trimmed.length(); i++) {
      char c = trimmed.charAt(i);
      if (c == '{') {
        depth++;
      } else if (c == '}') {
        depth--;
        if (depth == 0) {
          end = i;
          break;
        }
      }
    }
    return end == trimmed.length() - 1 ? trimmed.substring(start, end + 1) : null;
  }

  private static final class ModelResponse {
    private String aisle;
    private Float confidence;
    private String signId;
  }
}
