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
package com.fastshoppr.app.testing;

import com.fastshoppr.app.domain.id.IdGenerator;

public final class FixedIdGenerator implements IdGenerator {

  private int next = 1;

  @Override
  public String newId() {
    return "id-" + next++;
  }
}
