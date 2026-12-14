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
package com.fastshoppr.app.data.text;

import android.content.Context;
import com.fastshoppr.app.R;
import com.fastshoppr.app.domain.port.DefaultListNameProvider;
import dagger.hilt.android.qualifiers.ApplicationContext;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import javax.inject.Inject;
import javax.inject.Singleton;

/** Resource-backed default list names. The localized name is persisted as user data. */
@Singleton
public final class AndroidDefaultListNameProvider implements DefaultListNameProvider {

  private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;

  private final Context context;

  @Inject
  public AndroidDefaultListNameProvider(@ApplicationContext Context context) {
    this.context = context;
  }

  @Override
  public String defaultListName() {
    return context.getString(R.string.list_name_default);
  }

  @Override
  public String scheduledListName(LocalDate shoppingDate) {
    String formatted = shoppingDate.format(ISO_DATE);
    return context.getString(R.string.list_name_scheduled, formatted);
  }
}
