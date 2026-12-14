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
package com.fastshoppr.app.domain.usecase;

import com.fastshoppr.app.domain.port.OrganizingRuntime;
import javax.inject.Inject;

/** Resumes Walmart lookups that were queued because notifications were denied. */
public final class ContinueQueuedLookupsUseCase {

  private final OrganizingRuntime runtime;

  @Inject
  public ContinueQueuedLookupsUseCase(OrganizingRuntime runtime) {
    this.runtime = runtime;
  }

  public void resumeOnForeground() {
    runtime.resumeQueuedWalmartLookups();
  }
}
