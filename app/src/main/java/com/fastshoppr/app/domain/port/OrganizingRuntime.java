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

import com.fastshoppr.app.domain.model.OrganizingProgress;
import com.fastshoppr.app.domain.observation.Observable;

/**
 * Orchestrates background organizing without exposing WorkManager or service types to callers.
 * Implemented by the {@code work} layer.
 */
public interface OrganizingRuntime {

  void scheduleAfterSave(String listId);

  void organizeNow(String listId);

  void retryFailed(String listId);

  void cancel(String listId);

  boolean canPostNotifications();

  /** Progress for one list; emits {@code null} when the run clears or completes. */
  Observable<OrganizingProgress> observeProgress(String listId);

  /** Resumes Walmart lists that were queued because notifications were denied. */
  void resumeQueuedWalmartLookups();
}
