/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.lookup;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BranchPageScriptTest {

  @Test
  public void scriptIsNonBlank() {
    assertNotNull(BranchPageScript.SCRIPT);
    assertFalse(BranchPageScript.SCRIPT.isBlank());
  }

  @Test
  public void scriptContainsExpectedFunctions() {
    String script = BranchPageScript.SCRIPT;
    assertTrue(script.contains("function clean("));
    assertTrue(script.contains("function meta("));
    assertTrue(script.contains("function address("));
    assertTrue(script.contains("function isStore("));
    assertTrue(script.contains("function walk("));
  }

  @Test
  public void scriptParsesLdJson() {
    String script = BranchPageScript.SCRIPT;
    assertTrue(script.contains("application/ld+json"));
    assertTrue(script.contains("JSON.parse"));
  }

  @Test
  public void scriptReturnsJsonObject() {
    String script = BranchPageScript.SCRIPT;
    assertTrue(script.contains("JSON.stringify"));
    assertTrue(script.contains("name"));
    assertTrue(script.contains("addressLine"));
    assertTrue(script.contains("city"));
    assertTrue(script.contains("state"));
    assertTrue(script.contains("postalCode"));
    assertTrue(script.contains("title"));
    assertTrue(script.contains("bodyText"));
  }

  @Test
  public void constructorIsPrivate() throws Exception {
    java.lang.reflect.Constructor<BranchPageScript> constructor =
        BranchPageScript.class.getDeclaredConstructor();
    assertTrue(java.lang.reflect.Modifier.isPrivate(constructor.getModifiers()));
    constructor.setAccessible(true);
    assertNotNull(constructor.newInstance());
  }
}
