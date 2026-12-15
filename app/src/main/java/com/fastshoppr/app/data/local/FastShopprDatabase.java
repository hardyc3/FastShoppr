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
package com.fastshoppr.app.data.local;

import androidx.room.Database;
import androidx.room.RoomDatabase;
import com.fastshoppr.app.data.local.dao.AisleCacheDao;
import com.fastshoppr.app.data.local.dao.AisleSignDao;
import com.fastshoppr.app.data.local.dao.CaptureSessionDao;
import com.fastshoppr.app.data.local.dao.ListItemDao;
import com.fastshoppr.app.data.local.dao.RejectedAisleResultDao;
import com.fastshoppr.app.data.local.dao.ShoppingListDao;
import com.fastshoppr.app.data.local.dao.ShoppingScheduleDao;
import com.fastshoppr.app.data.local.dao.StoreDao;
import com.fastshoppr.app.data.local.dao.UserDataDao;
import com.fastshoppr.app.data.local.entity.AisleCacheEntity;
import com.fastshoppr.app.data.local.entity.AisleSignEntity;
import com.fastshoppr.app.data.local.entity.CaptureSessionEntity;
import com.fastshoppr.app.data.local.entity.ListItemEntity;
import com.fastshoppr.app.data.local.entity.RejectedAisleResultEntity;
import com.fastshoppr.app.data.local.entity.ShoppingListEntity;
import com.fastshoppr.app.data.local.entity.ShoppingScheduleEntity;
import com.fastshoppr.app.data.local.entity.StoreEntity;

@Database(
    entities = {
      StoreEntity.class,
      ShoppingListEntity.class,
      ListItemEntity.class,
      CaptureSessionEntity.class,
      ShoppingScheduleEntity.class,
      AisleCacheEntity.class,
      AisleSignEntity.class,
      RejectedAisleResultEntity.class
    },
    version = 9,
    exportSchema = true)
public abstract class FastShopprDatabase extends RoomDatabase {

  public static final String NAME = "fastshoppr.db";

  public abstract StoreDao storeDao();

  public abstract ShoppingListDao shoppingListDao();

  public abstract ListItemDao listItemDao();

  public abstract CaptureSessionDao captureSessionDao();

  public abstract ShoppingScheduleDao shoppingScheduleDao();

  public abstract AisleCacheDao aisleCacheDao();

  public abstract AisleSignDao aisleSignDao();

  public abstract RejectedAisleResultDao rejectedAisleResultDao();

  public abstract UserDataDao userDataDao();
}
