/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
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
