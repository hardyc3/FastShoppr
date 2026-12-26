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
package com.fastshoppr.app.domain.repository;

import com.fastshoppr.app.domain.model.ExportDay;
import com.fastshoppr.app.domain.model.ImportPlan;
import com.fastshoppr.app.domain.model.ImportResult;
import java.time.LocalDate;
import java.util.Set;

/** Read and write access for user-initiated one-day exchange. */
public interface ListExchangeRepository {

  /** Reads all active, non-deleted items for one shopping day, grouped by store. */
  ExportDay loadDay(LocalDate day, boolean includeStoreData);

  /** Computes the conflict-aware review without writing. */
  ImportPlan planImport(ExportDay incoming, LocalDate targetDate, Set<String> selectedStoreIds);

  /** Applies the same union rule in one transaction. */
  ImportResult commitImport(
      ExportDay incoming,
      LocalDate targetDate,
      String defaultListName,
      Set<String> selectedStoreIds);
}
