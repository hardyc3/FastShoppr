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
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.openMocks;

import com.fastshoppr.app.domain.error.InvalidExchangeFileException;
import com.fastshoppr.app.domain.format.ExchangeJsonCodec;
import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ExportListItem;
import com.fastshoppr.app.domain.model.ImportPlan;
import com.fastshoppr.app.domain.model.ImportResult;
import com.fastshoppr.app.domain.port.DefaultListNameProvider;
import com.fastshoppr.app.domain.repository.ListExchangeRepository;
import com.fastshoppr.app.testing.DirectExecutorService;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ExecutionException;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;

public final class ImportDayUseCaseTest {

  @Mock private ListExchangeRepository repository;
  @Mock private DefaultListNameProvider listNameProvider;

  private AutoCloseable mocks;
  private ImportDayUseCase useCase;

  @Before
  public void setUp() {
    mocks = openMocks(this);
    useCase = new ImportDayUseCase(repository, listNameProvider, new DirectExecutorService());
  }

  @After
  public void tearDown() throws Exception {
    mocks.close();
  }

  @Test
  public void parseAcceptsValidJsonAndKeepsSourceDay() throws Exception {
    ExportDay payload = payload();

    ExportDay parsed = useCase.parse(ExchangeJsonCodec.toJson(payload)).get();

    assertEquals(LocalDate.of(2026, 12, 21), parsed.sourceDate());
    assertEquals(1, parsed.itemCount());
  }

  @Test
  public void parseRejectsMalformedJson() {
    ExecutionException error =
        assertThrows(ExecutionException.class, () -> useCase.parse("not json").get());

    assertTrue(error.getCause() instanceof InvalidExchangeFileException);
  }

  @Test
  public void parseRejectsMissingFields() {
    String json = "{\"date\":\"2026-12-21\",\"stores\":[{\"storeId\":\"s\",\"items\":[{}]}]}";

    ExecutionException error =
        assertThrows(ExecutionException.class, () -> useCase.parse(json).get());

    assertTrue(error.getCause() instanceof InvalidExchangeFileException);
  }

  @Test
  public void parseRejectsMissingDate() {
    String json = "{\"stores\":[]}";

    ExecutionException error =
        assertThrows(ExecutionException.class, () -> useCase.parse(json).get());

    assertTrue(error.getCause() instanceof InvalidExchangeFileException);
  }

  @Test
  public void parseRejectsOversizedOptionalField() {
    String longAisle = "A".repeat(40);
    String json =
        "{\"date\":\"2026-12-21\",\"stores\":[{\"storeId\":\"store-1\",\"items\":[{\"rawText\":\"milk\",\"displayName\":\"Milk\",\"normalizedText\":\"milk\",\"storeId\":\"store-1\",\"targetDate\":\"2026-12-21\",\"isChecked\":false,\"aisle\":\""
            + longAisle
            + "\"}]}]}";

    ExecutionException error =
        assertThrows(ExecutionException.class, () -> useCase.parse(json).get());

    assertTrue(error.getCause() instanceof InvalidExchangeFileException);
  }

  @Test
  public void previewAndApplyRetargetWithDefaultListName() throws Exception {
    ExportDay payload = payload();
    LocalDate target = LocalDate.of(2026, 12, 25);
    String listName = "Shopping list 2026-12-25";
    ImportPlan plan = new ImportPlan(payload.sourceDate(), target, List.of(), 0, 0, 0, 0);
    ImportResult result = new ImportResult(0, 0, true, 0);
    when(listNameProvider.scheduledListName(target)).thenReturn(listName);
    when(repository.planImport(any(), eq(target))).thenReturn(plan);
    when(repository.commitImport(any(), eq(target), eq(listName))).thenReturn(result);

    assertEquals(plan, useCase.preview(payload, target).get());
    assertEquals(result, useCase.apply(payload, target).get());
    verify(repository).planImport(payload, target);
    verify(repository).commitImport(payload, target, listName);
  }

  private static ExportDay payload() {
    ExportDay.Store store =
        new ExportDay.Store(
            "store-1",
            List.of(
                new ExportListItem(
                    "milk",
                    "Milk",
                    "milk",
                    "store-1",
                    "2026-12-21",
                    null,
                    "A29",
                    null,
                    null,
                    true)));
    return ExportDay.of(LocalDate.of(2026, 12, 21), List.of(store));
  }
}
