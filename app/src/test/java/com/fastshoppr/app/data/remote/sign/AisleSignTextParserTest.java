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
package com.fastshoppr.app.data.remote.sign;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.fastshoppr.app.domain.model.AisleSignCandidate;
import com.fastshoppr.app.domain.model.RecognizedLine;
import java.util.List;
import org.junit.Test;

public final class AisleSignTextParserTest {

  private final AisleSignTextParser parser = new AisleSignTextParser();

  @Test
  public void parsesLabelledAisleAndBay() {
    AisleSignCandidate candidate =
        parser.parse(List.of(new RecognizedLine("Aisle 12 · Bay 3 Dairy, Eggs", 0.9f))).get(0);

    assertEquals("12", candidate.getAisle());
    assertEquals("3", candidate.getBay());
    assertEquals("Dairy, Eggs", candidate.getCategoryText());
    assertEquals("Aisle 12 · Bay 3 Dairy, Eggs", candidate.getRawOcrText());
  }

  @Test
  public void parsesSeveralSignLinesAndLeadingAisleValues() {
    List<AisleSignCandidate> candidates =
        parser.parse(
            List.of(
                new RecognizedLine("2 Cereal Coffee", 0.8f),
                new RecognizedLine("A12 Frozen foods", 0.7f)));

    assertEquals(2, candidates.size());
    assertEquals("2", candidates.get(0).getAisle());
    assertEquals("A12", candidates.get(1).getAisle());
  }

  @Test
  public void keepsRowsWithoutAisleEditableButNotSaveable() {
    AisleSignCandidate candidate =
        parser.parse(List.of(new RecognizedLine("Produce vegetables", 0.8f))).get(0);

    assertEquals("Produce vegetables", candidate.getCategoryText());
    assertFalse(candidate.canSave());
    assertTrue(parser.parse(null).isEmpty());
  }

  @Test
  public void aisleOnlyLineDoesNotTreatTheAisleNumberAsCategoryText() {
    AisleSignCandidate candidate =
        parser.parse(List.of(new RecognizedLine("Aisle 7", 0.9f))).get(0);

    assertEquals("7", candidate.getAisle());
    assertNull(candidate.getCategoryText());
    assertTrue(candidate.canSave());
  }

  @Test
  public void keepsNoisyCategoryTextAndNormalizesUnknownConfidence() {
    AisleSignCandidate candidate =
        parser.parse(List.of(new RecognizedLine("12 Dairy eggs orange juice chips", -1.0f))).get(0);

    assertEquals("12", candidate.getAisle());
    assertEquals("Dairy eggs orange juice chips", candidate.getCategoryText());
    assertEquals(0.5f, candidate.getConfidence(), 0.0f);
  }
}
