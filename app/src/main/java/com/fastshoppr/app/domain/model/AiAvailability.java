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

/** Availability of the optional on-device AI model. */
public sealed interface AiAvailability
    permits AiAvailability.Available,
        AiAvailability.Downloadable,
        AiAvailability.Downloading,
        AiAvailability.Unavailable,
        AiAvailability.QuotaExceeded {

  record Available() implements AiAvailability {}

  record Downloadable() implements AiAvailability {}

  record Downloading() implements AiAvailability {}

  record Unavailable() implements AiAvailability {}

  record QuotaExceeded() implements AiAvailability {}
}
