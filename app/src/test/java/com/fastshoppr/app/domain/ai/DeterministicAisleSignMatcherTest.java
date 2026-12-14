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
import com.fastshoppr.app.domain.model.AisleSignMatch;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public final class DeterministicAisleSignMatcherTest {

  private final DeterministicAisleSignMatcher matcher = new DeterministicAisleSignMatcher();

  @Test
  public void matchesByNormalizedCategoryTokenOverlap() {
    AisleSignMatch result =
        matcher.matchNow("whole milk", List.of(sign("s1", "12", "whole", "milk")));

    assertTrue(result instanceof AisleSignMatch.Matched);
    AisleSignMatch.Matched matched = (AisleSignMatch.Matched) result;
    assertEquals("s1", matched.signId());
    assertEquals("12", matched.aisle());
    assertEquals("003", matched.bay());
    assertEquals(1.0f, matched.confidence(), 0.0f);
    assertTrue(!matched.aiGenerated());
  }

  @Test
  public void tieAndConfidenceBelowThresholdReturnNoMatch() {
    assertTrue(
        matcher.matchNow("milk", List.of(sign("a", "1", "milk"), sign("b", "2", "milk")))
            instanceof AisleSignMatch.NoMatch);
    assertTrue(
        matcher.matchNow("milk eggs", List.of(sign("c", "3", "milk", "dairy")))
            instanceof AisleSignMatch.NoMatch);
  }

  @Test
  public void emptyCorpusAndMatchesAfterFirstTwentyAreIgnored() {
    assertTrue(matcher.matchNow("milk", List.of()) instanceof AisleSignMatch.NoMatch);
    List<AisleSign> signs = new ArrayList<>();
    for (int index = 0; index < 20; index++) {
      signs.add(sign("other-" + index, String.valueOf(index), "other"));
    }
    signs.add(sign("late", "99", "milk"));

    assertTrue(matcher.matchNow("milk", signs) instanceof AisleSignMatch.NoMatch);
  }

  private static AisleSign sign(String id, String aisle, String... categories) {
    return new AisleSign(
        id,
        "store-1",
        String.join(" ", categories),
        List.of(categories),
        aisle,
        "003",
        1f,
        1,
        1,
        null);
  }
}
