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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.app.Notification;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.R;
import com.fastshoppr.app.domain.model.ShoppingList;
import java.time.LocalDate;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class NotificationIconTest {

  @Test
  public void organizingAndScheduleNotificationsUseCurrentStatusIcon() {
    Context context = ApplicationProvider.getApplicationContext();
    NotificationHelper organizer = new NotificationHelper(context);
    ScheduleNotificationHelper scheduler = new ScheduleNotificationHelper(context);
    ShoppingList list =
        new ShoppingList(
            "notification-icon-test",
            "Weekly",
            LocalDate.of(2026, 11, 29),
            null,
            false,
            false,
            null,
            1L,
            1L);

    Notification progress = organizer.buildProgress(list.getId(), "Organizing", 1, 2, false, true);
    Notification completion = organizer.buildCompletion(list.getId(), "2 items");
    Notification scheduled = scheduler.buildScheduledNotification(context, list);

    assertEquals("ic_stat_fastshoppr", smallIconName(context, progress));
    assertEquals("ic_stat_fastshoppr", smallIconName(context, completion));
    assertEquals("ic_stat_fastshoppr", smallIconName(context, scheduled));
    assertEquals(
        "ic_stat_fastshoppr",
        context.getResources().getResourceEntryName(R.drawable.ic_stat_fastshoppr));
  }

  private static String smallIconName(Context context, Notification notification) {
    assertNotNull(notification.getSmallIcon());
    return context.getResources().getResourceEntryName(notification.getSmallIcon().getResId());
  }
}
