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
package com.fastshoppr.app.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

public final class SingleEventTest {

  @Test
  public void deliversContentOnlyOnce() {
    SingleEvent<String> event = new SingleEvent<>("value");

    assertEquals("value", event.getContentIfNotHandled());
    assertNull(event.getContentIfNotHandled());
  }

  @Test
  public void concurrentReadersObserveExactlyOneDelivery() throws Exception {
    SingleEvent<String> event = new SingleEvent<>("value");
    int readers = 8;
    ExecutorService pool = Executors.newFixedThreadPool(readers);
    CountDownLatch start = new CountDownLatch(1);
    AtomicInteger deliveries = new AtomicInteger();
    try {
      @SuppressWarnings("unchecked")
      Future<Void>[] futures = new Future[readers];
      for (int index = 0; index < readers; index++) {
        futures[index] = pool.submit(() -> awaitAndDeliver(start, event, deliveries));
      }
      start.countDown();
      for (Future<Void> future : futures) {
        future.get(5, TimeUnit.SECONDS);
      }
    } finally {
      pool.shutdownNow();
    }

    assertTrue(deliveries.get() <= 1);
    assertEquals(1, deliveries.get());
  }

  private static Void awaitAndDeliver(
      CountDownLatch start, SingleEvent<String> event, AtomicInteger deliveries)
      throws InterruptedException {
    start.await();
    if (event.getContentIfNotHandled() != null) {
      deliveries.incrementAndGet();
    }
    return null;
  }
}
