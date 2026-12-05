/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.port;

/** Tears down background organizing state when the user deletes all app data. */
public interface AppRuntimeResetter {

  void resetForDataDeletion();
}
