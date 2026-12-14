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
package com.fastshoppr.app.di;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.fastshoppr.app.data.remote.lookup.HttpRedirectPolicy;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import org.junit.Test;

public final class NetworkModuleTest {

  @Test
  public void keepsCallerSuppliedUserAgent() {
    Request request =
        new Request.Builder()
            .url("https://example.com")
            .header("User-Agent", "FastShoppr/1.0 (store locator)")
            .build();

    Request result = NetworkModule.withDefaultHeaders(request);

    assertEquals("FastShoppr/1.0 (store locator)", result.header("User-Agent"));
    assertEquals("en-US,en;q=0.9", result.header("Accept-Language"));
  }

  @Test
  public void addsDefaultUserAgentWhenAbsent() {
    Request request = new Request.Builder().url("https://example.com").build();

    Request result = NetworkModule.withDefaultHeaders(request);

    assertTrue(result.header("User-Agent").contains("FastShoppr"));
  }

  @Test
  public void clientDoesNotFollowRedirectsImplicitly() {
    OkHttpClient client = NetworkModule.provideOkHttpClient();

    assertFalse(client.followRedirects());
    assertFalse(client.followSslRedirects());
  }

  @Test
  public void allowsHttpsRedirectsWithinRetailerHostFamily() {
    HttpUrl start = HttpUrl.parse("https://www.smithsfoodanddrug.com/search?query=milk");
    assertTrue(HttpRedirectPolicy.isAllowed(start, start));
    assertTrue(
        HttpRedirectPolicy.isAllowed(start, HttpUrl.parse("https://smithsfoodanddrug.com/p/milk")));
    assertTrue(
        HttpRedirectPolicy.isAllowed(
            start, HttpUrl.parse("https://www.smithsfoodanddrug.com/p/milk")));
  }

  @Test
  public void rejectsHttpAndCrossHostRedirects() {
    HttpUrl start = HttpUrl.parse("https://www.smithsfoodanddrug.com/search?query=milk");
    assertFalse(
        HttpRedirectPolicy.isAllowed(
            start, HttpUrl.parse("http://www.smithsfoodanddrug.com/p/milk")));
    assertFalse(HttpRedirectPolicy.isAllowed(start, HttpUrl.parse("https://evil.example/p/milk")));
  }
}
