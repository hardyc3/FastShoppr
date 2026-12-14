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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NotificationPermissionStatusTest {

  @Test
  public void defaultIsRuntimePermissionRequiredIsFalse() {
    NotificationPermissionStatus status =
        new NotificationPermissionStatus() {
          @Override
          public boolean isSystemPermissionGranted() {
            return true;
          }
        };
    assertFalse(status.isRuntimePermissionRequired());
  }

  @Test
  public void isSystemPermissionGrantedIsImplemented() {
    NotificationPermissionStatus granted = () -> true;
    assertTrue(granted.isSystemPermissionGranted());

    NotificationPermissionStatus denied = () -> false;
    assertFalse(denied.isSystemPermissionGranted());
  }
}
