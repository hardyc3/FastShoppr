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

/** Result of asking an item-name cleaner for a user-facing name. */
public sealed interface CleanItemResult
    permits CleanItemResult.Suggested, CleanItemResult.NoChange, CleanItemResult.Unavailable {

  record Suggested(String displayName, float confidence, String reason)
      implements CleanItemResult {}

  record NoChange() implements CleanItemResult {}

  record Unavailable() implements CleanItemResult {}
}
