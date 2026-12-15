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

import com.fastshoppr.app.domain.model.OrganizingProgress;
import com.fastshoppr.app.domain.observation.Observable;
import com.fastshoppr.app.domain.port.OrganizingRuntime;
import javax.inject.Inject;

/** Exposes organizing progress as a framework-free stream. */
public final class ObserveOrganizingProgressUseCase {

  private final OrganizingRuntime runtime;

  @Inject
  public ObserveOrganizingProgressUseCase(OrganizingRuntime runtime) {
    this.runtime = runtime;
  }

  public Observable<OrganizingProgress> observe(String listId) {
    return runtime.observeProgress(listId);
  }
}
