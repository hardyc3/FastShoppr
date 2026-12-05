/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.port;

import java.time.LocalDate;

/**
 * Supplies localized default names for new lists without hardcoding English in domain/data code.
 */
public interface DefaultListNameProvider {

  String defaultListName();

  String scheduledListName(LocalDate shoppingDate);
}
