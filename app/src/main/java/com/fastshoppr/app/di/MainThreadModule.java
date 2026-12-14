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

import android.content.Context;
import androidx.core.content.ContextCompat;
import com.fastshoppr.app.data.concurrent.AndroidMainThreadScheduler;
import com.fastshoppr.app.domain.concurrent.MainThreadExecutor;
import com.fastshoppr.app.domain.concurrent.MainThreadScheduler;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;
import java.util.concurrent.Executor;
import javax.inject.Singleton;

@Module
@InstallIn(SingletonComponent.class)
public final class MainThreadModule {

  private MainThreadModule() {}

  @Provides
  @Singleton
  static MainThreadExecutor provideMainThreadExecutor(@ApplicationContext Context context) {
    Executor mainExecutor = ContextCompat.getMainExecutor(context);
    return mainExecutor::execute;
  }

  @Provides
  @Singleton
  static MainThreadScheduler provideMainThreadScheduler() {
    return new AndroidMainThreadScheduler();
  }
}
