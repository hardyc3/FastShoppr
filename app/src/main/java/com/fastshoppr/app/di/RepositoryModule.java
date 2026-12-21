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

import com.fastshoppr.app.data.repository.AisleCacheRepositoryImpl;
import com.fastshoppr.app.data.repository.AisleLookupRepositoryImpl;
import com.fastshoppr.app.data.repository.AisleSignRepositoryImpl;
import com.fastshoppr.app.data.repository.CaptureRepositoryImpl;
import com.fastshoppr.app.data.repository.ListExchangeRepositoryImpl;
import com.fastshoppr.app.data.repository.ListItemRepositoryImpl;
import com.fastshoppr.app.data.repository.RejectedAisleResultRepositoryImpl;
import com.fastshoppr.app.data.repository.ScheduleRepositoryImpl;
import com.fastshoppr.app.data.repository.SelectedStoreRepositoryImpl;
import com.fastshoppr.app.data.repository.SettingsRepositoryImpl;
import com.fastshoppr.app.data.repository.ShoppingListRepositoryImpl;
import com.fastshoppr.app.data.repository.StoreRepositoryImpl;
import com.fastshoppr.app.data.repository.UserDataRepositoryImpl;
import com.fastshoppr.app.domain.port.OrganizingWorkCanceller;
import com.fastshoppr.app.domain.repository.AisleCacheRepository;
import com.fastshoppr.app.domain.repository.AisleLookupRepository;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.fastshoppr.app.domain.repository.CaptureRepository;
import com.fastshoppr.app.domain.repository.ListExchangeRepository;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.RejectedAisleResultRepository;
import com.fastshoppr.app.domain.repository.ScheduleRepository;
import com.fastshoppr.app.domain.repository.SelectedStoreRepository;
import com.fastshoppr.app.domain.repository.SettingsRepository;
import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.repository.UserDataRepository;
import com.fastshoppr.app.work.OrganizingScheduler;
import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import javax.inject.Singleton;

@Module
@InstallIn(SingletonComponent.class)
public abstract class RepositoryModule {

  @Binds
  @Singleton
  abstract ShoppingListRepository bindShoppingListRepository(
      ShoppingListRepositoryImpl implementation);

  @Binds
  @Singleton
  abstract ListItemRepository bindListItemRepository(ListItemRepositoryImpl implementation);

  @Binds
  @Singleton
  abstract ListExchangeRepository bindListExchangeRepository(
      ListExchangeRepositoryImpl implementation);

  @Binds
  @Singleton
  abstract StoreRepository bindStoreRepository(StoreRepositoryImpl implementation);

  @Binds
  @Singleton
  abstract ScheduleRepository bindScheduleRepository(ScheduleRepositoryImpl implementation);

  @Binds
  @Singleton
  abstract CaptureRepository bindCaptureRepository(CaptureRepositoryImpl implementation);

  @Binds
  @Singleton
  abstract AisleCacheRepository bindAisleCacheRepository(AisleCacheRepositoryImpl implementation);

  @Binds
  @Singleton
  abstract AisleLookupRepository bindAisleLookupRepository(
      AisleLookupRepositoryImpl implementation);

  @Binds
  @Singleton
  abstract AisleSignRepository bindAisleSignRepository(AisleSignRepositoryImpl implementation);

  @Binds
  @Singleton
  abstract RejectedAisleResultRepository bindRejectedAisleResultRepository(
      RejectedAisleResultRepositoryImpl implementation);

  @Binds
  @Singleton
  abstract SettingsRepository bindSettingsRepository(SettingsRepositoryImpl implementation);

  @Binds
  @Singleton
  abstract UserDataRepository bindUserDataRepository(UserDataRepositoryImpl implementation);

  @Binds
  @Singleton
  abstract SelectedStoreRepository bindSelectedStoreRepository(
      SelectedStoreRepositoryImpl implementation);

  @Binds
  @Singleton
  abstract OrganizingWorkCanceller bindOrganizingWorkCanceller(OrganizingScheduler implementation);
}
