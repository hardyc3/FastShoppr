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

import com.fastshoppr.app.domain.model.ShoppingSchedule;

public sealed interface CreateScheduleResult
    permits CreateScheduleResult.Created,
        CreateScheduleResult.Existing,
        CreateScheduleResult.DecisionRequired,
        CreateScheduleResult.Moved {

  record Created(ShoppingSchedule schedule) implements CreateScheduleResult {}

  record Existing(ShoppingSchedule schedule) implements CreateScheduleResult {}

  record DecisionRequired(ShoppingSchedule existing) implements CreateScheduleResult {}

  record Moved(ShoppingSchedule schedule) implements CreateScheduleResult {}
}
