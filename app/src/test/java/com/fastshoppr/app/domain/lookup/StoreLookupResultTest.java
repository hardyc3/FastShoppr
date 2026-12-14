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
package com.fastshoppr.app.domain.lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import com.fastshoppr.app.domain.error.AppError;
import com.fastshoppr.app.domain.model.LookupSource;
import java.util.List;
import org.junit.Test;

public class StoreLookupResultTest {

  @Test
  public void foundStoresAllFields() {
    StoreLookupResult.Found found =
        new StoreLookupResult.Found(
            "A12", "003", "Milk", "https://example.com/milk", 0.7f, LookupSource.WALMART_WEBVIEW);
    assertEquals("A12", found.getAisle());
    assertEquals("003", found.getBay());
    assertEquals("Milk", found.getProductName());
    assertEquals("https://example.com/milk", found.getProductUrl());
    assertEquals(Float.valueOf(0.7f), found.getConfidence());
    assertSame(LookupSource.WALMART_WEBVIEW, found.getSource());
  }

  @Test
  public void foundAllowsNullAisleAndBay() {
    StoreLookupResult.Found found =
        new StoreLookupResult.Found(null, null, null, null, null, LookupSource.CACHE);
    assertEquals(null, found.getAisle());
    assertEquals(null, found.getBay());
    assertEquals(null, found.getProductName());
    assertEquals(null, found.getProductUrl());
    assertEquals(null, found.getConfidence());
  }

  @Test
  public void foundRequiresNonNullSource() {
    assertThrows(
        NullPointerException.class,
        () -> new StoreLookupResult.Found("A12", null, null, null, null, null));
  }

  @Test
  public void multipleStoresCandidates() {
    StoreLookupResult.Found c1 =
        new StoreLookupResult.Found("A1", null, "Milk", null, 1.0f, LookupSource.SMITHS_HTTP);
    StoreLookupResult.Found c2 =
        new StoreLookupResult.Found("A2", null, "2% Milk", null, 0.9f, LookupSource.SMITHS_HTTP);
    StoreLookupResult.Multiple multiple = new StoreLookupResult.Multiple(List.of(c1, c2));
    assertEquals(2, multiple.getCandidates().size());
    assertSame(c1, multiple.getCandidates().get(0));
    assertSame(c2, multiple.getCandidates().get(1));
  }

  @Test
  public void multipleRejectsEmptyCandidates() {
    assertThrows(IllegalArgumentException.class, () -> new StoreLookupResult.Multiple(List.of()));
    assertThrows(IllegalArgumentException.class, () -> new StoreLookupResult.Multiple(null));
  }

  @Test
  public void notFoundStoresReason() {
    StoreLookupResult.NotFound notFound = new StoreLookupResult.NotFound("no aisle");
    assertEquals("no aisle", notFound.getReason());
  }

  @Test
  public void notFoundTrimsAndNormalizesNullReason() {
    StoreLookupResult.NotFound notFound = new StoreLookupResult.NotFound(null);
    assertEquals("", notFound.getReason());
    StoreLookupResult.NotFound blank = new StoreLookupResult.NotFound("   ");
    assertEquals("", blank.getReason());
  }

  @Test
  public void blockedStoresReason() {
    StoreLookupResult.Blocked blocked = new StoreLookupResult.Blocked("bot challenge");
    assertEquals("bot challenge", blocked.getReason());
  }

  @Test
  public void errorStoresAppError() {
    AppError error = new AppError.NetworkUnavailable("down");
    StoreLookupResult.Error result = new StoreLookupResult.Error(error);
    assertSame(error, result.getError());
  }

  @Test
  public void errorRequiresNonNullAppError() {
    assertThrows(NullPointerException.class, () -> new StoreLookupResult.Error(null));
  }
}
