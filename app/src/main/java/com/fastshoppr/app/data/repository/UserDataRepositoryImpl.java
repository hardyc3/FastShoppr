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
package com.fastshoppr.app.data.repository;

import android.content.Context;
import com.fastshoppr.app.data.capture.CaptureImageStore;
import com.fastshoppr.app.data.local.SeedStores;
import com.fastshoppr.app.data.local.dao.UserDataDao;
import com.fastshoppr.app.data.local.entity.StoreEntity;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.port.AppRuntimeResetter;
import com.fastshoppr.app.domain.repository.SettingsRepository;
import com.fastshoppr.app.domain.repository.UserDataRepository;
import com.fastshoppr.app.domain.time.Clock;
import dagger.hilt.android.qualifiers.ApplicationContext;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public final class UserDataRepositoryImpl implements UserDataRepository {

  private final UserDataDao userDataDao;
  private final SettingsRepository settingsRepository;
  private final CaptureImageStore captureImageStore;
  private final AppRuntimeResetter appRuntimeResetter;
  private final WebViewStateClearerImpl webViewStateClearer;
  private final Clock clock;
  private final ExecutorService executor;
  private final File exportsDirectory;

  @Inject
  public UserDataRepositoryImpl(
      UserDataDao userDataDao,
      SettingsRepository settingsRepository,
      CaptureImageStore captureImageStore,
      AppRuntimeResetter appRuntimeResetter,
      WebViewStateClearerImpl webViewStateClearer,
      Clock clock,
      ExecutorService executor,
      @ApplicationContext Context context) {
    this.userDataDao = userDataDao;
    this.settingsRepository = settingsRepository;
    this.captureImageStore = captureImageStore;
    this.appRuntimeResetter = appRuntimeResetter;
    this.webViewStateClearer = webViewStateClearer;
    this.clock = clock;
    this.executor = executor;
    this.exportsDirectory = new File(context.getFilesDir(), "exports");
  }

  @Override
  public CompletableFuture<Void> deleteAllData() {
    CompletableFuture<Void> deleted = new CompletableFuture<>();
    executor.execute(() -> deleteAllDataOnExecutor(deleted));
    return deleted;
  }

  private void deleteAllDataOnExecutor(CompletableFuture<Void> deleted) {
    try {
      appRuntimeResetter.resetForDataDeletion();
      userDataDao.clearUserDataAndReseedStores(seedStores(clock.nowMillis()));
      settingsRepository.clearAll();
      captureImageStore.deleteAll();
      deleteRecursively(exportsDirectory);
      await(webViewStateClearer.clearAll());
      deleted.complete(null);
    } catch (Throwable error) {
      deleted.completeExceptionally(error);
    }
  }

  private static void deleteRecursively(File file) {
    if (!file.exists()) {
      return;
    }
    File[] children = file.listFiles();
    if (children != null) {
      for (File child : children) {
        deleteRecursively(child);
      }
    }
    file.delete();
  }

  private static void await(CompletableFuture<Void> future) {
    try {
      future.get();
    } catch (InterruptedException error) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while clearing WebView data", error);
    } catch (ExecutionException error) {
      Throwable cause = error.getCause();
      if (cause instanceof RuntimeException runtimeError) {
        throw runtimeError;
      }
      throw new IllegalStateException("Could not clear WebView data", cause);
    }
  }

  private static List<StoreEntity> seedStores(long now) {
    List<StoreEntity> stores = new ArrayList<>();
    for (StoreBrand brand : SeedStores.brands()) {
      stores.add(
          new StoreEntity(
              SeedStores.idFor(brand),
              brand,
              SeedStores.nameFor(brand),
              null,
              null,
              null,
              null,
              null,
              null,
              false,
              false,
              false,
              null,
              now,
              now));
    }
    return stores;
  }
}
