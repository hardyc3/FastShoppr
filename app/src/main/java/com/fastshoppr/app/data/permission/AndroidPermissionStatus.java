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

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Bundle;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.fastshoppr.app.domain.model.PlatformPermission;
import com.fastshoppr.app.domain.port.PermissionStatus;
import dagger.hilt.android.qualifiers.ApplicationContext;
import java.lang.ref.WeakReference;
import javax.inject.Inject;
import javax.inject.Singleton;

/** Android-backed permission readout; holds activities only through weak references. */
@Singleton
public final class AndroidPermissionStatus implements PermissionStatus {

  private final Context context;
  private volatile WeakReference<Activity> resumedActivity = new WeakReference<>(null);
  private volatile WeakReference<Activity> lastKnownActivity = new WeakReference<>(null);

  @Inject
  public AndroidPermissionStatus(@ApplicationContext Context context) {
    this.context = context;
    Application application = (Application) context.getApplicationContext();
    application.registerActivityLifecycleCallbacks(
        new Application.ActivityLifecycleCallbacks() {
          @Override
          public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
            lastKnownActivity = new WeakReference<>(activity);
          }

          @Override
          public void onActivityStarted(Activity activity) {
            lastKnownActivity = new WeakReference<>(activity);
          }

          @Override
          public void onActivityResumed(Activity activity) {
            resumedActivity = new WeakReference<>(activity);
            lastKnownActivity = new WeakReference<>(activity);
          }

          @Override
          public void onActivityPaused(Activity activity) {
            clearIfSame(resumedActivity, activity);
          }

          @Override
          public void onActivityStopped(Activity activity) {
            clearIfSame(resumedActivity, activity);
          }

          @Override
          public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}

          @Override
          public void onActivityDestroyed(Activity activity) {
            clearIfSame(resumedActivity, activity);
            clearIfSame(lastKnownActivity, activity);
          }
        });
  }

  @Override
  public boolean isGranted(PlatformPermission permission) {
    try {
      return ContextCompat.checkSelfPermission(context, platformName(permission))
          == PackageManager.PERMISSION_GRANTED;
    } catch (RuntimeException error) {
      return false;
    }
  }

  @Override
  public boolean shouldShowRationale(PlatformPermission permission) {
    Activity activity = resumedActivity.get();
    if (activity == null) {
      activity = lastKnownActivity.get();
    }
    if (activity == null) {
      return false;
    }
    try {
      return ActivityCompat.shouldShowRequestPermissionRationale(
          activity, platformName(permission));
    } catch (RuntimeException error) {
      return false;
    }
  }

  private static void clearIfSame(WeakReference<Activity> reference, Activity activity) {
    if (reference.get() == activity) {
      reference.clear();
    }
  }

  private static String platformName(PlatformPermission permission) {
    return switch (permission) {
      case CAMERA -> Manifest.permission.CAMERA;
      case POST_NOTIFICATIONS -> Manifest.permission.POST_NOTIFICATIONS;
    };
  }
}
