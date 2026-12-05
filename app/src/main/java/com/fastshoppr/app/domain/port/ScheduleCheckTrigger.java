/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.port;

/** Triggers the scheduled-list check without exposing WorkManager to the UI. */
public interface ScheduleCheckTrigger {

  void checkOnAppOpen();
}
