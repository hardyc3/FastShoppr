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

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import dagger.hilt.android.AndroidEntryPoint;
import javax.inject.Inject;

@AndroidEntryPoint
public class OrganizingActionReceiver extends BroadcastReceiver {

  @Inject OrganizingScheduler scheduler;

  @Override
  public void onReceive(Context context, Intent intent) {
    if (intent == null || !OrganizingContracts.ACTION_CANCEL.equals(intent.getAction())) {
      return;
    }
    String listId = intent.getStringExtra(OrganizingContracts.EXTRA_LIST_ID);
    if (listId != null) {
      scheduler.cancel(listId);
    }
  }
}
