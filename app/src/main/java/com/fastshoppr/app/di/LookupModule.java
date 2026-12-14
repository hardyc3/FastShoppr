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

import com.fastshoppr.app.data.remote.lookup.LookupConfig;
import com.fastshoppr.app.data.remote.lookup.RateLimiter;
import com.fastshoppr.app.data.remote.lookup.RetailHttpLookupService;
import com.fastshoppr.app.data.remote.lookup.RetailSiteConfig;
import com.fastshoppr.app.data.remote.walmart.WalmartWebViewLookupService;
import com.fastshoppr.app.domain.lookup.StoreLookupService;
import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import dagger.multibindings.IntoSet;
import java.util.concurrent.ExecutorService;
import javax.inject.Named;
import javax.inject.Singleton;
import okhttp3.OkHttpClient;

@Module
@InstallIn(SingletonComponent.class)
public abstract class LookupModule {

  @Binds
  @IntoSet
  abstract StoreLookupService bindWalmartLookupService(WalmartWebViewLookupService service);

  @Provides
  @Singleton
  @IntoSet
  static StoreLookupService provideSmithsLookupService(
      OkHttpClient client,
      @Named("lookup") ExecutorService executor,
      RateLimiter rateLimiter,
      LookupConfig config) {
    return new RetailHttpLookupService(
        client, executor, rateLimiter, config, RetailSiteConfig.SMITHS);
  }
}
