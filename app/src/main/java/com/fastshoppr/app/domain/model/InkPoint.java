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

/** One captured handwriting point with its timestamp. */
public final class InkPoint {

  private final float x;
  private final float y;
  private final long timestampMillis;

  public InkPoint(float x, float y, long timestampMillis) {
    this.x = x;
    this.y = y;
    this.timestampMillis = timestampMillis;
  }

  public float getX() {
    return x;
  }

  public float getY() {
    return y;
  }

  public long getTimestampMillis() {
    return timestampMillis;
  }
}
