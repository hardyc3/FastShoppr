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

import com.fastshoppr.app.domain.model.AisleSignCandidate;
import com.fastshoppr.app.domain.model.RecognizedLine;
import java.util.List;

/** Converts on-device OCR lines into aisle-sign candidates without retaining the source image. */
public interface AisleSignOcrParser {

  List<AisleSignCandidate> parse(List<RecognizedLine> lines);
}
