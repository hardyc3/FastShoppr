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
package com.fastshoppr.app.data.id;

import com.fastshoppr.app.domain.id.IdGenerator;
import java.util.UUID;
import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public final class UuidGenerator implements IdGenerator {

  @Inject
  public UuidGenerator() {}

  @Override
  public String newId() {
    return UUID.randomUUID().toString();
  }
}
