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
package com.fastshoppr.app.data.id;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.UUID;
import org.junit.Test;

public class UuidGeneratorTest {

  @Test
  public void newIdReturnsNonNullUuid() {
    UuidGenerator generator = new UuidGenerator();
    String id = generator.newId();
    assertNotNull(id);
    assertTrue(UUID.fromString(id) != null);
  }

  @Test
  public void newIdsAreUnique() {
    UuidGenerator generator = new UuidGenerator();
    String first = generator.newId();
    String second = generator.newId();
    assertFalse(first.equals(second));
  }
}
