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
package com.fastshoppr.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import com.fastshoppr.app.databinding.ActivityMainBinding;
import com.fastshoppr.app.domain.usecase.ContinueQueuedLookupsUseCase;
import com.fastshoppr.app.ui.navigation.NavArguments;
import com.fastshoppr.app.work.OrganizingContracts;
import com.fastshoppr.app.work.ScheduleWorkerScheduler;
import dagger.hilt.android.AndroidEntryPoint;
import javax.inject.Inject;

@AndroidEntryPoint
public final class MainActivity extends AppCompatActivity {

  @Inject ScheduleWorkerScheduler scheduleWorkerScheduler;
  @Inject ContinueQueuedLookupsUseCase continueQueuedLookupsUseCase;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    ActivityMainBinding binding = ActivityMainBinding.inflate(getLayoutInflater());
    setContentView(binding.getRoot());
    applySystemBarInsets(binding.getRoot());
    handleListNotificationIntent(getIntent());
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (continueQueuedLookupsUseCase != null) {
      continueQueuedLookupsUseCase.resumeOnForeground();
    }
    if (scheduleWorkerScheduler != null) {
      scheduleWorkerScheduler.checkOnAppOpen();
    }
  }

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    setIntent(intent);
    handleListNotificationIntent(intent);
  }

  private void handleListNotificationIntent(Intent intent) {
    if (intent == null) {
      return;
    }
    String listId = intent.getStringExtra(OrganizingContracts.EXTRA_LIST_ID);
    if (listId == null || listId.isBlank()) {
      return;
    }
    NavHostFragment navHost =
        (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment);
    if (navHost == null) {
      return;
    }
    NavController navController = navHost.getNavController();
    navController.navigate(R.id.list_detail, NavArguments.forList(listId));
  }

  /** Keeps app content clear of the status bar, navigation bar, and the software keyboard. */
  private static void applySystemBarInsets(View root) {
    ViewCompat.setOnApplyWindowInsetsListener(root, MainActivity::applyWindowInsets);
  }

  private static WindowInsetsCompat applyWindowInsets(View view, WindowInsetsCompat windowInsets) {
    Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
    Insets keyboard = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
    view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard.bottom));
    return windowInsets;
  }
}
