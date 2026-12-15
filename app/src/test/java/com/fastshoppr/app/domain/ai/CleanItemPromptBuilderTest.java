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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.fastshoppr.app.domain.model.CleanItemRequest;
import java.util.List;
import org.junit.Test;

public final class CleanItemPromptBuilderTest {

  @Test
  public void promptContainsItemAndNearbyContext() {
    CleanItemRequest request = new CleanItemRequest("tp", List.of("paper towels", "soap"));

    String prompt = CleanItemPromptBuilder.buildUserPrompt(request);

    assertTrue(prompt.contains("Item: tp"));
    assertTrue(prompt.contains("Nearby items: paper towels; soap"));
    assertTrue(prompt.contains("displayName"));
    assertTrue(prompt.contains("confidence"));
    assertTrue(prompt.contains("reason"));
  }

  @Test
  public void promptOmitsContextSectionWhenNoNearbyItems() {
    String prompt = CleanItemPromptBuilder.buildUserPrompt(new CleanItemRequest("milk", List.of()));

    assertTrue(prompt.contains("Item: milk"));
    assertFalse(prompt.contains("Nearby items"));
  }

  @Test
  public void systemInstructionRequiresJsonOnly() {
    assertTrue(CleanItemPromptBuilder.SYSTEM_INSTRUCTION.contains("Return JSON only"));
    assertTrue(CleanItemPromptBuilder.SYSTEM_INSTRUCTION.contains("Do not invent brands"));
  }
}
