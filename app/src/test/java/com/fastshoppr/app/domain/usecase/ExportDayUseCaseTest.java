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
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.openMocks;

import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ExportListItem;
import com.fastshoppr.app.domain.model.ExportedDay;
import com.fastshoppr.app.domain.repository.ListExchangeRepository;
import com.fastshoppr.app.testing.DirectExecutorService;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.Mock;

public final class ExportDayUseCaseTest {

  private static final Set<String> ITEM_FIELDS =
      Set.of(
          "rawText",
          "displayName",
          "normalizedText",
          "storeId",
          "targetDate",
          "quantity",
          "aisle",
          "bay",
          "matchedProductName",
          "isChecked");

  @Rule public final TemporaryFolder temporaryFolder = new TemporaryFolder();

  @Mock private ListExchangeRepository repository;

  private AutoCloseable mocks;
  private ExportDayUseCase useCase;

  @Before
  public void setUp() {
    mocks = openMocks(this);
    useCase = new ExportDayUseCase(repository, new DirectExecutorService());
  }

  @After
  public void tearDown() throws Exception {
    mocks.close();
  }

  @Test
  public void exportWritesOneFileWithOnlyAgreedItemFields() throws Exception {
    LocalDate day = LocalDate.of(2026, 12, 21);
    when(repository.loadDay(day)).thenReturn(dayWithItems());

    ExportedDay result = useCase.export(day, temporaryFolder.getRoot()).get();
    String json =
        new String(Files.readAllBytes(Path.of(result.absolutePath())), StandardCharsets.UTF_8);
    JsonObject root = JsonParser.parseString(json).getAsJsonObject();
    JsonObject item =
        root.getAsJsonArray("stores")
            .get(0)
            .getAsJsonObject()
            .getAsJsonArray("items")
            .get(0)
            .getAsJsonObject();

    assertEquals("2026-12-21", root.get("date").getAsString());
    assertEquals(ITEM_FIELDS, item.keySet());
    assertEquals("milk", item.get("rawText").getAsString());
    assertEquals(1, result.itemCount());
    assertEquals("fastshoppr-2026-12-21.json", result.fileName());
    assertTrue(Files.exists(Path.of(result.absolutePath())));
  }

  @Test
  public void exportEmptyDayStillCreatesValidFile() throws Exception {
    LocalDate day = LocalDate.of(2026, 12, 22);
    when(repository.loadDay(day)).thenReturn(ExportDay.of(day, List.of()));

    ExportedDay result = useCase.export(day, temporaryFolder.getRoot()).get();
    JsonObject root =
        JsonParser.parseString(
                new String(
                    Files.readAllBytes(Path.of(result.absolutePath())), StandardCharsets.UTF_8))
            .getAsJsonObject();

    assertEquals(0, result.itemCount());
    assertEquals(0, root.getAsJsonArray("stores").size());
  }

  @Test
  public void repeatedExportDoesNotOverwriteExistingFile() throws Exception {
    LocalDate day = LocalDate.of(2026, 12, 23);
    when(repository.loadDay(day)).thenReturn(dayWithItems());

    ExportedDay first = useCase.export(day, temporaryFolder.getRoot()).get();
    ExportedDay second = useCase.export(day, temporaryFolder.getRoot()).get();

    assertEquals("fastshoppr-2026-12-23.json", first.fileName());
    assertEquals("fastshoppr-2026-12-23-1.json", second.fileName());
  }

  private static ExportDay dayWithItems() {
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
                    "1",
                    "A29",
                    "3",
                    "Whole Milk",
                    false)));
    return ExportDay.of(LocalDate.of(2026, 12, 21), List.of(store));
  }
}
