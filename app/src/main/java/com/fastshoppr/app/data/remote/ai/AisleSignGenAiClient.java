/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.data.remote.ai;

import com.fastshoppr.app.domain.model.AiAvailability;
import java.util.concurrent.CompletableFuture;

/** ML Kit GenAI boundary for aisle-sign inference. */
public interface AisleSignGenAiClient {

  CompletableFuture<AiAvailability> availability();

  CompletableFuture<String> generate(String systemInstruction, String prompt, int maxOutputTokens);

  void close();
}
