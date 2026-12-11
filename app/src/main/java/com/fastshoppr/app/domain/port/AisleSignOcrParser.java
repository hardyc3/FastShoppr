/*
 * FastShoppr
 *
 * Copyright (c) 2026 FastShoppr contributors.
 */
package com.fastshoppr.app.domain.port;

import com.fastshoppr.app.domain.model.AisleSignCandidate;
import com.fastshoppr.app.domain.model.RecognizedLine;
import java.util.List;

/** Converts on-device OCR lines into aisle-sign candidates without retaining the source image. */
public interface AisleSignOcrParser {

  List<AisleSignCandidate> parse(List<RecognizedLine> lines);
}
