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
package com.fastshoppr.app.domain.notification;

/** Reads whether the system currently allows the app to post notifications. */
public interface NotificationPermissionStatus {

  boolean isSystemPermissionGranted();

  /** Whether this device requires a runtime notification permission request. */
  default boolean isRuntimePermissionRequired() {
    return false;
  }
}
