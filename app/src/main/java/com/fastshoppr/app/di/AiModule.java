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

import com.fastshoppr.app.data.remote.ai.AisleSignGenAiClient;
import com.fastshoppr.app.data.remote.ai.GeminiNanoAisleSignMatcher;
import com.fastshoppr.app.data.remote.ai.GeminiNanoItemNameCleaner;
import com.fastshoppr.app.data.remote.ai.MlKitAisleSignGenAiClient;
import com.fastshoppr.app.domain.ai.AisleSignMatcher;
import com.fastshoppr.app.domain.ai.AisleSignOutputValidator;
import com.fastshoppr.app.domain.ai.AisleSignPromptBuilder;
import com.fastshoppr.app.domain.ai.DeterministicAisleSignMatcher;
import com.fastshoppr.app.domain.ai.ItemNameCleaner;
import com.fastshoppr.app.domain.ai.ItemNameCleanerCoordinator;
import com.fastshoppr.app.domain.ai.ItemNameOutputValidator;
import com.fastshoppr.app.domain.ai.RuleBasedItemNameCleaner;
import com.fastshoppr.app.domain.repository.SettingsRepository;
import com.google.gson.Gson;
import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import javax.inject.Singleton;

@Module
@InstallIn(SingletonComponent.class)
public abstract class AiModule {

  @Binds
  @Singleton
  abstract ItemNameCleaner bindItemNameCleaner(GeminiNanoItemNameCleaner implementation);

  @Binds
  @Singleton
  abstract AisleSignMatcher bindAisleSignMatcher(GeminiNanoAisleSignMatcher implementation);

  @Binds
  @Singleton
  abstract AisleSignGenAiClient bindAisleSignGenAiClient(MlKitAisleSignGenAiClient implementation);

  @Provides
  @Singleton
  static ItemNameOutputValidator provideItemNameOutputValidator(Gson gson) {
    return new ItemNameOutputValidator(gson);
  }

  @Provides
  @Singleton
  static AisleSignPromptBuilder provideAisleSignPromptBuilder(Gson gson) {
    return new AisleSignPromptBuilder(gson);
  }

  @Provides
  @Singleton
  static AisleSignOutputValidator provideAisleSignOutputValidator(Gson gson) {
    return new AisleSignOutputValidator(gson);
  }

  @Provides
  @Singleton
  static DeterministicAisleSignMatcher provideDeterministicAisleSignMatcher() {
    return new DeterministicAisleSignMatcher();
  }

  @Provides
  @Singleton
  static ItemNameCleanerCoordinator provideItemNameCleanerCoordinator(
      ItemNameCleaner aiCleaner,
      RuleBasedItemNameCleaner rulesCleaner,
      SettingsRepository settingsRepository) {
    return new ItemNameCleanerCoordinator(aiCleaner, rulesCleaner, settingsRepository);
  }
}
