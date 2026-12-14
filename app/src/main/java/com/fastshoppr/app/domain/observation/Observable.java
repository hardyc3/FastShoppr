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
package com.fastshoppr.app.domain.observation;

import java.util.function.Consumer;

/** A framework-free stream of values. Subscribers receive the current value immediately. */
public interface Observable<T> {

  Registration subscribe(Consumer<T> observer);
}
