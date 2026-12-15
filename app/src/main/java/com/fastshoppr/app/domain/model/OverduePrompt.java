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
package com.fastshoppr.app.domain.model;

import java.time.LocalDate;

/** Data needed to render the one-at-a-time overdue-list prompt. */
public record OverduePrompt(
    ShoppingList pastList,
    int uncheckedCount,
    ShoppingList nextList,
    LocalDate suggestedCreateDate,
    LocalDate today) {}
