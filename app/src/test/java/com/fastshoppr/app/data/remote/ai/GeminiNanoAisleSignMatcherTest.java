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

import static org.junit.Assert.assertTrue;

import com.fastshoppr.app.domain.ai.AisleSignOutputValidator;
import com.fastshoppr.app.domain.ai.AisleSignPromptBuilder;
import com.fastshoppr.app.domain.model.AiAvailability;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.AisleSignMatch;
import com.google.gson.Gson;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;

public final class GeminiNanoAisleSignMatcherTest {

  @Test
  public void validatesModelOutputAgainstConfirmedSignsAndClosesClient() {
    FakeClient client = new FakeClient();
    client.output = "{\"aisle\":\"12\",\"confidence\":0.9,\"signId\":\"sign-1\"}";
    GeminiNanoAisleSignMatcher matcher = matcher(client);

    AisleSignMatch match = matcher.match("milk", List.of(sign())).join();

    assertTrue(match instanceof AisleSignMatch.Matched);
    assertTrue(((AisleSignMatch.Matched) match).aiGenerated());
    matcher.close();
    assertTrue(client.closed.get());
  }

  @Test
  public void invalidOrMalformedOutputIsUnavailableForDeterministicFallback() {
    FakeClient client = new FakeClient();
    client.output = "{\"aisle\":\"99\",\"confidence\":0.9,\"signId\":\"sign-1\"}";
    GeminiNanoAisleSignMatcher matcher = matcher(client);

    assertTrue(matcher.match("milk", List.of(sign())).join() instanceof AisleSignMatch.Unavailable);
    matcher.close();
  }

  @Test
  public void exposesQuotaAvailabilityWithoutStartingGeneration() {
    FakeClient client = new FakeClient();
    client.availability = new AiAvailability.QuotaExceeded();
    GeminiNanoAisleSignMatcher matcher = matcher(client);

    assertTrue(matcher.availability().join() instanceof AiAvailability.QuotaExceeded);
    assertTrue(client.generated == null);
    matcher.close();
  }

  @Test
  public void closeCancelsPendingInferenceAndDropsItsResult() {
    FakeClient client = new FakeClient();
    GeminiNanoAisleSignMatcher matcher = matcher(client);
    CompletableFuture<AisleSignMatch> result = matcher.match("milk", List.of(sign()));

    matcher.close();

    assertTrue(result.isCancelled());
    assertTrue(client.generated.isCancelled());
    assertTrue(client.closed.get());
  }

  private static GeminiNanoAisleSignMatcher matcher(FakeClient client) {
    Gson gson = new Gson();
    return new GeminiNanoAisleSignMatcher(
        client, new AisleSignPromptBuilder(gson), new AisleSignOutputValidator(gson));
  }

  private static AisleSign sign() {
    return new AisleSign(
        "sign-1", "store-1", "milk", List.of("milk"), "12", null, 0.9f, 1, 1, null);
  }

  private static final class FakeClient implements AisleSignGenAiClient {
    private final AtomicBoolean closed = new AtomicBoolean();
    private AiAvailability availability = new AiAvailability.Available();
    private String output;
    private CompletableFuture<String> generated;

    @Override
    public CompletableFuture<AiAvailability> availability() {
      return CompletableFuture.completedFuture(availability);
    }

    @Override
    public CompletableFuture<String> generate(
        String systemInstruction, String prompt, int maxOutputTokens) {
      if (output != null) {
        return CompletableFuture.completedFuture(output);
      }
      generated = new CompletableFuture<>();
      return generated;
    }

    @Override
    public void close() {
      closed.set(true);
      if (generated != null) {
        generated.cancel(true);
      }
    }
  }
}
