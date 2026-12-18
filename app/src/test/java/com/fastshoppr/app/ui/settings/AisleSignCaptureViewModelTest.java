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
package com.fastshoppr.app.ui.settings;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;
import com.fastshoppr.app.domain.port.CaptureImageStorage;
import com.fastshoppr.app.domain.repository.ImageTextRecognitionRepository;
import com.fastshoppr.app.domain.usecase.CaptureAisleSignsUseCase;
import com.fastshoppr.app.domain.usecase.SaveAisleSignsUseCase;
import com.fastshoppr.app.ui.navigation.NavArguments;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.Rule;
import org.junit.Test;

public final class AisleSignCaptureViewModelTest {

  @Rule
  public final InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

  @Test
  public void saveIgnoresSecondCallWhileFirstIsInFlight() {
    SaveAisleSignsUseCase saveSigns = mock(SaveAisleSignsUseCase.class);
    QueuedExecutorService executor = new QueuedExecutorService();
    AisleSignCaptureViewModel viewModel =
        new AisleSignCaptureViewModel(
            new SavedStateHandle(Map.of(NavArguments.STORE_ID, "store-1")),
            mock(ImageTextRecognitionRepository.class),
            mock(CaptureImageStorage.class),
            mock(CaptureAisleSignsUseCase.class),
            saveSigns,
            executor);
    List<SaveAisleSignsUseCase.AisleSignCandidateDraft> drafts =
        List.of(
            new SaveAisleSignsUseCase.AisleSignCandidateDraft(
                "A1", List.of("milk"), "A1", null, 0.9f));

    viewModel.save(drafts);
    viewModel.save(drafts);
    executor.runAll();

    verify(saveSigns, times(1)).execute(eq("store-1"), eq(drafts));
  }

  private static final class QueuedExecutorService extends AbstractExecutorService {
    private final List<Runnable> tasks = new ArrayList<>();

    @Override
    public void shutdown() {}

    @Override
    public List<Runnable> shutdownNow() {
      List<Runnable> pending = new ArrayList<>(tasks);
      tasks.clear();
      return pending;
    }

    @Override
    public boolean isShutdown() {
      return false;
    }

    @Override
    public boolean isTerminated() {
      return false;
    }

    @Override
    public boolean awaitTermination(long timeout, TimeUnit unit) {
      return true;
    }

    @Override
    public void execute(Runnable command) {
      tasks.add(command);
    }

    private void runAll() {
      List<Runnable> pending = new ArrayList<>(tasks);
      tasks.clear();
      for (Runnable task : pending) {
        task.run();
      }
    }
  }
}
