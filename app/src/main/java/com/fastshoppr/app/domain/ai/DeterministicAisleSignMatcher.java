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

import com.fastshoppr.app.domain.model.AiAvailability;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.AisleSignMatch;
import com.fastshoppr.app.domain.text.TextNormalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;

/**
 * Deterministic token-overlap matcher over saved sign category text. Tie or sub-0.6 confidence
 * yields {@link AisleSignMatch.NoMatch}. Always available; runs on the calling executor.
 */
public final class DeterministicAisleSignMatcher implements AisleSignMatcher {

  private static final float MATCH_THRESHOLD = 0.6f;
  private static final int MAX_SIGNS = 20;

  @Override
  public CompletableFuture<AiAvailability> availability() {
    return CompletableFuture.completedFuture(new AiAvailability.Available());
  }

  @Override
  public CompletableFuture<AisleSignMatch> match(String itemText, List<AisleSign> signs) {
    return CompletableFuture.completedFuture(matchNow(itemText, signs));
  }

  @Override
  public void close() {}

  public AisleSignMatch matchNow(String itemText, List<AisleSign> signs) {
    if (signs == null || signs.isEmpty()) {
      return new AisleSignMatch.NoMatch();
    }
    List<AisleSign> bounded = signs.subList(0, Math.min(signs.size(), MAX_SIGNS));
    Set<String> itemTokens = tokenSet(itemText);

    AisleSign best = null;
    int bestOverlap = 0;
    int bestTotal = 0;
    boolean tie = false;

    for (AisleSign sign : bounded) {
      Set<String> signTokens = tokenSet(sign);
      int overlap = 0;
      for (String token : itemTokens) {
        if (signTokens.contains(token)) {
          overlap++;
        }
      }
      int total = signTokens.size();
      if (overlap == 0) {
        continue;
      }
      if (best == null) {
        best = sign;
        bestOverlap = overlap;
        bestTotal = total;
        tie = false;
      } else {
        int left = overlap * bestTotal;
        int right = bestOverlap * total;
        if (left > right) {
          best = sign;
          bestOverlap = overlap;
          bestTotal = total;
          tie = false;
        } else if (left == right) {
          tie = true;
        }
      }
    }

    if (best == null || tie) {
      return new AisleSignMatch.NoMatch();
    }
    float confidence = (float) bestOverlap / (float) bestTotal;
    if (confidence < MATCH_THRESHOLD) {
      return new AisleSignMatch.NoMatch();
    }
    return new AisleSignMatch.Matched(best.getId(), best.getAisle(), best.getBay(), confidence);
  }

  private static Set<String> tokenSet(String text) {
    Set<String> tokens = new TreeSet<>();
    if (text == null) {
      return tokens;
    }
    String normalized = TextNormalizer.normalizeForLookup(text).toLowerCase(Locale.US);
    for (String token : normalized.split("\\s+")) {
      if (!token.isEmpty()) {
        tokens.add(token);
      }
    }
    return tokens;
  }

  private static Set<String> tokenSet(AisleSign sign) {
    Set<String> tokens = new TreeSet<>();
    if (!sign.getNormalizedTokens().isEmpty()) {
      for (String token : sign.getNormalizedTokens()) {
        tokens.addAll(tokenSet(token));
      }
    } else {
      tokens.addAll(tokenSet(sign.getRawOcrText()));
    }
    return tokens;
  }
}
