/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.port;

/** Cancels any queued background organizing for a list. */
public interface OrganizingWorkCanceller {

  /** Cancels pending and running organizing work for {@code listId}. */
  void cancel(String listId);
}
