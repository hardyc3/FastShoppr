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
package com.fastshoppr.app.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fastshoppr.app.domain.ai.AisleSignMatcher;
import com.fastshoppr.app.domain.ai.DeterministicAisleSignMatcher;
import com.fastshoppr.app.domain.model.AiAvailability;
import com.fastshoppr.app.domain.model.AisleSign;
import com.fastshoppr.app.domain.model.AisleSignMatch;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.fastshoppr.app.domain.repository.SettingsRepository;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.Before;
import org.junit.Test;

public final class MatchItemToAisleSignUseCaseTest {

  private final AisleSignRepository signs = mock(AisleSignRepository.class);
  private final AisleSignMatcher aiMatcher = mock(AisleSignMatcher.class);
  private final SettingsRepository settings = mock(SettingsRepository.class);
  private final AisleSign sign =
      new AisleSign("sign-1", "store-1", "milk", List.of("milk"), "12", null, 1f, 1, 1, null);
  private MatchItemToAisleSignUseCase useCase;

  @Before
  public void setUp() {
    when(settings.isSignLookupEnabled()).thenReturn(true);
    when(settings.isAisleSignAiEnabled()).thenReturn(true);
    when(signs.getActiveByStore("store-1")).thenReturn(List.of(sign));
    useCase =
        new MatchItemToAisleSignUseCase(
            signs, aiMatcher, new DeterministicAisleSignMatcher(), settings);
  }

  @Test
  public void disabledSignLookupDoesNotReadCorpusOrInvokeAi() {
    when(settings.isSignLookupEnabled()).thenReturn(false);

    AisleSignMatch match = useCase.match("milk", "store-1", true).join();

    assertTrue(match instanceof AisleSignMatch.NoMatch);
    verify(signs, never()).getActiveByStore("store-1");
    verify(aiMatcher, never()).availability();
  }

  @Test
  public void backgroundOrAiOptOutUsesDeterministicMatcherOnly() {
    AisleSignMatch background = useCase.match("milk", "store-1", false).join();
    assertTrue(background instanceof AisleSignMatch.Matched);
    assertTrue(!((AisleSignMatch.Matched) background).aiGenerated());
    verify(aiMatcher, never()).availability();

    when(settings.isAisleSignAiEnabled()).thenReturn(false);
    AisleSignMatch optOut = useCase.match("milk", List.of(sign), true).join();
    assertTrue(optOut instanceof AisleSignMatch.Matched);
    verify(aiMatcher, never()).availability();
  }

  @Test
  public void unavailableAndQuotaAiFallBackToDeterministicMatcher() {
    when(aiMatcher.availability())
        .thenReturn(CompletableFuture.completedFuture(new AiAvailability.QuotaExceeded()));

    AisleSignMatch result = useCase.match("milk", "store-1", true).join();

    assertTrue(result instanceof AisleSignMatch.Matched);
    assertTrue(!((AisleSignMatch.Matched) result).aiGenerated());
    verify(aiMatcher, never()).match("milk", List.of(sign));
  }

  @Test
  public void availableAiMatchIsUsedAndMatcherClosesOnCompletion() {
    AisleSignMatch.Matched aiMatch = new AisleSignMatch.Matched("sign-1", "12", "", 0.9f, true);
    when(aiMatcher.availability())
        .thenReturn(CompletableFuture.completedFuture(new AiAvailability.Available()));
    when(aiMatcher.match("milk", List.of(sign)))
        .thenReturn(CompletableFuture.completedFuture(aiMatch));

    AisleSignMatch result = useCase.match("milk", "store-1", true).join();

    assertEquals(aiMatch, result);
    // close() is no longer called per match; it is invoked on cancel/screen stop instead.
    verify(aiMatcher, never()).close();
  }

  @Test
  public void unavailableModelOutputFallsBackWithoutReviewStatus() {
    when(aiMatcher.availability())
        .thenReturn(CompletableFuture.completedFuture(new AiAvailability.Available()));
    when(aiMatcher.match("milk", List.of(sign)))
        .thenReturn(CompletableFuture.completedFuture(new AisleSignMatch.Unavailable()));

    AisleSignMatch result = useCase.match("milk", "store-1", true).join();

    assertTrue(result instanceof AisleSignMatch.Matched);
    // close() is no longer called per match; it is invoked on cancel/screen stop instead.
    verify(aiMatcher, never()).close();
  }
}
