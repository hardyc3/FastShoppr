/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.testing;

import com.fastshoppr.app.domain.lookup.StoreLookupRequest;
import com.fastshoppr.app.domain.lookup.StoreLookupResult;
import com.fastshoppr.app.domain.lookup.StoreLookupService;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.StoreBrand;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Fake store lookup that returns canned aisles so instrumentation tests need no live retailer. */
public final class FakeStoreLookupService implements StoreLookupService {

  private final StoreBrand brand;
  private final Map<String, String> aisleByRawText = new HashMap<>();

  public FakeStoreLookupService(StoreBrand brand) {
    this.brand = brand;
  }

  public void setAisle(String rawText, String aisle) {
    aisleByRawText.put(rawText, aisle);
  }

  @Override
  public StoreBrand getBrand() {
    return brand;
  }

  @Override
  public CompletableFuture<StoreLookupResult> lookup(StoreLookupRequest request) {
    String aisle = aisleByRawText.get(request.getRawText());
    if (aisle == null) {
      return CompletableFuture.completedFuture(
          new StoreLookupResult.NotFound("No fake aisle for " + request.getRawText()));
    }
    LookupSource source =
        brand == StoreBrand.WALMART ? LookupSource.WALMART_WEBVIEW : LookupSource.SMITHS_HTTP;
    return CompletableFuture.completedFuture(
        new StoreLookupResult.Found(aisle, null, "Fake product", null, 1.0f, source));
  }
}
