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
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DomainExceptionTest {

  @Test
  public void domainExceptionCarriesMessage() {
    DomainException error = new DomainException("domain failure");
    assertEquals("domain failure", error.getMessage());
  }

  @Test
  public void conflictExceptionIsDomainException() {
    ConflictException error = new ConflictException("conflict");
    assertTrue(error instanceof DomainException);
    assertEquals("conflict", error.getMessage());
  }

  @Test
  public void notFoundExceptionIsDomainException() {
    NotFoundException error = new NotFoundException("missing");
    assertTrue(error instanceof DomainException);
    assertEquals("missing", error.getMessage());
  }

  @Test
  public void storeInUseExceptionIsDomainException() {
    StoreInUseException error = new StoreInUseException("in use");
    assertTrue(error instanceof DomainException);
    assertEquals("in use", error.getMessage());
  }

  @Test
  public void exceptionsCanBeThrownAndCaught() {
    try {
      throw new ConflictException("thrown conflict");
    } catch (ConflictException e) {
      assertEquals("thrown conflict", e.getMessage());
    }
  }
}
