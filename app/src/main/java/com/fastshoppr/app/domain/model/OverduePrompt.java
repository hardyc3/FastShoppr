/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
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
