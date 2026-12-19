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
package com.fastshoppr.app.ui.listdetail;

import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.ui.common.UiError;
import com.fastshoppr.app.ui.common.UiMessage;
import java.time.LocalDate;

public sealed interface ListDetailUiEvent
    permits ListDetailUiEvent.ShowError,
        ListDetailUiEvent.ShowMessage,
        ListDetailUiEvent.RequestDeferral,
        ListDetailUiEvent.NeedsScheduleDate,
        ListDetailUiEvent.NavigateToBranchPicker {

  record ShowError(UiError error) implements ListDetailUiEvent {}

  record ShowMessage(UiMessage message) implements ListDetailUiEvent {}

  record RequestDeferral(
      String storeId,
      String originalText,
      String itemTextWithoutPhrase,
      String phrase,
      LocalDate resolvedDate,
      LocalDate targetListDate,
      String existingTargetListId,
      boolean needsConfirmation,
      String note)
      implements ListDetailUiEvent {}

  record NeedsScheduleDate(
      String storeId, String originalText, String itemTextWithoutPhrase, String phrase)
      implements ListDetailUiEvent {}

  record NavigateToBranchPicker(StoreBrand brand) implements ListDetailUiEvent {}
}
