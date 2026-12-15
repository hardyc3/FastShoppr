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

import java.util.concurrent.CompletableFuture;

/** Clears every local trace of user data while keeping the built-in store catalog. */
public interface UserDataRepository {

  CompletableFuture<Void> deleteAllData();
}
