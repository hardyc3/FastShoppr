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

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fastshoppr.app.domain.repository.AisleCacheRepository;
import com.fastshoppr.app.domain.repository.RejectedAisleResultRepository;
import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.testing.DirectExecutorService;
import com.fastshoppr.app.testing.FixedClock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.mockito.invocation.InvocationOnMock;

public final class CleanUpExpiredDataUseCaseTest {

  @Test
  public void keepsInWindowDeletedRowsAndPurgesExpiredCacheWithFakeClock() {
    long now = 1_800_000_000_000L;
    FixedClock clock = new FixedClock(now);
    ShoppingListRepository listRepository = mock(ShoppingListRepository.class);
    StoreRepository storeRepository = mock(StoreRepository.class);
    AisleCacheRepository cacheRepository = mock(AisleCacheRepository.class);
    RejectedAisleResultRepository rejectionRepository = mock(RejectedAisleResultRepository.class);
    long outsideWindow = now - Duration.ofDays(31).toMillis();
    long insideWindow = now - Duration.ofDays(5).toMillis();
    List<Long> deletedRows = new ArrayList<>(List.of(outsideWindow, insideWindow));
    when(listRepository.purgeDeletedBefore(anyLong()))
        .thenAnswer(invocation -> purgeDeletedRows(invocation, deletedRows));

    PurgeDeletedUseCase purge =
        new PurgeDeletedUseCase(
            listRepository, storeRepository, clock, new DirectExecutorService());
    CleanUpExpiredDataUseCase maintenance =
        new CleanUpExpiredDataUseCase(
            purge, cacheRepository, rejectionRepository, clock, new DirectExecutorService());

    Integer purged = maintenance.run().join();

    assertEquals(Integer.valueOf(1), purged);
    assertEquals(List.of(insideWindow), deletedRows);
    verify(cacheRepository).deleteExpired(now);
    verify(rejectionRepository).deleteExpired(now);
  }

  private static int purgeDeletedRows(InvocationOnMock invocation, List<Long> deletedRows) {
    long cutoff = invocation.getArgument(0);
    int before = deletedRows.size();
    deletedRows.removeIf(deletedAt -> deletedAt < cutoff);
    return before - deletedRows.size();
  }
}
