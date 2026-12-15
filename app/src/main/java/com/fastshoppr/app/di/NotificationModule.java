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

import com.fastshoppr.app.domain.notification.ListCreationNotifier;
import com.fastshoppr.app.domain.notification.NotificationPermissionStatus;
import com.fastshoppr.app.work.ScheduleNotificationHelper;
import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import javax.inject.Singleton;

@Module
@InstallIn(SingletonComponent.class)
public abstract class NotificationModule {

  @Binds
  @Singleton
  abstract ListCreationNotifier bindListCreationNotifier(ScheduleNotificationHelper implementation);

  @Binds
  @Singleton
  abstract NotificationPermissionStatus bindNotificationPermissionStatus(
      ScheduleNotificationHelper.SystemPermissionStatus implementation);
}
