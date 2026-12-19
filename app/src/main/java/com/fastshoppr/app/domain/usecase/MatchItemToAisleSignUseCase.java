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

import com.fastshoppr.app.domain.ai.AisleSignMatcher;
import com.fastshoppr.app.domain.ai.DeterministicAisleSignMatcher;
import com.fastshoppr.app.domain.model.AiAvailability;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.AisleSignMatch;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.fastshoppr.app.domain.repository.SettingsRepository;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.inject.Inject;

/**
 * Matches an item to a store's confirmed aisle-sign corpus. Sign lookup is gated by {@code
 * sign_lookup_enabled}; AI matching additionally requires {@code aisle_sign_ai_enabled}, a
 * foreground screen, and an available model, otherwise deterministic matching runs.
 */
public final class MatchItemToAisleSignUseCase {

  private final AisleSignRepository signRepository;
  private final AisleSignMatcher aiMatcher;
  private final DeterministicAisleSignMatcher deterministicMatcher;
  private final SettingsRepository settingsRepository;

  @Inject
  public MatchItemToAisleSignUseCase(
      AisleSignRepository signRepository,
      AisleSignMatcher aiMatcher,
      DeterministicAisleSignMatcher deterministicMatcher,
      SettingsRepository settingsRepository) {
    this.signRepository = signRepository;
    this.aiMatcher = aiMatcher;
    this.deterministicMatcher = deterministicMatcher;
    this.settingsRepository = settingsRepository;
  }

  public CompletableFuture<AisleSignMatch> match(
      String itemText, String storeId, boolean foreground) {
    if (!settingsRepository.isSignLookupEnabled()) {
      return CompletableFuture.completedFuture(new AisleSignMatch.NoMatch());
    }
    List<AisleSign> signs = signRepository.getActiveByStore(storeId);
    return match(itemText, signs, foreground);
  }

  public boolean isSignLookupEnabled() {
    return settingsRepository.isSignLookupEnabled();
  }

  public CompletableFuture<AisleSignMatch> match(
      String itemText, List<AisleSign> signs, boolean foreground) {
    if (!settingsRepository.isSignLookupEnabled()) {
      return CompletableFuture.completedFuture(new AisleSignMatch.NoMatch());
    }
    if (signs.isEmpty()) {
      return CompletableFuture.completedFuture(new AisleSignMatch.NoMatch());
    }
    boolean useAi = settingsRepository.isAisleSignAiEnabled() && foreground;
    if (!useAi) {
      return CompletableFuture.completedFuture(deterministicMatcher.matchNow(itemText, signs));
    }
    return aiMatcher
        .availability()
        .thenCompose(availability -> matchWithAvailability(itemText, signs, availability))
        .thenApply(result -> fallbackWhenUnavailable(itemText, signs, result))
        .exceptionally(error -> deterministicMatcher.matchNow(itemText, signs));
  }

  private CompletableFuture<AisleSignMatch> matchWithAvailability(
      String itemText, List<AisleSign> signs, AiAvailability availability) {
    if (availability instanceof AiAvailability.Available) {
      return aiMatcher.match(itemText, signs);
    }
    return CompletableFuture.completedFuture(deterministicMatcher.matchNow(itemText, signs));
  }

  private AisleSignMatch fallbackWhenUnavailable(
      String itemText, List<AisleSign> signs, AisleSignMatch result) {
    if (result instanceof AisleSignMatch.Unavailable) {
      return deterministicMatcher.matchNow(itemText, signs);
    }
    return result;
  }

  public void cancel() {
    aiMatcher.close();
  }
}
