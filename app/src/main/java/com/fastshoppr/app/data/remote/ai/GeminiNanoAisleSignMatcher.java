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
package com.fastshoppr.app.data.remote.ai;

import com.fastshoppr.app.domain.ai.AisleSignMatcher;
import com.fastshoppr.app.domain.ai.AisleSignOutputValidator;
import com.fastshoppr.app.domain.ai.AisleSignPromptBuilder;
import com.fastshoppr.app.domain.model.AiAvailability;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.AisleSignMatch;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import javax.inject.Singleton;

/** Foreground-only Gemini Nano matcher restricted to the supplied confirmed sign rows. */
@Singleton
public final class GeminiNanoAisleSignMatcher implements AisleSignMatcher {

  private static final int MAX_OUTPUT_TOKENS = 128;

  private final AisleSignGenAiClient client;
  private final AisleSignPromptBuilder promptBuilder;
  private final AisleSignOutputValidator validator;
  private final Set<CompletableFuture<?>> inFlight = ConcurrentHashMap.newKeySet();

  @Inject
  public GeminiNanoAisleSignMatcher(
      AisleSignGenAiClient client,
      AisleSignPromptBuilder promptBuilder,
      AisleSignOutputValidator validator) {
    this.client = client;
    this.promptBuilder = promptBuilder;
    this.validator = validator;
  }

  @Override
  public CompletableFuture<AiAvailability> availability() {
    return track(client.availability().exceptionally(error -> new AiAvailability.Unavailable()));
  }

  @Override
  public CompletableFuture<AisleSignMatch> match(String itemText, List<AisleSign> signs) {
    CompletableFuture<AisleSignMatch> result = new CompletableFuture<>();
    List<AisleSign> boundedSigns =
        List.copyOf(signs.subList(0, Math.min(signs.size(), AisleSignPromptBuilder.MAX_SIGNS)));
    CompletableFuture<String> generated =
        client.generate(
            AisleSignPromptBuilder.SYSTEM_INSTRUCTION,
            promptBuilder.build(itemText, boundedSigns),
            MAX_OUTPUT_TOKENS);
    track(result);
    generated.whenComplete((output, error) -> completeMatch(result, output, error, boundedSigns));
    result.whenComplete((match, error) -> cancelGeneratedIfCancelled(result, generated));
    return result;
  }

  private void completeMatch(
      CompletableFuture<AisleSignMatch> result,
      String output,
      Throwable error,
      List<AisleSign> boundedSigns) {
    if (result.isCancelled()) {
      return;
    }
    if (error != null || output == null) {
      result.complete(new AisleSignMatch.Unavailable());
      return;
    }
    result.complete(validator.validate(output, boundedSigns));
  }

  private static void cancelGeneratedIfCancelled(
      CompletableFuture<AisleSignMatch> result, CompletableFuture<String> generated) {
    if (result.isCancelled()) {
      generated.cancel(true);
    }
  }

  private <T> CompletableFuture<T> track(CompletableFuture<T> future) {
    inFlight.add(future);
    future.whenComplete((result, error) -> inFlight.remove(future));
    return future;
  }

  @Override
  public void close() {
    for (CompletableFuture<?> future : inFlight) {
      future.cancel(true);
    }
    inFlight.clear();
    client.close();
  }
}
