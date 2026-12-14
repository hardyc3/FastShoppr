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
package com.fastshoppr.app.domain.port;

import java.time.LocalDate;

/**
 * Supplies localized default names for new lists without hardcoding English in domain/data code.
 */
public interface DefaultListNameProvider {

  String defaultListName();

  String scheduledListName(LocalDate shoppingDate);
}
