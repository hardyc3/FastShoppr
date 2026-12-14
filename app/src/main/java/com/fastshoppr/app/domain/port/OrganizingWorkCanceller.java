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
package com.fastshoppr.app.domain.port;

/** Cancels any queued background organizing for a list. */
public interface OrganizingWorkCanceller {

  /** Cancels pending and running organizing work for {@code listId}. */
  void cancel(String listId);
}
