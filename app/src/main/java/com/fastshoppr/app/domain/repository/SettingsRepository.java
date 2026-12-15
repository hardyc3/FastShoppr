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
package com.fastshoppr.app.domain.repository;

import com.fastshoppr.app.domain.model.SortDirection;

public interface SettingsRepository {

  String getDefaultStoreId();

  void setDefaultStoreId(String storeId);

  String getLastUsedStoreId();

  void setLastUsedStoreId(String storeId);

  boolean areNotificationsEnabled();

  void setNotificationsEnabled(boolean enabled);

  boolean isBackgroundOrganizingEnabled();

  void setBackgroundOrganizingEnabled(boolean enabled);

  boolean isAiCleanupEnabled();

  void setAiCleanupEnabled(boolean enabled);

  boolean isSignLookupEnabled();

  void setSignLookupEnabled(boolean enabled);

  boolean isAisleSignAiEnabled();

  void setAisleSignAiEnabled(boolean enabled);

  SortDirection getSortDirection();

  void setSortDirection(SortDirection direction);

  String getLastCalendarMonth();

  void setLastCalendarMonth(String yearMonth);

  boolean isOnboardingCompleted();

  void setOnboardingCompleted(boolean completed);

  void clearAll();
}
