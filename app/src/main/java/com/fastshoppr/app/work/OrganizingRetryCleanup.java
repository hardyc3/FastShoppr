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
package com.fastshoppr.app.work;

import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupErrorCode;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.time.Clock;
import java.util.List;

/** Restores recoverable lookup states when a run has exhausted its retries. */
public final class OrganizingRetryCleanup {

  private OrganizingRetryCleanup() {}

  /**
   * Moves unfinished non-manual items back to {@link LookupStatus#PENDING} so a later organize run
   * can pick them up. Manual items and already resolved or failed items are left untouched.
   */
  public static void resetUnfinishedItems(ListItemRepository itemRepo, String listId, Clock clock) {
    try {
      List<ListItem> latest = itemRepo.getByList(listId);
      long now = clock.nowMillis();
      for (ListItem item : latest) {
        if (item == null || item.isDeleted()) {
          continue;
        }
        if (LookupSource.MANUAL.equals(item.getLookupSource())) {
          continue;
        }
        LookupStatus status = item.getLookupStatus();
        if (status == LookupStatus.IN_PROGRESS || status == LookupStatus.QUEUED) {
          try {
            itemRepo.update(
                ListItem.builderFrom(item)
                    .lookupStatus(LookupStatus.PENDING)
                    .updatedAt(now)
                    .build());
          } catch (RuntimeException ignored) {
            // Best effort; one bad row must not prevent the rest from being recovered.
          }
        }
      }
    } catch (RuntimeException ignored) {
      // Best effort: retry exhaustion should not crash the worker.
    }
  }

  /**
   * Moves an item left in {@link LookupStatus#IN_PROGRESS} by an unexpected lookup failure to
   * {@link LookupStatus#ERROR}, so it stays actionable instead of hanging mid-run.
   */
  public static void markLookupFailed(ListItemRepository itemRepo, String itemId, Clock clock) {
    try {
      ListItem current = itemRepo.getById(itemId);
      if (current == null
          || current.isDeleted()
          || LookupSource.MANUAL.equals(current.getLookupSource())
          || current.getLookupStatus() != LookupStatus.IN_PROGRESS) {
        return;
      }
      itemRepo.update(
          ListItem.builderFrom(current)
              .lookupStatus(LookupStatus.ERROR)
              .lookupError(LookupErrorCode.LOOKUP_FAILED.store(null))
              .updatedAt(clock.nowMillis())
              .build());
    } catch (RuntimeException ignored) {
      // The row may have been deleted or changed while the lookup was in flight.
    }
  }
}
