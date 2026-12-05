/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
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
