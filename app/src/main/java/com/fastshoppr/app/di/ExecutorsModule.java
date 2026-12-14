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

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.inject.Named;
import javax.inject.Singleton;

@Module
@InstallIn(SingletonComponent.class)
public final class ExecutorsModule {

  private ExecutorsModule() {}

  @Provides
  @Singleton
  static ExecutorService provideExecutorService() {
    return Executors.newFixedThreadPool(4);
  }

  /**
   * Dedicated pool for retailer network work. Keeping it separate prevents a lookup waiting on a
   * network future from occupying the same threads that the network future needs.
   */
  @Provides
  @Singleton
  @Named("lookup")
  static ExecutorService provideLookupExecutorService() {
    return Executors.newFixedThreadPool(2);
  }
}
