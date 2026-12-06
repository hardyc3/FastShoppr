/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.usecase;

import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.SortDirection;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.fastshoppr.app.domain.sort.AisleComparator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.inject.Inject;

/** Lists active aisle signs for a store, sorted with the documented aisle comparator. */
public final class ListAisleSignsUseCase {

  private final AisleSignRepository repository;

  @Inject
  public ListAisleSignsUseCase(AisleSignRepository repository) {
    this.repository = repository;
  }

  public List<AisleSign> execute(String storeId, SortDirection direction) {
    List<AisleSign> signs = new ArrayList<>(repository.getActiveByStore(storeId));
    AisleComparator comparator = new AisleComparator(direction);
    signs.sort(
        Comparator.comparing(AisleSign::getAisle, comparator)
            .thenComparing(AisleSign::getBay, Comparator.nullsLast(comparator)));
    return signs;
  }
}
