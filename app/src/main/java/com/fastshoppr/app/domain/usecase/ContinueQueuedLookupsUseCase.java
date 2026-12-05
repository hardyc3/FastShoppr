/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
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
