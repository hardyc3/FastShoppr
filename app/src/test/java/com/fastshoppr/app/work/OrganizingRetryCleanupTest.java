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

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fastshoppr.app.domain.model.ItemSource;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupErrorCode;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

public final class OrganizingRetryCleanupTest {

  @Test
  public void resetsOnlyUnfinishedNonManualItems() {
    ListItemRepository repository = mock(ListItemRepository.class);
    Clock clock = mock(Clock.class);
    when(clock.nowMillis()).thenReturn(42L);
    ListItem inProgress =
        item("in-progress", LookupStatus.IN_PROGRESS, LookupSource.SMITHS_HTTP, null);
    ListItem queued = item("queued", LookupStatus.QUEUED, LookupSource.SMITHS_HTTP, null);
    ListItem pending = item("pending", LookupStatus.PENDING, LookupSource.SMITHS_HTTP, null);
    ListItem found = item("found", LookupStatus.FOUND, LookupSource.SMITHS_HTTP, null);
    ListItem manual = item("manual", LookupStatus.IN_PROGRESS, LookupSource.MANUAL, null);
    ListItem deleted = item("deleted", LookupStatus.IN_PROGRESS, LookupSource.SMITHS_HTTP, 1L);
    when(repository.getByList("list-1"))
        .thenReturn(List.of(inProgress, queued, pending, found, manual, deleted));

    OrganizingRetryCleanup.resetUnfinishedItems(repository, "list-1", clock);

    ArgumentCaptor<ListItem> updates = ArgumentCaptor.forClass(ListItem.class);
    verify(repository, times(2)).update(updates.capture());
    assertEquals(
        List.of("in-progress", "queued"),
        updates.getAllValues().stream().map(ListItem::getId).toList());
    for (ListItem updated : updates.getAllValues()) {
      assertEquals(LookupStatus.PENDING, updated.getLookupStatus());
      assertEquals(42L, updated.getUpdatedAt());
    }
  }

  @Test
  public void markLookupFailedMovesStuckInProgressItemToError() {
    ListItemRepository repository = mock(ListItemRepository.class);
    Clock clock = mock(Clock.class);
    when(clock.nowMillis()).thenReturn(99L);
    when(repository.getById("stuck"))
        .thenReturn(item("stuck", LookupStatus.IN_PROGRESS, LookupSource.SMITHS_HTTP, null));

    OrganizingRetryCleanup.markLookupFailed(repository, "stuck", clock);

    ArgumentCaptor<ListItem> update = ArgumentCaptor.forClass(ListItem.class);
    verify(repository).update(update.capture());
    assertEquals(LookupStatus.ERROR, update.getValue().getLookupStatus());
    assertEquals(LookupErrorCode.LOOKUP_FAILED.store(null), update.getValue().getLookupError());
    assertEquals(99L, update.getValue().getUpdatedAt());
  }

  @Test
  public void markLookupFailedLeavesResolvedItemUntouched() {
    ListItemRepository repository = mock(ListItemRepository.class);
    Clock clock = mock(Clock.class);
    when(repository.getById("done"))
        .thenReturn(item("done", LookupStatus.FOUND, LookupSource.SMITHS_HTTP, null));

    OrganizingRetryCleanup.markLookupFailed(repository, "done", clock);

    verify(repository, never()).update(any());
  }

  @Test
  public void swallowsRepositoryFailures() {
    ListItemRepository repository = mock(ListItemRepository.class);
    Clock clock = mock(Clock.class);
    when(repository.getByList("list-1")).thenThrow(new RuntimeException("db closed"));

    OrganizingRetryCleanup.resetUnfinishedItems(repository, "list-1", clock);

    verify(repository, never()).update(any());
  }

  private static ListItem item(
      String id, LookupStatus status, LookupSource lookupSource, Long deletedAt) {
    return ListItem.builder()
        .id(id)
        .listId("list-1")
        .storeId("store-1")
        .rawText("item")
        .displayName("item")
        .normalizedText("item")
        .targetDate(LocalDate.of(2026, 11, 15))
        .lookupStatus(status)
        .lookupSource(lookupSource)
        .source(ItemSource.TYPED)
        .sortPosition(0)
        .deletedAt(deletedAt)
        .createdAt(1L)
        .updatedAt(1L)
        .build();
  }
}
