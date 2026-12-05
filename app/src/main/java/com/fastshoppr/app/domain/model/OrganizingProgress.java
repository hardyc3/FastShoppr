/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.model;

/** In-process progress for one organizing run. Never contains item text or retailer data. */
public final class OrganizingProgress {

  public final String listId;
  public final int done;
  public final int total;
  public final String status;
  public final boolean running;
  public final boolean walmartNeedsForeground;

  public OrganizingProgress(
      String listId,
      int done,
      int total,
      String status,
      boolean running,
      boolean walmartNeedsForeground) {
    this.listId = listId;
    this.done = done;
    this.total = total;
    this.status = status;
    this.running = running;
    this.walmartNeedsForeground = walmartNeedsForeground;
  }
}
