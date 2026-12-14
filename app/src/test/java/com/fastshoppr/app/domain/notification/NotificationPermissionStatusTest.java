/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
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
