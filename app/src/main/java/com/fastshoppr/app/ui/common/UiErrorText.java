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

import androidx.annotation.StringRes;
import com.fastshoppr.app.R;

public final class UiErrorText {

  private UiErrorText() {}

  @StringRes
  public static int stringRes(UiError error) {
    return switch (error) {
      case LOAD_FAILED -> R.string.lists_load_failed;
      case CREATE_FAILED -> R.string.list_create_failed;
      case LIST_NOT_FOUND -> R.string.list_not_found;
      case ITEM_NOT_FOUND -> R.string.item_not_found;
      case ADD_FAILED -> R.string.item_add_failed;
      case SAVE_FAILED -> R.string.item_save_failed;
      case DELETE_FAILED -> R.string.item_delete_failed;
      case DISCARD_FAILED -> R.string.capture_discard_failed;
      case DEFER_FAILED -> R.string.item_defer_failed;
      case ARCHIVE_FAILED -> R.string.list_archive_failed;
      case RAW_TEXT_REQUIRED -> R.string.raw_text_required;
      case RAW_TEXT_TOO_LONG -> R.string.raw_text_too_long;
      case RECOGNITION_FAILED -> R.string.recognition_failed;
      case INK_MODEL_NOT_READY -> R.string.ink_model_not_ready;
      case CAPTURE_NOT_FOUND -> R.string.capture_not_found;
      case NO_STORES -> R.string.no_stores;
      case NO_LINES_SELECTED -> R.string.review_no_lines_selected;
      case EXPORT_FAILED -> R.string.export_failed;
      case IMPORT_FAILED -> R.string.import_failed;
      case IMPORT_COMMIT_FAILED -> R.string.import_commit_failed;
      case INVALID_IMPORT_FILE -> R.string.import_invalid_file;
    };
  }
}
