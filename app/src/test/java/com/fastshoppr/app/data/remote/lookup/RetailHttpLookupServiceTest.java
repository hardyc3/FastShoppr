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
package com.fastshoppr.app.data.remote.lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fastshoppr.app.domain.error.AppError;
import com.fastshoppr.app.domain.lookup.StoreLookupRequest;
import com.fastshoppr.app.domain.lookup.StoreLookupResult;
import com.fastshoppr.app.domain.model.LookupSource;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.junit.Test;
import org.mockito.invocation.InvocationOnMock;

public class RetailHttpLookupServiceTest {

  private static final Store STORE =
      new Store(
          "s1",
          StoreBrand.SMITHS,
          "Smiths",
          "Payson",
          null,
          null,
          null,
          null,
          null,
          false,
          true,
          false,
          0L,
          0L);

  private static final StoreLookupRequest REQUEST =
      new StoreLookupRequest("milk", "Milk", "milk", STORE);

  private static final RetailSiteConfig SITE = RetailSiteConfig.SMITHS;

  private static ExecutorService synchronousExecutor() {
    ExecutorService executor = mock(ExecutorService.class);
    doAnswer(RetailHttpLookupServiceTest::runRunnable)
        .when(executor)
        .execute(any(Runnable.class));
    return executor;
  }

  private static OkHttpClient clientWith(String html, int code) throws Exception {
    OkHttpClient client = mock(OkHttpClient.class);
    Call call = mock(Call.class);
    Response response = mock(Response.class);
    ResponseBody body = mock(ResponseBody.class);
    doReturn(call).when(client).newCall(any(Request.class));
    doReturn(response).when(call).execute();
    doReturn(code).when(response).code();
    doReturn(code >= 200 && code < 300).when(response).isSuccessful();
    doReturn(body).when(response).body();
    doReturn(html).when(body).string();
    return client;
  }

  @Test
  public void lookupWhenConfigDisabledReturnsLookupNotFoundError() throws Exception {
    LookupConfig disabled = mock(LookupConfig.class);
    when(disabled.isRetailHttpEnabled()).thenReturn(false);
    RetailHttpLookupService service =
        new RetailHttpLookupService(
            mock(OkHttpClient.class),
            synchronousExecutor(),
            mock(RateLimiter.class),
            disabled,
            SITE);

    StoreLookupResult result = service.lookup(REQUEST).join();
    assertTrue(result instanceof StoreLookupResult.Error);
    assertTrue(((StoreLookupResult.Error) result).getError() instanceof AppError.LookupNotFound);
  }

  @Test
  public void blockedSearchPageReturnsBlocked() throws Exception {
    OkHttpClient client = clientWith("<html>access denied</html>", 200);
    RetailHttpLookupService service =
        new RetailHttpLookupService(
            client, synchronousExecutor(), mock(RateLimiter.class), new LookupConfig(), SITE);

    StoreLookupResult result = service.lookup(REQUEST).join();
    assertTrue(result instanceof StoreLookupResult.Blocked);
  }

  @Test
  public void searchPageWithoutMatchingProductReturnsNotFound() throws Exception {
    OkHttpClient client = clientWith("<html>no products here</html>", 200);
    RetailHttpLookupService service =
        new RetailHttpLookupService(
            client, synchronousExecutor(), mock(RateLimiter.class), new LookupConfig(), SITE);

    StoreLookupResult result = service.lookup(REQUEST).join();
    assertTrue(result instanceof StoreLookupResult.NotFound);
  }

  @Test
  public void blockedProductPageReturnsBlocked() throws Exception {
    OkHttpClient client = mock(OkHttpClient.class);
    Call call = mock(Call.class);
    Response searchResponse = mock(Response.class);
    ResponseBody searchBody = mock(ResponseBody.class);
    Response productResponse = mock(Response.class);
    ResponseBody productBody = mock(ResponseBody.class);
    AtomicInteger callCount = new AtomicInteger();
    doAnswer(inv -> nextCallResponse(callCount, searchResponse, productResponse))
        .when(call)
        .execute();
    doReturn(call).when(client).newCall(any(Request.class));
    doReturn(200).when(searchResponse).code();
    doReturn(true).when(searchResponse).isSuccessful();
    doReturn(searchBody).when(searchResponse).body();
    doReturn("<html><a href=\"https://www.smithsfoodanddrug.com/p/Milk/1\">Milk</a></html>")
        .when(searchBody)
        .string();
    doReturn(200).when(productResponse).code();
    doReturn(true).when(productResponse).isSuccessful();
    doReturn(productBody).when(productResponse).body();
    doReturn("<html>access denied</html>").when(productBody).string();

    RetailHttpLookupService service =
        new RetailHttpLookupService(
            client, synchronousExecutor(), mock(RateLimiter.class), new LookupConfig(), SITE);

    StoreLookupResult result = service.lookup(REQUEST).join();
    assertTrue(result instanceof StoreLookupResult.Blocked);
  }

  @Test
  public void productPageHttp403ReturnsBlocked() throws Exception {
    OkHttpClient client = clientWith4xx(403);
    RetailHttpLookupService service =
        new RetailHttpLookupService(
            client, synchronousExecutor(), mock(RateLimiter.class), new LookupConfig(), SITE);

    StoreLookupResult result = service.lookup(REQUEST).join();
    assertTrue(result instanceof StoreLookupResult.Blocked);
  }

  @Test
  public void productPageHttp429ReturnsBlocked() throws Exception {
    OkHttpClient client = clientWith4xx(429);
    RetailHttpLookupService service =
        new RetailHttpLookupService(
            client, synchronousExecutor(), mock(RateLimiter.class), new LookupConfig(), SITE);

    StoreLookupResult result = service.lookup(REQUEST).join();
    assertTrue(result instanceof StoreLookupResult.Blocked);
  }

  @Test
  public void networkErrorOnProductPageReturnsNetworkUnavailable() throws Exception {
    OkHttpClient client = mock(OkHttpClient.class);
    Call call = mock(Call.class);
    Response searchResponse = mock(Response.class);
    ResponseBody searchBody = mock(ResponseBody.class);
    AtomicInteger callCount = new AtomicInteger();
    doAnswer(inv -> nextCallOrThrow(callCount, searchResponse))
        .when(call)
        .execute();
    doReturn(call).when(client).newCall(any(Request.class));
    doReturn(200).when(searchResponse).code();
    doReturn(true).when(searchResponse).isSuccessful();
    doReturn(searchBody).when(searchResponse).body();
    doReturn("<html><a href=\"https://www.smithsfoodanddrug.com/p/Milk/1\">Milk</a></html>")
        .when(searchBody)
        .string();

    RetailHttpLookupService service =
        new RetailHttpLookupService(
            client, synchronousExecutor(), mock(RateLimiter.class), new LookupConfig(), SITE);

    StoreLookupResult result = service.lookup(REQUEST).join();
    assertTrue(result instanceof StoreLookupResult.Error);
    assertTrue(
        ((StoreLookupResult.Error) result).getError() instanceof AppError.NetworkUnavailable);
  }

  @Test
  public void successfulLookupReturnsFoundAisle() throws Exception {
    OkHttpClient client = mock(OkHttpClient.class);
    Call call = mock(Call.class);
    Response searchResponse = mock(Response.class);
    ResponseBody searchBody = mock(ResponseBody.class);
    Response productResponse = mock(Response.class);
    ResponseBody productBody = mock(ResponseBody.class);
    AtomicInteger callCount = new AtomicInteger();
    doAnswer(inv -> nextCallResponse(callCount, searchResponse, productResponse))
        .when(call)
        .execute();
    doReturn(call).when(client).newCall(any(Request.class));
    doReturn(200).when(searchResponse).code();
    doReturn(true).when(searchResponse).isSuccessful();
    doReturn(searchBody).when(searchResponse).body();
    doReturn("<html><a href=\"https://www.smithsfoodanddrug.com/p/Milk/1\">Milk</a></html>")
        .when(searchBody)
        .string();
    doReturn(200).when(productResponse).code();
    doReturn(true).when(productResponse).isSuccessful();
    doReturn(productBody).when(productResponse).body();
    doReturn("<html><p>Aisle A12 bay 3</p></html>").when(productBody).string();

    RetailHttpLookupService service =
        new RetailHttpLookupService(
            client, synchronousExecutor(), mock(RateLimiter.class), new LookupConfig(), SITE);

    StoreLookupResult result = service.lookup(REQUEST).join();
    assertTrue(result instanceof StoreLookupResult.Found);
    StoreLookupResult.Found found = (StoreLookupResult.Found) result;
    assertEquals("A12", found.getAisle());
    assertEquals(LookupSource.SMITHS_HTTP, found.getSource());
  }

  @Test
  public void rateLimiterIsAcquiredForProductPageFetch() throws Exception {
    RateLimiter limiter = mock(RateLimiter.class);
    OkHttpClient client =
        clientWith(
            "<html><a href=\"https://www.smithsfoodanddrug.com/p/Milk/1\">Milk</a></html>", 200);
    RetailHttpLookupService service =
        new RetailHttpLookupService(
            client, synchronousExecutor(), limiter, new LookupConfig(), SITE);

    service.lookup(REQUEST).join();
    verify(limiter, times(1)).acquire(StoreBrand.SMITHS);
  }

  @Test
  public void getBrandReturnsSiteBrand() throws Exception {
    OkHttpClient client = mock(OkHttpClient.class);
    RetailHttpLookupService service =
        new RetailHttpLookupService(
            client, synchronousExecutor(), mock(RateLimiter.class), new LookupConfig(), SITE);
    assertEquals(StoreBrand.SMITHS, service.getBrand());
  }

  private static OkHttpClient clientWith4xx(int code) throws Exception {
    OkHttpClient client = mock(OkHttpClient.class);
    Call call = mock(Call.class);
    Response searchResponse = mock(Response.class);
    ResponseBody searchBody = mock(ResponseBody.class);
    Response productResponse = mock(Response.class);
    AtomicInteger callCount = new AtomicInteger();
    doAnswer(inv -> nextCallResponse(callCount, searchResponse, productResponse))
        .when(call)
        .execute();
    doReturn(call).when(client).newCall(any(Request.class));
    doReturn(200).when(searchResponse).code();
    doReturn(true).when(searchResponse).isSuccessful();
    doReturn(searchBody).when(searchResponse).body();
    doReturn("<html><a href=\"https://www.smithsfoodanddrug.com/p/Milk/1\">Milk</a></html>")
        .when(searchBody)
        .string();
    doReturn(code).when(productResponse).code();
    doReturn(false).when(productResponse).isSuccessful();
    return client;
  }

  private static Object runRunnable(InvocationOnMock invocation) {
    invocation.getArgument(0, Runnable.class).run();
    return null;
  }

  private static Response nextCallResponse(
      AtomicInteger callCount, Response searchResponse, Response productResponse) {
    int c = callCount.getAndIncrement();
    return c == 0 ? searchResponse : productResponse;
  }

  private static Response nextCallOrThrow(AtomicInteger callCount, Response searchResponse)
      throws IOException {
    int c = callCount.getAndIncrement();
    if (c == 0) {
      return searchResponse;
    }
    throw new IOException("down");
  }
}
