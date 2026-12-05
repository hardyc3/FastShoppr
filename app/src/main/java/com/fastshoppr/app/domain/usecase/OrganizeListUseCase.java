/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.usecase;

import com.fastshoppr.app.domain.port.OrganizingRuntime;
import javax.inject.Inject;

/** User-facing entry points for starting, retrying, and cancelling an organizing run. */
public final class OrganizeListUseCase {

  private final OrganizingRuntime runtime;

  @Inject
  public OrganizeListUseCase(OrganizingRuntime runtime) {
    this.runtime = runtime;
  }

  public void scheduleAfterSave(String listId) {
    runtime.scheduleAfterSave(listId);
  }

  public void organizeNow(String listId) {
    runtime.organizeNow(listId);
  }

  public void retryFailed(String listId) {
    runtime.retryFailed(listId);
  }

  public void cancel(String listId) {
    runtime.cancel(listId);
  }

  public boolean canPostNotifications() {
    return runtime.canPostNotifications();
  }
}
