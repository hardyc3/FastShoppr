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

import com.fastshoppr.app.domain.model.AiAvailability;
import com.google.mlkit.genai.common.FeatureStatus;
import com.google.mlkit.genai.common.GenAiException;
import com.google.mlkit.genai.prompt.Candidate;
import com.google.mlkit.genai.prompt.GenerateContentRequest;
import com.google.mlkit.genai.prompt.GenerateContentResponse;
import com.google.mlkit.genai.prompt.Generation;
import com.google.mlkit.genai.prompt.SystemInstruction;
import com.google.mlkit.genai.prompt.TextPart;
import com.google.mlkit.genai.prompt.java.GenerativeModelFutures;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import javax.inject.Inject;
import javax.inject.Singleton;

/** On-device ML Kit Prompt API client for Gemini Nano. */
@Singleton
public final class MlKitAisleSignGenAiClient implements AisleSignGenAiClient {

  private static final long STATUS_TIMEOUT_SECONDS = 20;
  private static final long GENERATE_TIMEOUT_SECONDS = 60;

  private final ExecutorService executor;
  private final AtomicReference<GenerativeModelFutures> model = new AtomicReference<>();
  private final Set<CompletableFuture<?>> inFlight = ConcurrentHashMap.newKeySet();

  @Inject
  public MlKitAisleSignGenAiClient(ExecutorService executor) {
    this.executor = executor;
  }

  @Override
  public CompletableFuture<AiAvailability> availability() {
    return track(
        CompletableFuture.supplyAsync(
            () -> {
              try {
                return mapStatus(
                    model().checkStatus().get(STATUS_TIMEOUT_SECONDS, TimeUnit.SECONDS));
              } catch (ExecutionException exception) {
                return mapError(exception.getCause());
              } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return new AiAvailability.Unavailable();
              } catch (TimeoutException | RuntimeException exception) {
                return new AiAvailability.Unavailable();
              }
            },
            executor));
  }

  @Override
  public CompletableFuture<String> generate(
      String systemInstruction, String prompt, int maxOutputTokens) {
    return track(
        CompletableFuture.supplyAsync(
            () -> {
              try {
                GenerateContentRequest.Builder request =
                    new GenerateContentRequest.Builder(
                        new SystemInstruction(systemInstruction), new TextPart(prompt));
                request.setTemperature(0f);
                request.setMaxOutputTokens(maxOutputTokens);
                GenerateContentResponse response =
                    model()
                        .generateContent(request.build())
                        .get(GENERATE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                List<Candidate> candidates = response.getCandidates();
                return candidates.isEmpty() ? null : candidates.get(0).getText();
              } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return null;
              } catch (ExecutionException | TimeoutException | RuntimeException exception) {
                return null;
              }
            },
            executor));
  }

  private <T> CompletableFuture<T> track(CompletableFuture<T> future) {
    inFlight.add(future);
    future.whenComplete((result, error) -> inFlight.remove(future));
    return future;
  }

  private GenerativeModelFutures model() {
    GenerativeModelFutures current = model.get();
    if (current != null) {
      return current;
    }
    GenerativeModelFutures created = GenerativeModelFutures.from(Generation.INSTANCE.getClient());
    if (model.compareAndSet(null, created)) {
      return created;
    }
    return model.get();
  }

  private static AiAvailability mapStatus(int status) {
    if (status == FeatureStatus.AVAILABLE) {
      return new AiAvailability.Available();
    }
    if (status == FeatureStatus.DOWNLOADABLE) {
      return new AiAvailability.Downloadable();
    }
    if (status == FeatureStatus.DOWNLOADING) {
      return new AiAvailability.Downloading();
    }
    return new AiAvailability.Unavailable();
  }

  private static AiAvailability mapError(Throwable error) {
    if (error instanceof GenAiException genAiException
        && (genAiException.getErrorCode() == GenAiException.ErrorCode.BUSY
            || genAiException.getErrorCode()
                == GenAiException.ErrorCode.PER_APP_BATTERY_USE_QUOTA_EXCEEDED)) {
      return new AiAvailability.QuotaExceeded();
    }
    return new AiAvailability.Unavailable();
  }

  @Override
  public void close() {
    for (CompletableFuture<?> future : inFlight) {
      future.cancel(true);
    }
    inFlight.clear();
    model.set(null);
  }
}
