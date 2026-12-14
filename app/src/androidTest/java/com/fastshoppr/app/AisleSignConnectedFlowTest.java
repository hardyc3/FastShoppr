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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.fastshoppr.app.data.capture.CaptureImageStore;
import com.fastshoppr.app.domain.id.IdGenerator;
import com.fastshoppr.app.domain.model.AisleSignCandidate;
import com.fastshoppr.app.domain.model.Store;
import com.fastshoppr.app.domain.model.StoreBrand;
import com.fastshoppr.app.domain.repository.AisleSignRepository;
import com.fastshoppr.app.domain.repository.ImageTextRecognitionRepository;
import com.fastshoppr.app.domain.repository.StoreRepository;
import com.fastshoppr.app.domain.time.Clock;
import com.fastshoppr.app.domain.usecase.CaptureAisleSignsUseCase;
import com.fastshoppr.app.domain.usecase.SaveAisleSignsUseCase;
import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@HiltAndroidTest
@RunWith(AndroidJUnit4.class)
public final class AisleSignConnectedFlowTest {

  @Rule public final HiltAndroidRule hiltRule = new HiltAndroidRule(this);

  @Inject CaptureImageStore imageStore;
  @Inject ImageTextRecognitionRepository recognitionRepository;
  @Inject CaptureAisleSignsUseCase captureSigns;
  @Inject SaveAisleSignsUseCase saveSigns;
  @Inject AisleSignRepository signRepository;
  @Inject StoreRepository storeRepository;
  @Inject IdGenerator idGenerator;
  @Inject Clock clock;

  private Store store;

  @Before
  public void setUp() {
    hiltRule.inject();
    store = storeRepository.findByBrand(StoreBrand.WALMART);
    signRepository.deleteByStore(store.getId());
  }

  @After
  public void tearDown() {
    imageStore.deleteAll();
    signRepository.deleteByStore(store.getId());
    recognitionRepository.close();
  }

  @Test
  public void photoTextIsConfirmedIntoRoomAndTemporaryImageIsDeleted() throws Exception {
    File photo = imageStore.newImageFile();
    try (FileOutputStream output = new FileOutputStream(photo)) {
      signBitmap().compress(Bitmap.CompressFormat.JPEG, 95, output);
    }

    List<AisleSignCandidate> candidates =
        captureSigns.execute(
            recognitionRepository.recognize(photo.getAbsolutePath()).get(45, TimeUnit.SECONDS));
    TestWait.waitFor(
        () ->
            assertTrue(
                candidates.stream()
                    .anyMatch(
                        candidate ->
                            "12".equals(candidate.getAisle())
                                && candidate.getCategoryText().toLowerCase().contains("dairy"))),
        5_000L);

    AisleSignCandidate candidate =
        candidates.stream()
            .filter(value -> "12".equals(value.getAisle()))
            .findFirst()
            .orElseThrow();
    saveSigns.execute(
        store.getId(),
        List.of(
            new SaveAisleSignsUseCase.AisleSignCandidateDraft(
                candidate.getRawOcrText(),
                List.of("dairy", "eggs"),
                candidate.getAisle(),
                candidate.getBay(),
                candidate.getConfidence())));
    imageStore.delete(photo.getAbsolutePath());

    assertFalse(imageStore.exists(photo.getAbsolutePath()));
    assertEquals(1, signRepository.getActiveByStore(store.getId()).size());
    assertEquals("12", signRepository.getActiveByStore(store.getId()).get(0).getAisle());
  }

  private static Bitmap signBitmap() {
    Bitmap bitmap = Bitmap.createBitmap(1200, 360, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(bitmap);
    canvas.drawColor(Color.WHITE);
    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    paint.setColor(Color.BLACK);
    paint.setTypeface(
        android.graphics.Typeface.create(
            android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));
    paint.setTextSize(110f);
    canvas.drawText("Aisle 12 Dairy Eggs", 40f, 200f, paint);
    return bitmap;
  }
}
