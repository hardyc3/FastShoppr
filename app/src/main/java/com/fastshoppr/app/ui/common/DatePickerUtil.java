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
package com.fastshoppr.app.ui.common;

import androidx.fragment.app.Fragment;
import com.google.android.material.datepicker.MaterialDatePicker;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.function.Consumer;

public final class DatePickerUtil {

  private DatePickerUtil() {}

  public static void showDatePicker(
      Fragment fragment, LocalDate initialDate, Consumer<LocalDate> onSelected) {
    long selection = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    MaterialDatePicker<Long> picker =
        MaterialDatePicker.Builder.datePicker().setSelection(selection).build();
    picker.addOnPositiveButtonClickListener(
        utcMillis ->
            onSelected.accept(
                Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()));
    picker.show(fragment.getChildFragmentManager(), "date-picker");
  }
}
