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

import com.fastshoppr.app.domain.model.ShoppingSchedule;
import com.fastshoppr.app.domain.observation.Observable;
import java.util.List;

public interface ScheduleRepository {

  Observable<List<ShoppingSchedule>> observeAll();

  List<ShoppingSchedule> getAll();

  ShoppingSchedule getActive();

  ShoppingSchedule getById(String id);

  void insert(ShoppingSchedule schedule);

  void update(ShoppingSchedule schedule);

  void disableOthers(String exceptId);

  void delete(String id);
}
