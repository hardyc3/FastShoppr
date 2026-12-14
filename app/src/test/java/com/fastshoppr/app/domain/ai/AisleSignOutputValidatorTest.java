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
import com.google.gson.Gson;
import java.util.List;
import org.junit.Test;

public final class AisleSignOutputValidatorTest {

  private final AisleSign sign =
      new AisleSign("sign-1", "store-1", "Dairy", List.of("dairy"), "12", "3", 1f, 1, 1, null);
  private final AisleSignOutputValidator validator = new AisleSignOutputValidator(new Gson());

  @Test
  public void acceptsOnlyAisleAndIdFromSuppliedSignList() {
    AisleSignMatch match =
        validator.validate(
            "{\"aisle\":\"12\",\"confidence\":0.9,\"signId\":\"sign-1\"}", List.of(sign));

    assertTrue(match instanceof AisleSignMatch.Matched);
    assertTrue(((AisleSignMatch.Matched) match).aiGenerated());
    assertTrue(
        validator.validate(
                "{\"aisle\":\"99\",\"confidence\":0.9,\"signId\":\"sign-1\"}", List.of(sign))
            instanceof AisleSignMatch.Unavailable);
    assertTrue(
        validator.validate(
                "{\"aisle\":\"12\",\"confidence\":0.9,\"signId\":\"invented\"}", List.of(sign))
            instanceof AisleSignMatch.Unavailable);
  }

  @Test
  public void lowConfidenceIsUnknownAndMalformedJsonFallsBack() {
    assertTrue(
        validator.validate(
                "{\"aisle\":\"12\",\"confidence\":0.59,\"signId\":\"sign-1\"}", List.of(sign))
            instanceof AisleSignMatch.NoMatch);
    assertTrue(validator.validate("not json", List.of(sign)) instanceof AisleSignMatch.Unavailable);
    assertEquals(
        AisleSignMatch.Unavailable.class,
        validator
            .validate("{\"aisle\":\"12\",\"confidence\":1.2,\"signId\":\"sign-1\"}", List.of(sign))
            .getClass());
  }
}
