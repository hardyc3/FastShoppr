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
package com.fastshoppr.app.data.permission;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.Manifest;
import android.app.Application;
import android.content.Context;
import android.content.pm.PackageManager;
import com.fastshoppr.app.domain.model.PlatformPermission;
import org.junit.Test;

/** Unit tests for {@link AndroidPermissionStatus}; mocks Android context to avoid device state. */
public class AndroidPermissionStatusTest {

  @Test
  public void isGrantedReturnsTrueWhenPermissionGranted() {
    Context context = mock(Context.class);
    Application app = mock(Application.class);
    when(context.getApplicationContext()).thenReturn(app);
    when(context.checkSelfPermission(Manifest.permission.CAMERA))
        .thenReturn(PackageManager.PERMISSION_GRANTED);
    AndroidPermissionStatus status = new AndroidPermissionStatus(context);

    assertTrue(status.isGranted(PlatformPermission.CAMERA));
  }

  @Test
  public void constructorRegistersLifecycleCallbacksWithoutCrashing() {
    Context context = mock(Context.class);
    Application app = mock(Application.class);
    when(context.getApplicationContext()).thenReturn(app);
    // Constructing must not throw; the mocked app silently receives the callback registration.
    new AndroidPermissionStatus(context);
  }

  @Test
  public void shouldShowRationaleReturnsFalseWithNoActivity() {
    Context context = mock(Context.class);
    Application app = mock(Application.class);
    when(context.getApplicationContext()).thenReturn(app);
    AndroidPermissionStatus status = new AndroidPermissionStatus(context);

    assertFalse(status.shouldShowRationale(PlatformPermission.CAMERA));
    assertFalse(status.shouldShowRationale(PlatformPermission.POST_NOTIFICATIONS));
  }
}
