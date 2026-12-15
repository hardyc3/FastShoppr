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

import com.fastshoppr.app.domain.model.PlatformPermission;
import java.util.function.Consumer;

/** Issues a runtime permission prompt and reports the user's decision. */
public interface PermissionRequester {

  void request(PlatformPermission permission, Consumer<Boolean> result);
}
