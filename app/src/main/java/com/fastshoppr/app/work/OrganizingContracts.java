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

public final class OrganizingContracts {

  public static final String CHANNEL_ORGANIZING = "organizing";
  public static final String KEY_LIST_ID = "list_id";
  public static final String KEY_FORCE_REFRESH = "force_refresh";

  public static final String ACTION_CANCEL = "com.fastshoppr.app.action.CANCEL_ORGANIZING";
  public static final String ACTION_CANCEL_ALL = "com.fastshoppr.app.action.CANCEL_ALL_ORGANIZING";
  public static final String ACTION_WALMART_PROGRESS = "com.fastshoppr.app.action.WALMART_PROGRESS";

  public static final String EXTRA_LIST_ID = "extra_list_id";
  public static final String EXTRA_DONE = "extra_done";
  public static final String EXTRA_TOTAL = "extra_total";
  public static final String EXTRA_STATUS = "extra_status";
  public static final String EXTRA_WALMART_FOREGROUND_NEEDED = "extra_walmart_fg_needed";

  public static String organizeWorkName(String listId) {
    return "organize_list_" + listId;
  }

  private OrganizingContracts() {}
}
