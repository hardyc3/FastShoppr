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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One handwriting stroke, kept in natural capture order. */
public final class InkStroke {

  private final List<InkPoint> points;

  public InkStroke(List<InkPoint> points) {
    if (points == null || points.isEmpty()) {
      throw new IllegalArgumentException("stroke must contain at least one point");
    }
    this.points = Collections.unmodifiableList(new ArrayList<>(points));
  }

  public List<InkPoint> getPoints() {
    return points;
  }
}
