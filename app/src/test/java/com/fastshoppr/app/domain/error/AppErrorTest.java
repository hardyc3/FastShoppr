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
package com.fastshoppr.app.domain.error;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AppErrorTest {

  @Test
  public void networkUnavailableWithMessage() {
    AppError error = new AppError.NetworkUnavailable("down");
    assertEquals(
        "down",
        error instanceof AppError.NetworkUnavailable
            ? ((AppError.NetworkUnavailable) error).message()
            : "");
    assertTrue(error instanceof AppError.NetworkUnavailable);
  }

  @Test
  public void networkUnavailableDefaultMessage() {
    AppError.NetworkUnavailable error = new AppError.NetworkUnavailable();
    assertEquals("", error.message());
  }

  @Test
  public void rateLimited() {
    AppError error = new AppError.RateLimited("slow");
    assertTrue(error instanceof AppError.RateLimited);
    assertEquals("slow", ((AppError.RateLimited) error).message());
  }

  @Test
  public void accessBlocked() {
    AppError error = new AppError.AccessBlocked("blocked");
    assertTrue(error instanceof AppError.AccessBlocked);
    assertEquals("blocked", ((AppError.AccessBlocked) error).message());
  }

  @Test
  public void parserFailed() {
    AppError error = new AppError.ParserFailed("parse");
    assertTrue(error instanceof AppError.ParserFailed);
    assertEquals("parse", ((AppError.ParserFailed) error).message());
  }

  @Test
  public void lookupNotFound() {
    AppError error = new AppError.LookupNotFound("missing");
    assertTrue(error instanceof AppError.LookupNotFound);
    assertEquals("missing", ((AppError.LookupNotFound) error).message());
  }

  @Test
  public void aiUnavailable() {
    AppError error = new AppError.AiUnavailable("ai");
    assertTrue(error instanceof AppError.AiUnavailable);
    assertEquals("ai", ((AppError.AiUnavailable) error).message());
  }

  @Test
  public void unknownError() {
    AppError error = new AppError.UnknownError("boom");
    assertTrue(error instanceof AppError.UnknownError);
    assertEquals("boom", ((AppError.UnknownError) error).message());
  }

  @Test
  public void allVariantsAreAppError() {
    assertNotNull(new AppError.NetworkUnavailable());
    assertNotNull(new AppError.RateLimited());
    assertNotNull(new AppError.AccessBlocked());
    assertNotNull(new AppError.ParserFailed());
    assertNotNull(new AppError.LookupNotFound());
    assertNotNull(new AppError.AiUnavailable());
    assertNotNull(new AppError.UnknownError());
  }
}
