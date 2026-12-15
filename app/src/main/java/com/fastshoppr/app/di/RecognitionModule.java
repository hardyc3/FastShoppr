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
package com.fastshoppr.app.di;

import com.fastshoppr.app.data.remote.ink.MlKitInkRecognitionRepository;
import com.fastshoppr.app.data.remote.sign.AisleSignTextParser;
import com.fastshoppr.app.data.remote.text.MlKitImageTextRecognitionRepository;
import com.fastshoppr.app.domain.port.AisleSignOcrParser;
import com.fastshoppr.app.domain.repository.ImageTextRecognitionRepository;
import com.fastshoppr.app.domain.repository.InkRecognitionRepository;
import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

@Module
@InstallIn(SingletonComponent.class)
public abstract class RecognitionModule {

  @Binds
  abstract InkRecognitionRepository bindInkRecognitionRepository(
      MlKitInkRecognitionRepository implementation);

  @Binds
  abstract ImageTextRecognitionRepository bindImageTextRecognitionRepository(
      MlKitImageTextRecognitionRepository implementation);

  @Binds
  abstract AisleSignOcrParser bindAisleSignOcrParser(AisleSignTextParser implementation);
}
