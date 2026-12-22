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

import android.app.PendingIntent;
import android.content.Intent;
import android.content.IntentFilter;
import android.nfc.NfcAdapter;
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
import com.fastshoppr.app.ui.common.NfcJsonTransfer;
import com.fastshoppr.app.ui.common.NfcPayloadHolder;
import com.fastshoppr.app.ui.navigation.NavArguments;
import com.fastshoppr.app.work.OrganizingContracts;
import com.fastshoppr.app.work.ScheduleWorkerScheduler;
import dagger.hilt.android.AndroidEntryPoint;
import javax.inject.Inject;

@AndroidEntryPoint
public final class MainActivity extends AppCompatActivity {

  @Inject ScheduleWorkerScheduler scheduleWorkerScheduler;
  @Inject ContinueQueuedLookupsUseCase continueQueuedLookupsUseCase;
  @Inject NfcPayloadHolder nfcPayloadHolder;

  private NfcAdapter nfcAdapter;
  private PendingIntent nfcPendingIntent;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    ActivityMainBinding binding = ActivityMainBinding.inflate(getLayoutInflater());
    setContentView(binding.getRoot());
    applySystemBarInsets(binding.getRoot());
    nfcAdapter = NfcAdapter.getDefaultAdapter(this);
    nfcPendingIntent =
        PendingIntent.getActivity(
            this,
            0,
            new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    handleListNotificationIntent(getIntent());
    handleNfcIntent(getIntent());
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
    if (nfcAdapter != null && nfcAdapter.isEnabled()) {
      nfcAdapter.enableForegroundDispatch(
          this,
          nfcPendingIntent,
          new IntentFilter[] {NfcJsonTransfer.ndefFilter()},
          new String[][] {new String[] {android.nfc.tech.Ndef.class.getName()}});
    }
  }

  @Override
  protected void onPause() {
    if (nfcAdapter != null) {
      nfcAdapter.disableForegroundDispatch(this);
    }
    super.onPause();
  }

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    setIntent(intent);
    handleListNotificationIntent(intent);
    handleNfcIntent(intent);
  }

  private void handleNfcIntent(Intent intent) {
    if (intent == null) {
      return;
    }
    String action = intent.getAction();
    if (!NfcAdapter.ACTION_NDEF_DISCOVERED.equals(action)
        && !NfcAdapter.ACTION_TECH_DISCOVERED.equals(action)
        && !NfcAdapter.ACTION_TAG_DISCOVERED.equals(action)) {
      return;
    }
    String json = NfcJsonTransfer.read(intent);
    if (json == null) {
      return;
    }
    nfcPayloadHolder.set(json);
    setIntent(new Intent(this, MainActivity.class));
    NavHostFragment navHost =
        (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment);
    if (navHost == null) {
      return;
    }
    NavController navController = navHost.getNavController();
    if (navController.getCurrentDestination() != null
        && navController.getCurrentDestination().getId() == R.id.import_day) {
      return;
    }
    navController.navigate(R.id.import_day);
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
