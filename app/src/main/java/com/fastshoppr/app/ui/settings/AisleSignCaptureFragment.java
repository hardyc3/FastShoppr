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

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.fastshoppr.app.R;
import com.fastshoppr.app.databinding.FragmentAisleSignCaptureBinding;
import com.fastshoppr.app.domain.port.CaptureImageStorage;
import com.fastshoppr.app.ui.common.AppSettingsOpener;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.common.util.concurrent.ListenableFuture;
import dagger.hilt.android.AndroidEntryPoint;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import javax.inject.Inject;

@AndroidEntryPoint
public final class AisleSignCaptureFragment extends Fragment {

  private FragmentAisleSignCaptureBinding binding;
  private AisleSignCaptureViewModel viewModel;
  private AisleSignReviewAdapter adapter;
  private ActivityResultLauncher<String> cameraPermissionLauncher;
  private ProcessCameraProvider cameraProvider;
  private ImageCapture imageCapture;
  private boolean permissionDenied;
  private boolean permissionRequested;
  private java.util.List<com.fastshoppr.app.domain.model.AisleSignCandidate> shownCandidates =
      java.util.List.of();

  @Inject CaptureImageStorage imageStore;
  @Inject ExecutorService executor;
  private final Handler mainHandler = new Handler(Looper.getMainLooper());

  @Override
  public void onCreate(@Nullable Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    cameraPermissionLauncher =
        registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            granted -> {
              if (granted) {
                permissionDenied = false;
                ensureCamera();
              } else {
                permissionDenied = true;
                renderPermission();
              }
            });
  }

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentAisleSignCaptureBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    viewModel = new ViewModelProvider(this).get(AisleSignCaptureViewModel.class);
    adapter = new AisleSignReviewAdapter(this::updateSaveButton);
    binding.reviewRows.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.reviewRows.setAdapter(adapter);
    binding.toolbar.setTitle(R.string.aisle_sign_capture_title);
    binding.toolbar.setNavigationContentDescription(R.string.action_back);
    binding.toolbar.setNavigationOnClickListener(
        v -> Navigation.findNavController(v).popBackStack());
    binding.btnAllowCamera.setOnClickListener(v -> requestCamera());
    binding.btnOpenSettings.setOnClickListener(v -> AppSettingsOpener.open(this));
    binding.btnCapture.setOnClickListener(v -> capturePhoto());
    binding.btnDiscard.setOnClickListener(v -> viewModel.discard());
    binding.btnSaveSigns.setOnClickListener(v -> viewModel.save(adapter.drafts()));
    viewModel.getState().observe(getViewLifecycleOwner(), this::render);
    viewModel
        .getFinishedEvent()
        .observe(
            getViewLifecycleOwner(),
            event -> {
              Boolean success = event.getContentIfNotHandled();
              if (success == null || binding == null) {
                return;
              }
              if (success) {
                Navigation.findNavController(binding.getRoot()).popBackStack();
              } else {
                Snackbar.make(
                        binding.getRoot(),
                        R.string.aisle_sign_operation_failed,
                        Snackbar.LENGTH_LONG)
                    .show();
              }
            });
    updatePermissionUi();
  }

  @Override
  public void onStart() {
    super.onStart();
    if (hasCameraPermission()) {
      ensureCamera();
    }
  }

  @Override
  public void onStop() {
    unbindCamera();
    super.onStop();
  }

  private boolean hasCameraPermission() {
    return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
        == PackageManager.PERMISSION_GRANTED;
  }

  private void requestCamera() {
    if (hasCameraPermission()) {
      ensureCamera();
      return;
    }
    if (permissionRequested && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
      renderPermission();
      return;
    }
    if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
      new MaterialAlertDialogBuilder(requireContext())
          .setTitle(R.string.camera_permission_title)
          .setMessage(R.string.aisle_sign_camera_permission_rationale)
          .setNegativeButton(android.R.string.cancel, null)
          .setPositiveButton(
              R.string.ok,
              (dialog, which) -> {
                permissionRequested = true;
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
              })
          .show();
      return;
    }
    permissionRequested = true;
    cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
  }

  private void renderPermission() {
    if (binding == null) {
      return;
    }
    boolean granted = hasCameraPermission();
    boolean needsSettings =
        permissionDenied
            && permissionRequested
            && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA);
    binding.permissionPanel.setVisibility(granted ? View.GONE : View.VISIBLE);
    binding.btnAllowCamera.setVisibility(needsSettings ? View.GONE : View.VISIBLE);
    binding.btnOpenSettings.setVisibility(needsSettings ? View.VISIBLE : View.GONE);
    binding.permissionMessage.setText(
        permissionDenied
            ? R.string.aisle_sign_camera_permission_denied
            : R.string.aisle_sign_camera_permission_message);
    binding.btnCapture.setEnabled(granted && imageCapture != null);
  }

  private void updatePermissionUi() {
    permissionDenied = !hasCameraPermission() && permissionRequested;
    renderPermission();
  }

  private void ensureCamera() {
    if (binding == null || !isAdded() || !hasCameraPermission()) {
      return;
    }
    ListenableFuture<ProcessCameraProvider> future =
        ProcessCameraProvider.getInstance(requireContext());
    future.addListener(
        () -> {
          if (binding == null || !isAdded()) {
            return;
          }
          try {
            cameraProvider = future.get();
            bindCamera();
          } catch (ExecutionException | RuntimeException error) {
            showError(R.string.camera_unavailable);
          } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            showError(R.string.camera_unavailable);
          }
        },
        ContextCompat.getMainExecutor(requireContext()));
  }

  private void bindCamera() {
    if (binding == null || cameraProvider == null) {
      return;
    }
    try {
      Preview preview = new Preview.Builder().build();
      preview.setSurfaceProvider(binding.previewView.getSurfaceProvider());
      imageCapture =
          new ImageCapture.Builder()
              .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
              .build();
      cameraProvider.unbindAll();
      cameraProvider.bindToLifecycle(
          getViewLifecycleOwner(), CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture);
      renderPermission();
    } catch (RuntimeException error) {
      imageCapture = null;
      showError(R.string.camera_unavailable);
    }
  }

  private void capturePhoto() {
    if (imageCapture == null) {
      showError(R.string.camera_unavailable);
      return;
    }
    binding.btnCapture.setEnabled(false);
    executor.execute(
        () -> {
          File photo;
          try {
            photo = imageStore.newImageFile();
          } catch (IOException | RuntimeException error) {
            mainHandler.post(() -> showError(R.string.camera_capture_failed));
            mainHandler.post(() -> binding.btnCapture.setEnabled(true));
            return;
          }
          mainHandler.post(() -> startCapture(photo));
        });
  }

  private void startCapture(File photo) {
    imageCapture.takePicture(
        new ImageCapture.OutputFileOptions.Builder(photo).build(),
        ContextCompat.getMainExecutor(requireContext()),
        new ImageCapture.OnImageSavedCallback() {
          @Override
          public void onImageSaved(@NonNull ImageCapture.OutputFileResults result) {
            if (binding == null) {
              imageStore.delete(photo.getAbsolutePath());
              return;
            }
            viewModel.onPhotoCaptured(photo.getAbsolutePath());
          }

          @Override
          public void onError(@NonNull ImageCaptureException error) {
            imageStore.delete(photo.getAbsolutePath());
            if (binding != null) {
              showError(R.string.camera_capture_failed);
            }
          }
        });
  }

  private void render(AisleSignCaptureViewModel.UiState state) {
    if (binding == null) {
      return;
    }
    boolean review = !state.candidates().isEmpty();
    binding.reviewPanel.setVisibility(review ? View.VISIBLE : View.GONE);
    binding.cameraPanel.setVisibility(review ? View.GONE : View.VISIBLE);
    binding.cameraActions.setVisibility(review ? View.GONE : View.VISIBLE);
    binding.recognitionProgress.setVisibility(
        state.recognizing() || state.saving() ? View.VISIBLE : View.GONE);
    binding.btnCapture.setEnabled(
        !state.recognizing() && !state.saving() && hasCameraPermission() && imageCapture != null);
    binding.btnSaveSigns.setEnabled(!state.saving() && adapter.canSave());
    binding.btnDiscard.setEnabled(!state.saving());
    if (review && state.candidates() != shownCandidates) {
      shownCandidates = state.candidates();
      adapter.submit(state.candidates());
      binding.btnSaveSigns.setEnabled(!state.saving() && adapter.canSave());
    }
    int errorRes =
        state.error() == null
            ? 0
            : switch (state.error()) {
              case OCR_FAILED -> R.string.aisle_sign_ocr_failed;
              case EMPTY_OCR -> R.string.aisle_sign_ocr_empty;
              case SAVE_FAILED -> R.string.aisle_sign_save_failed;
              case AISLE_REQUIRED -> R.string.aisle_sign_aisle_required;
            };
    binding.errorMessage.setVisibility(errorRes == 0 ? View.GONE : View.VISIBLE);
    if (errorRes != 0) {
      binding.errorMessage.setText(errorRes);
    }
    renderPermission();
  }

  private void updateSaveButton() {
    if (binding == null) {
      return;
    }
    AisleSignCaptureViewModel.UiState current =
        viewModel == null ? null : viewModel.getState().getValue();
    boolean saving = current != null && current.saving();
    binding.btnSaveSigns.setEnabled(!saving && adapter.canSave());
  }

  private void showError(int message) {
    if (binding != null) {
      binding.errorMessage.setText(message);
      binding.errorMessage.setVisibility(View.VISIBLE);
    }
  }

  private void unbindCamera() {
    if (cameraProvider != null) {
      cameraProvider.unbindAll();
    }
    imageCapture = null;
  }

  @Override
  public void onDestroyView() {
    unbindCamera();
    super.onDestroyView();
    binding = null;
    adapter = null;
  }
}
