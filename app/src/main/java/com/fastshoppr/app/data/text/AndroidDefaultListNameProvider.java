/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.data.text;

import android.content.Context;
import android.text.format.DateFormat;
import com.fastshoppr.app.R;
import com.fastshoppr.app.domain.port.DefaultListNameProvider;
import dagger.hilt.android.qualifiers.ApplicationContext;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import javax.inject.Inject;
import javax.inject.Singleton;

/** Resource-backed default list names. The localized name is persisted as user data. */
@Singleton
public final class AndroidDefaultListNameProvider implements DefaultListNameProvider {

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
    Date date = Date.from(shoppingDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
    String formatted = DateFormat.getMediumDateFormat(context).format(date);
    return context.getString(R.string.list_name_scheduled, formatted);
  }
}
