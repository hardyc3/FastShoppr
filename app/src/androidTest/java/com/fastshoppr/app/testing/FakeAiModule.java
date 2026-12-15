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
package com.fastshoppr.app.testing;

import com.fastshoppr.app.di.AiModule;
import com.fastshoppr.app.domain.ai.AisleSignMatcher;
import com.fastshoppr.app.domain.ai.AisleSignOutputValidator;
import com.fastshoppr.app.domain.ai.AisleSignPromptBuilder;
import com.fastshoppr.app.domain.ai.DeterministicAisleSignMatcher;
import com.fastshoppr.app.domain.ai.ItemNameCleanerCoordinator;
import com.fastshoppr.app.domain.ai.RuleBasedItemNameCleaner;
import com.fastshoppr.app.domain.model.AiAvailability;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.AisleSignMatch;
import com.fastshoppr.app.domain.repository.SettingsRepository;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.components.SingletonComponent;
import dagger.hilt.testing.TestInstallIn;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.inject.Singleton;

@Module
@TestInstallIn(components = SingletonComponent.class, replaces = AiModule.class)
public final class FakeAiModule {

  private FakeAiModule() {}

  @Provides
  @Singleton
  static ItemNameCleanerCoordinator provideCoordinator(SettingsRepository settingsRepository) {
    return new ItemNameCleanerCoordinator(
        new FakeItemNameCleaner(), new RuleBasedItemNameCleaner(), settingsRepository);
  }

  @Provides
  @Singleton
  static AisleSignMatcher provideAisleSignMatcher() {
    return new AisleSignMatcher() {
      @Override
      public CompletableFuture<AiAvailability> availability() {
        return CompletableFuture.completedFuture(new AiAvailability.Unavailable());
      }

      @Override
      public CompletableFuture<AisleSignMatch> match(String itemText, List<AisleSign> signs) {
        return CompletableFuture.completedFuture(new AisleSignMatch.Unavailable());
      }

      @Override
      public void close() {}
    };
  }

  @Provides
  @Singleton
  static AisleSignPromptBuilder provideAisleSignPromptBuilder(com.google.gson.Gson gson) {
    return new AisleSignPromptBuilder(gson);
  }

  @Provides
  @Singleton
  static AisleSignOutputValidator provideAisleSignOutputValidator(com.google.gson.Gson gson) {
    return new AisleSignOutputValidator(gson);
  }

  @Provides
  @Singleton
  static DeterministicAisleSignMatcher provideDeterministicAisleSignMatcher() {
    return new DeterministicAisleSignMatcher();
  }
}
