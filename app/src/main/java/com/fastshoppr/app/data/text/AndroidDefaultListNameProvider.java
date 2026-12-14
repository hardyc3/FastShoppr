/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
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
