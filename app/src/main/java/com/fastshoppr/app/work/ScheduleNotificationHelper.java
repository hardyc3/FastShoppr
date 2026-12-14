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

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import com.fastshoppr.app.MainActivity;
import com.fastshoppr.app.R;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.notification.ListCreationNotifier;
import com.fastshoppr.app.domain.notification.NotificationPermissionStatus;
import dagger.hilt.android.qualifiers.ApplicationContext;
import java.time.format.DateTimeFormatter;
import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public final class ScheduleNotificationHelper implements ListCreationNotifier {

  /** Android-backed implementation of the notification capability port. */
  @Singleton
  public static final class SystemPermissionStatus implements NotificationPermissionStatus {
    private final Context context;

    @Inject
    public SystemPermissionStatus(@ApplicationContext Context context) {
      this.context = context;
    }

    @Override
    public boolean isSystemPermissionGranted() {
      try {
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
      } catch (Exception e) {
        return false;
      }
    }

    @Override
    public boolean isRuntimePermissionRequired() {
      return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU;
    }
  }

  private final Context context;

  @Inject
  public ScheduleNotificationHelper(@ApplicationContext Context context) {
    this.context = context;
  }

  @Override
  public boolean notify(ShoppingList list) {
    return notifyListCreated(context, list);
  }

  public void ensureChannel() {
    NotificationChannel channel =
        new NotificationChannel(
            ScheduleContracts.CHANNEL_SCHEDULE,
            context.getString(R.string.notification_channel_schedule_name),
            NotificationManager.IMPORTANCE_DEFAULT);
    channel.setDescription(context.getString(R.string.notification_channel_schedule_desc));
    NotificationManager manager = context.getSystemService(NotificationManager.class);
    if (manager != null) {
      manager.createNotificationChannel(channel);
    }
  }

  public boolean notifyListCreated(Context context, ShoppingList list) {
    if (list == null) {
      return false;
    }
    try {
      NotificationManagerCompat.from(context)
          .notify(
              0x53000000 ^ (list.getId().hashCode() & 0x00FFFFFF),
              buildScheduledNotification(context, list));
      return true;
    } catch (SecurityException ignored) {
      return false;
    }
  }

  Notification buildScheduledNotification(Context context, ShoppingList list) {
    ensureChannel();
    String date = list.getShoppingDate().format(DateTimeFormatter.ISO_LOCAL_DATE);
    Intent intent = new Intent(context, MainActivity.class);
    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    intent.putExtra(OrganizingContracts.EXTRA_LIST_ID, list.getId());
    int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    PendingIntent pendingIntent =
        PendingIntent.getActivity(context, (list.getId().hashCode() ^ 0x51), intent, flags);
    return new NotificationCompat.Builder(context, ScheduleContracts.CHANNEL_SCHEDULE)
        .setSmallIcon(R.drawable.ic_stat_fastshoppr)
        .setContentTitle(context.getString(R.string.notification_schedule_created_title))
        .setContentText(context.getString(R.string.notification_schedule_created_body, date))
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .build();
  }
}
