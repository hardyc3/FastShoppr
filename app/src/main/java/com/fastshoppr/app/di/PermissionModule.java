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

import com.fastshoppr.app.data.permission.AndroidPermissionStatus;
import com.fastshoppr.app.domain.port.PermissionRequester;
import com.fastshoppr.app.domain.port.PermissionStatus;
import com.fastshoppr.app.ui.common.FragmentPermissionLauncher;
import com.fastshoppr.app.ui.common.PermissionLauncherBinder;
import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import javax.inject.Singleton;

@Module
@InstallIn(SingletonComponent.class)
public abstract class PermissionModule {

  @Binds
  @Singleton
  abstract PermissionStatus bindPermissionStatus(AndroidPermissionStatus implementation);

  @Binds
  @Singleton
  abstract PermissionRequester bindPermissionRequester(FragmentPermissionLauncher implementation);

  @Binds
  @Singleton
  abstract PermissionLauncherBinder bindPermissionLauncherBinder(
      FragmentPermissionLauncher implementation);
}
