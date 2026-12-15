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

import com.fastshoppr.app.data.capture.CaptureImageStore;
import com.fastshoppr.app.data.remote.storelocator.BranchPageExtractor;
import com.fastshoppr.app.data.text.AndroidDefaultListNameProvider;
import com.fastshoppr.app.domain.port.AppRuntimeResetter;
import com.fastshoppr.app.domain.port.BranchPageParser;
import com.fastshoppr.app.domain.port.CaptureImageStorage;
import com.fastshoppr.app.domain.port.DefaultListNameProvider;
import com.fastshoppr.app.domain.port.OrganizingRuntime;
import com.fastshoppr.app.domain.port.ScheduleCheckTrigger;
import com.fastshoppr.app.work.AppRuntimeResetterImpl;
import com.fastshoppr.app.work.OrganizingScheduler;
import com.fastshoppr.app.work.ScheduleWorkerScheduler;
import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import javax.inject.Singleton;

@Module
@InstallIn(SingletonComponent.class)
public abstract class RuntimeModule {

  @Binds
  @Singleton
  abstract OrganizingRuntime bindOrganizingRuntime(OrganizingScheduler implementation);

  @Binds
  @Singleton
  abstract ScheduleCheckTrigger bindScheduleCheckTrigger(ScheduleWorkerScheduler implementation);

  @Binds
  @Singleton
  abstract AppRuntimeResetter bindAppRuntimeResetter(AppRuntimeResetterImpl implementation);

  @Binds
  @Singleton
  abstract BranchPageParser bindBranchPageParser(BranchPageExtractor implementation);

  @Binds
  @Singleton
  abstract CaptureImageStorage bindCaptureImageStorage(CaptureImageStore implementation);

  @Binds
  @Singleton
  abstract DefaultListNameProvider bindDefaultListNameProvider(
      AndroidDefaultListNameProvider implementation);
}
