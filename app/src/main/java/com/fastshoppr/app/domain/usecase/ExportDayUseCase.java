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

import com.fastshoppr.app.domain.format.ExchangeJsonCodec;
import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ExportedDay;
import com.fastshoppr.app.domain.repository.ListExchangeRepository;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import javax.inject.Inject;

/** Builds one JSON file for a shopping day. Database and file work runs off the caller thread. */
public final class ExportDayUseCase {

  private final ListExchangeRepository exchangeRepository;
  private final ExecutorService executor;

  @Inject
  public ExportDayUseCase(ListExchangeRepository exchangeRepository, ExecutorService executor) {
    this.exchangeRepository = exchangeRepository;
    this.executor = executor;
  }

  public CompletableFuture<ExportedDay> export(LocalDate day, File exportDirectory) {
    return CompletableFuture.supplyAsync(() -> write(day, exportDirectory), executor);
  }

  private ExportedDay write(LocalDate day, File exportDirectory) {
    ExportDay payload = exchangeRepository.loadDay(day);
    String json = ExchangeJsonCodec.toJson(payload);
    try {
      Files.createDirectories(exportDirectory.toPath());
      File target = uniqueFile(exportDirectory, day);
      Files.write(
          target.toPath(),
          json.getBytes(StandardCharsets.UTF_8),
          StandardOpenOption.CREATE_NEW,
          StandardOpenOption.WRITE);
      return new ExportedDay(
          day, target.getName(), target.getAbsolutePath(), json, payload.itemCount());
    } catch (IOException error) {
      throw new IllegalStateException("Could not write export file", error);
    }
  }

  private static File uniqueFile(File directory, LocalDate day) {
    String base = "fastshoppr-" + day + ".json";
    File candidate = new File(directory, base);
    int suffix = 1;
    while (candidate.exists()) {
      candidate = new File(directory, "fastshoppr-" + day + "-" + suffix + ".json");
      suffix++;
    }
    return candidate;
  }
}
