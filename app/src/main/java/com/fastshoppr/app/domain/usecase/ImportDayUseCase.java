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

import com.fastshoppr.app.domain.error.InvalidExchangeFileException;
import com.fastshoppr.app.domain.format.ExchangeGzipCodec;
import com.fastshoppr.app.domain.format.ExchangeJsonCodec;
import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ImportPlan;
import com.fastshoppr.app.domain.model.ImportResult;
import com.fastshoppr.app.domain.port.DefaultListNameProvider;
import com.fastshoppr.app.domain.repository.ListExchangeRepository;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import javax.inject.Inject;

/** Parses an exchange file and drives the preview then confirm import flow. */
public final class ImportDayUseCase {

  private final ListExchangeRepository exchangeRepository;
  private final DefaultListNameProvider listNameProvider;
  private final ExecutorService executor;

  @Inject
  public ImportDayUseCase(
      ListExchangeRepository exchangeRepository,
      DefaultListNameProvider listNameProvider,
      ExecutorService executor) {
    this.exchangeRepository = exchangeRepository;
    this.listNameProvider = listNameProvider;
    this.executor = executor;
  }

  public CompletableFuture<ExportDay> parse(byte[] compressedPayload) {
    return CompletableFuture.supplyAsync(() -> parsePayload(compressedPayload), executor);
  }

  public CompletableFuture<ImportPlan> preview(
      ExportDay incoming, LocalDate targetDate, Set<String> selectedStoreIds) {
    return CompletableFuture.supplyAsync(
        () -> {
          ExportDay valid = requireValid(incoming);
          return exchangeRepository.planImport(valid, requireDate(targetDate), selectedStoreIds);
        },
        executor);
  }

  public CompletableFuture<ImportResult> apply(
      ExportDay incoming, LocalDate targetDate, Set<String> selectedStoreIds) {
    return CompletableFuture.supplyAsync(
        () -> {
          ExportDay valid = requireValid(incoming);
          return exchangeRepository.commitImport(
              valid,
              requireDate(targetDate),
              listNameProvider.scheduledListName(targetDate),
              selectedStoreIds);
        },
        executor);
  }

  private static ExportDay parsePayload(byte[] compressedPayload) {
    if (compressedPayload == null || compressedPayload.length == 0) {
      throw new InvalidExchangeFileException("File is empty");
    }
    if (!ExchangeGzipCodec.isGzip(compressedPayload)) {
      // Reject plain Phase 13 JSON explicitly.
      String asText = maybeUtf8(compressedPayload);
      if (asText != null && asText.trim().startsWith("{")) {
        throw new InvalidExchangeFileException("This file uses an older format. Export again.");
      }
      throw new InvalidExchangeFileException("File is not a supported FastShoppr export");
    }
    String json = ExchangeGzipCodec.decompress(compressedPayload);
    return ExchangeJsonCodec.fromJson(json);
  }

  private static String maybeUtf8(byte[] bytes) {
    if (bytes.length > 256 * 1024) {
      return null;
    }
    try {
      return new String(bytes, StandardCharsets.UTF_8);
    } catch (RuntimeException error) {
      return null;
    }
  }

  private static ExportDay requireValid(ExportDay incoming) {
    if (incoming == null) {
      throw new InvalidExchangeFileException("No shopping day was loaded");
    }
    incoming.validate();
    return incoming;
  }

  private static LocalDate requireDate(LocalDate date) {
    return Objects.requireNonNull(date, "targetDate");
  }
}
