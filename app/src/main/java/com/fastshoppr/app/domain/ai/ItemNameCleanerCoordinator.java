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
package com.fastshoppr.app.domain.ai;

import com.fastshoppr.app.domain.model.AiAvailability;
import com.fastshoppr.app.domain.model.AiCleanupSource;
import com.fastshoppr.app.domain.model.CleanItemRequest;
import com.fastshoppr.app.domain.model.CleanItemResult;
import com.fastshoppr.app.domain.repository.SettingsRepository;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Chooses the on-device model when enabled and available, otherwise the deterministic rules
 * cleaner. The deterministic path is always available, so cleanup never blocks the user.
 */
@Singleton
public final class ItemNameCleanerCoordinator {

  private final ItemNameCleaner aiCleaner;
  private final RuleBasedItemNameCleaner rulesCleaner;
  private final SettingsRepository settingsRepository;

  @Inject
  public ItemNameCleanerCoordinator(
      ItemNameCleaner aiCleaner,
      RuleBasedItemNameCleaner rulesCleaner,
      SettingsRepository settingsRepository) {
    this.aiCleaner = aiCleaner;
    this.rulesCleaner = rulesCleaner;
    this.settingsRepository = settingsRepository;
  }

  public CompletableFuture<AiAvailability> availability() {
    return aiCleaner.availability();
  }

  public CompletableFuture<CleanupOutcome> clean(
      CleanItemRequest request, AiAvailability availability) {
    if (!settingsRepository.isAiCleanupEnabled()
        || !(availability instanceof AiAvailability.Available)) {
      return rules(request);
    }
    return aiCleaner
        .clean(request)
        .thenApply(result -> resolveOutcome(request, result))
        .exceptionally(error -> rulesOutcome(request));
  }

  private CleanupOutcome resolveOutcome(CleanItemRequest request, CleanItemResult result) {
    if (result instanceof CleanItemResult.Unavailable) {
      return rulesOutcome(request);
    }
    return new CleanupOutcome(result, AiCleanupSource.ON_DEVICE_AI);
  }

  private CleanupOutcome rulesOutcome(CleanItemRequest request) {
    return new CleanupOutcome(rulesCleaner.cleanText(request.getRawText()), AiCleanupSource.RULES);
  }

  public CompletableFuture<Void> downloadModel(Consumer<Long> progressBytes) {
    return aiCleaner.downloadModel(progressBytes);
  }

  public void close() {
    aiCleaner.close();
  }

  private CompletableFuture<CleanupOutcome> rules(CleanItemRequest request) {
    return CompletableFuture.completedFuture(
        new CleanupOutcome(rulesCleaner.cleanText(request.getRawText()), AiCleanupSource.RULES));
  }
}
