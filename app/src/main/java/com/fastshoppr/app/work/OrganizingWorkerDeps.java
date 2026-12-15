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
package com.fastshoppr.app.work;

import android.content.Context;
import com.fastshoppr.app.domain.repository.AisleLookupRepository;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.time.Clock;
import dagger.hilt.EntryPoint;
import dagger.hilt.InstallIn;
import dagger.hilt.android.EntryPointAccessors;
import dagger.hilt.components.SingletonComponent;
import java.util.concurrent.ExecutorService;

public final class OrganizingWorkerDeps {

  @EntryPoint
  @InstallIn(SingletonComponent.class)
  public interface Deps {
    ListItemRepository listItemRepository();

    StoreRepository storeRepository();

    AisleLookupRepository aisleLookupRepository();

    Clock clock();

    ExecutorService executor();

    NotificationHelper notificationHelper();

    OrganizingProgressStore progressStore();

    OrganizingScheduler scheduler();
  }

  public static Deps get(Context context) {
    return EntryPointAccessors.fromApplication(context.getApplicationContext(), Deps.class);
  }

  private OrganizingWorkerDeps() {}
}
