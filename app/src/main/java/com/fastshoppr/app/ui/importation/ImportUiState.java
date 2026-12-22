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
package com.fastshoppr.app.ui.importation;

import com.fastshoppr.app.domain.model.ImportPlan;
import com.fastshoppr.app.ui.common.UiError;
import java.time.LocalDate;

public final class ImportUiState {

  private final boolean loading;
  private final LocalDate targetDate;
  private final ImportPlan plan;
  private final UiError error;

  private ImportUiState(boolean loading, LocalDate targetDate, ImportPlan plan, UiError error) {
    this.loading = loading;
    this.targetDate = targetDate;
    this.plan = plan;
    this.error = error;
  }

  public static ImportUiState idle() {
    return new ImportUiState(false, null, null, null);
  }

  public static ImportUiState loading() {
    return new ImportUiState(true, null, null, null);
  }

  public static ImportUiState ready(ImportPlan plan) {
    return new ImportUiState(false, plan.targetDate(), plan, null);
  }

  public static ImportUiState error(UiError error) {
    return new ImportUiState(false, null, null, error);
  }

  public static ImportUiState error(UiError error, ImportPlan plan) {
    return new ImportUiState(false, plan.targetDate(), plan, error);
  }

  public boolean isLoading() {
    return loading;
  }

  public LocalDate getTargetDate() {
    return targetDate;
  }

  public ImportPlan getPlan() {
    return plan;
  }

  public UiError getError() {
    return error;
  }
}
