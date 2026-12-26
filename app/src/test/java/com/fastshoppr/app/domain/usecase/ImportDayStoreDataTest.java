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
import com.fastshoppr.app.domain.format.ExchangeGzipCodec;
import com.fastshoppr.app.domain.format.ExchangeJsonCodec;
import com.fastshoppr.app.domain.model.ExportAisleSign;
import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ExportListItem;
import com.fastshoppr.app.domain.model.ExportManualCache;
import com.fastshoppr.app.domain.model.ExportStore;
import com.fastshoppr.app.domain.model.ImportPlan;
import com.fastshoppr.app.domain.port.DefaultListNameProvider;
import com.fastshoppr.app.domain.repository.ListExchangeRepository;
import com.fastshoppr.app.testing.DirectExecutorService;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;

public final class ImportDayStoreDataTest {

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
  public void parseAcceptsCompressedStoreBundle() throws Exception {
    ExportDay payload = payloadWithStoreData();
    ExportDay parsed =
        useCase.parse(ExchangeGzipCodec.compress(ExchangeJsonCodec.toJson(payload))).get();
    assertEquals(1, parsed.stores.get(0).signs.size());
    assertEquals(1, parsed.stores.get(0).manualCache.size());
  }

  @Test
  public void parseRejectsPlainPhase13Json() {
    String json = ExchangeJsonCodec.toJson(payloadWithStoreData());
    ExecutionException error =
        assertThrows(
            ExecutionException.class,
            () -> useCase.parse(json.getBytes(java.nio.charset.StandardCharsets.UTF_8)).get());
    assertTrue(error.getCause() instanceof InvalidExchangeFileException);
  }

  @Test
  public void previewPassesSelectedStores() throws Exception {
    ExportDay payload = payloadWithStoreData();
    LocalDate target = LocalDate.of(2026, 12, 25);
    ImportPlan plan = new ImportPlan(payload.sourceDate(), target, List.of(), 0, 0, 0, 0);
    Set<String> selected = Set.of("0");
    when(repository.planImport(any(), eq(target), eq(selected))).thenReturn(plan);

    useCase.preview(payload, target, selected).get();
    verify(repository).planImport(payload, target, selected);
  }

  private static ExportDay payloadWithStoreData() {
    ExportDay.Store store =
        new ExportDay.Store(
            List.of(
                new ExportListItem(
                    "milk", "Milk", "milk", "2026-12-21", null, null, null, null, false)),
            new ExportStore("Corner", "CUSTOM", true, false, false, null, null, null, null),
            List.of(new ExportAisleSign("A1", null, "A1 MILK", "[\"milk\"]", 0.9f)),
            List.of(new ExportManualCache("milk", "A1", null, "Milk", null, 1.0f)));
    return ExportDay.of(LocalDate.of(2026, 12, 21), List.of(store));
  }
}
