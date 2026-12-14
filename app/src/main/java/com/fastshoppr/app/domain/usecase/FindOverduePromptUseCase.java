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
package com.fastshoppr.app.domain.usecase;

import com.fastshoppr.app.domain.date.LocalDateTimes;
import com.fastshoppr.app.domain.model.ListItem;
import com.fastshoppr.app.domain.model.OverduePrompt;
import com.fastshoppr.app.domain.model.ShoppingList;
import com.fastshoppr.app.domain.model.ShoppingSchedule;
import com.fastshoppr.app.domain.repository.ListItemRepository;
import com.fastshoppr.app.domain.repository.ScheduleRepository;
import com.fastshoppr.app.domain.repository.ShoppingListRepository;
import com.fastshoppr.app.domain.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import javax.inject.Inject;

/** Resolves one overdue-list prompt without doing any UI work. */
public final class FindOverduePromptUseCase {

  private final ShoppingListRepository listRepository;
  private final ListItemRepository itemRepository;
  private final ScheduleRepository scheduleRepository;
  private final Clock clock;
  private final ExecutorService executor;

  @Inject
  public FindOverduePromptUseCase(
      ShoppingListRepository listRepository,
      ListItemRepository itemRepository,
      ScheduleRepository scheduleRepository,
      Clock clock,
      ExecutorService executor) {
    this.listRepository = listRepository;
    this.itemRepository = itemRepository;
    this.scheduleRepository = scheduleRepository;
    this.clock = clock;
    this.executor = executor;
  }

  public CompletableFuture<Optional<OverduePrompt>> find() {
    return CompletableFuture.supplyAsync(this::resolve, executor);
  }

  private Optional<OverduePrompt> resolve() {
    LocalDate today = LocalDateTimes.today(clock);
    List<ShoppingList> past = listRepository.getPastListsWithUncheckedItems(today);
    if (past.isEmpty()) {
      return Optional.empty();
    }
    ShoppingList pastList = past.get(0);
    int unchecked = 0;
    for (ListItem item : itemRepository.getByList(pastList.getId())) {
      if (!item.isChecked()) {
        unchecked++;
      }
    }
    ShoppingList nextList = listRepository.findNearestActiveOnOrAfter(today);
    LocalDate suggestedCreateDate = today.plusDays(1);
    ShoppingSchedule schedule = scheduleRepository.getActive();
    if (schedule != null
        && schedule.isEnabled()
        && !schedule.getNextShoppingDate().isBefore(today)) {
      suggestedCreateDate = schedule.getNextShoppingDate();
    }
    return Optional.of(
        new OverduePrompt(pastList, unchecked, nextList, suggestedCreateDate, today));
  }
}
