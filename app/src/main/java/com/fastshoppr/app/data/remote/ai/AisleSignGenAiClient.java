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
import java.util.concurrent.CompletableFuture;

/** ML Kit GenAI boundary for aisle-sign inference. */
public interface AisleSignGenAiClient {

  CompletableFuture<AiAvailability> availability();

  CompletableFuture<String> generate(String systemInstruction, String prompt, int maxOutputTokens);

  void close();
}
