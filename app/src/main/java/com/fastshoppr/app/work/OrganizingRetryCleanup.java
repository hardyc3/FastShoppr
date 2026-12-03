/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.work;

import com.fastshoppr.app.domain.model.ListItem;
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
        if (item == null || item.isDeleted()) continue;
        if (LookupSource.MANUAL.equals(item.getLookupSource())) continue;
        LookupStatus status = item.getLookupStatus();
        if (status == LookupStatus.IN_PROGRESS || status == LookupStatus.QUEUED) {
          try {
            itemRepo.update(
                ListItem.builderFrom(item)
                    .lookupStatus(LookupStatus.PENDING)
                    .updatedAt(now)
                    .build());
          } catch (Exception ignored) {
            // Best effort; one bad row must not prevent the rest from being recovered.
          }
        }
      }
    } catch (Exception ignored) {
      // Best effort: retry exhaustion should not crash the worker.
    }
  }
}
