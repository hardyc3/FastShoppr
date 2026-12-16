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
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;

import com.fastshoppr.app.domain.id.IdGenerator;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.LookupStatus;
import com.fastshoppr.app.domain.model.RejectedAisleResult;
import com.fastshoppr.app.domain.repository.AisleCacheRepository;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.RejectedAisleResultRepository;
import com.fastshoppr.app.testing.DirectExecutorService;
import com.fastshoppr.app.testing.FixedClock;
import com.fastshoppr.app.testing.FixedIdGenerator;
import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;
import org.junit.Before;
import org.junit.Test;

public final class MarkAisleIncorrectUseCaseTest {

  private ListItemRepository itemRepository;
  private AisleCacheRepository cacheRepository;
  private RejectedAisleResultRepository rejectionRepository;
  private ApplyManualAisleUseCase applyManualAisleUseCase;
  private MarkAisleIncorrectUseCase useCase;
  private FixedClock clock;

  @Before
  public void setUp() {
    itemRepository = mock(ListItemRepository.class);
    cacheRepository = mock(AisleCacheRepository.class);
    rejectionRepository = mock(RejectedAisleResultRepository.class);
    applyManualAisleUseCase = mock(ApplyManualAisleUseCase.class);
    clock = new FixedClock(1_000_000L);
    IdGenerator idGenerator = new FixedIdGenerator();
    useCase =
        new MarkAisleIncorrectUseCase(
            itemRepository,
            cacheRepository,
            rejectionRepository,
            applyManualAisleUseCase,
            idGenerator,
            clock,
            new DirectExecutorService());
  }

  @Test
  public void blankCorrectionClearsItemFieldsAndSetsNotFound() throws Exception {
    ListItem existing =
        ListItem.builder()
            .id("item-1")
            .listId("list-1")
            .storeId("store-1")
            .rawText("milk")
            .displayName("milk")
            .normalizedText("milk")
            .targetDate(LocalDate.of(2026, 11, 12))
            .aisle("A12")
            .bay("3")
            .matchedProductName("Milk")
            .matchedProductUrl("https://example.com/milk")
            .matchConfidence(0.9f)
            .lookupStatus(LookupStatus.FOUND)
            .lookupSource(LookupSource.WALMART_WEBVIEW)
            .lookupError(null)
            .matchCandidatesJson("[{\"aisle\":\"A12\"}]")
            .build();
    when(itemRepository.getById("item-1")).thenReturn(existing);

    CompletableFuture<ListItem> future = useCase.mark("item-1", null, null);
    ListItem result = future.get();

    assertEquals(LookupStatus.NOT_FOUND, result.getLookupStatus());
    assertNull(result.getAisle());
    assertNull(result.getBay());
    assertNull(result.getMatchedProductName());
    assertNull(result.getMatchedProductUrl());
    assertNull(result.getMatchConfidence());
    assertNull(result.getLookupSource());
    assertNull(result.getMatchCandidatesJson());
    assertEquals("milk", result.getRawText()); // rawText never overwritten
    verify(cacheRepository).deleteByStoreAndQuery("store-1", "milk");
    verify(rejectionRepository).reject(any(RejectedAisleResult.class));
    verify(applyManualAisleUseCase, never()).applyToExisting(any(), anyString(), anyString());
  }

  @Test
  public void correctionSavesAsManualAndWritesCacheRow() throws Exception {
    ListItem existing =
        ListItem.builder()
            .id("item-1")
            .listId("list-1")
            .storeId("store-1")
            .rawText("milk")
            .displayName("milk")
            .normalizedText("milk")
            .targetDate(LocalDate.of(2026, 11, 12))
            .aisle("A12")
            .bay("3")
            .matchedProductName("Milk")
            .matchedProductUrl("https://example.com/milk")
            .matchConfidence(0.9f)
            .lookupStatus(LookupStatus.FOUND)
            .lookupSource(LookupSource.WALMART_WEBVIEW)
            .lookupError(null)
            .matchCandidatesJson("[{\"aisle\":\"A12\"}]")
            .build();
    ListItem corrected =
        ListItem.builder()
            .id("item-1")
            .listId("list-1")
            .storeId("store-1")
            .rawText("milk")
            .displayName("milk")
            .normalizedText("milk")
            .targetDate(LocalDate.of(2026, 11, 12))
            .aisle("B4")
            .bay("2")
            .lookupStatus(LookupStatus.FOUND)
            .lookupSource(LookupSource.MANUAL)
            .build();
    when(itemRepository.getById("item-1")).thenReturn(existing);
    when(applyManualAisleUseCase.applyToExisting(existing, "B4", "2")).thenReturn(corrected);

    CompletableFuture<ListItem> future = useCase.mark("item-1", "B4", "2");
    ListItem result = future.get();

    assertEquals("B4", result.getAisle());
    assertEquals("2", result.getBay());
    assertEquals(LookupSource.MANUAL, result.getLookupSource());
    assertNull(result.getMatchedProductName()); // stale match cleared
    assertNull(result.getMatchConfidence());
    verify(cacheRepository).deleteByStoreAndQuery("store-1", "milk");
    verify(rejectionRepository).reject(any(RejectedAisleResult.class));
    verify(applyManualAisleUseCase).applyToExisting(existing, "B4", "2");
  }

  @Test
  public void noReportedResultMeansNoRejectionRecorded() throws Exception {
    ListItem existing =
        ListItem.builder()
            .id("item-1")
            .listId("list-1")
            .storeId("store-1")
            .rawText("milk")
            .displayName("milk")
            .normalizedText("milk")
            .targetDate(LocalDate.of(2026, 11, 12))
            .aisle(null)
            .bay(null)
            .matchedProductName(null)
            .matchedProductUrl(null)
            .matchConfidence(null)
            .lookupStatus(LookupStatus.NOT_FOUND)
            .lookupSource(null)
            .lookupError("not found")
            .matchCandidatesJson(null)
            .build();
    when(itemRepository.getById("item-1")).thenReturn(existing);

    CompletableFuture<ListItem> future = useCase.mark("item-1", null, null);
    future.get();

    verify(rejectionRepository, never()).reject(any(RejectedAisleResult.class));
    // Cache row is invalidated whenever mark-incorrect is invoked (spec: invalidates shared cache
    // row).
    verify(cacheRepository).deleteByStoreAndQuery("store-1", "milk");
    verify(applyManualAisleUseCase, never()).applyToExisting(any(), anyString(), anyString());
  }

  @Test
  public void rejectionContainsExpectedFingerprintFields() throws Exception {
    ListItem existing =
        ListItem.builder()
            .id("item-1")
            .listId("list-1")
            .storeId("store-1")
            .rawText("milk")
            .displayName("milk")
            .normalizedText("milk")
            .targetDate(LocalDate.of(2026, 11, 12))
            .aisle("A12")
            .bay("3")
            .matchedProductName("Whole Milk")
            .matchedProductUrl(null)
            .matchConfidence(null)
            .lookupStatus(LookupStatus.FOUND)
            .lookupSource(LookupSource.WALMART_WEBVIEW)
            .lookupError(null)
            .matchCandidatesJson(null)
            .build();
    when(itemRepository.getById("item-1")).thenReturn(existing);

    useCase.mark("item-1", null, null).get();

    ArgumentCaptor<RejectedAisleResult> captor = ArgumentCaptor.forClass(RejectedAisleResult.class);
    verify(rejectionRepository).reject(captor.capture());
    RejectedAisleResult rejection = captor.getValue();
    assertEquals("store-1", rejection.getStoreId());
    assertEquals("milk", rejection.getNormalizedQuery());
    assertEquals(
        AisleResultFingerprint.of("store-1", "milk", "A12", "3", "Whole Milk"),
        rejection.getFingerprint());
    assertEquals(clock.nowMillis(), rejection.getRejectedAt());
    assertEquals(RejectedAisleResult.expiresAt(clock.nowMillis()), rejection.getExpiresAt());
  }
}
