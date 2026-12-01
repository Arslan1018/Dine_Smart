package com.arslan.dinesmart.view;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.Image;
import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.OptIn;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ExperimentalGetImage;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.util.Session;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ScanActivity extends AppCompatActivity {

    private static final String TAG = "DineSmart";

    private PreviewView previewView;
    private TextView tvInstruction;
    private View layoutPermissionDenied;
    private View btnManualInputDenied;

    private ExecutorService cameraExecutor;
    private ProcessCameraProvider cameraProvider;
    private BarcodeScanner barcodeScanner;

    private boolean isScanned = false;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    startCamera();
                } else {
                    showPermissionDeniedState();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan);

        previewView = findViewById(R.id.previewView);
        tvInstruction = findViewById(R.id.tvInstruction);
        layoutPermissionDenied = findViewById(R.id.layoutPermissionDenied);
        btnManualInputDenied = findViewById(R.id.btnManualInputDenied);

        cameraExecutor = Executors.newSingleThreadExecutor();

        BarcodeScannerOptions options = new BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build();
        barcodeScanner = BarcodeScanning.getClient(options);

        btnManualInputDenied.setOnClickListener(v -> showManualTableInputDialog());

        checkCameraPermission();
    }

    private void checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void showPermissionDeniedState() {
        previewView.setVisibility(View.GONE);
        tvInstruction.setVisibility(View.GONE);
        layoutPermissionDenied.setVisibility(View.VISIBLE);
    }

    private void startCamera() {
        previewView.setVisibility(View.VISIBLE);
        tvInstruction.setVisibility(View.VISIBLE);
        layoutPermissionDenied.setVisibility(View.GONE);

        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);
        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();

                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();

                imageAnalysis.setAnalyzer(cameraExecutor, this::analyzeImage);

                CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis);

            } catch (Exception e) {
                Log.e(TAG, "Camera initialization failed: " + e.getMessage());
                Toast.makeText(this, "Failed to start camera", Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @OptIn(markerClass = ExperimentalGetImage.class)
    private void analyzeImage(ImageProxy imageProxy) {
        Image mediaImage = imageProxy.getImage();
        if (mediaImage != null && !isScanned) {
            InputImage image = InputImage.fromMediaImage(mediaImage, imageProxy.getImageInfo().getRotationDegrees());
            barcodeScanner.process(image)
                    .addOnSuccessListener(barcodes -> {
                        if (isScanned) {
                            imageProxy.close();
                            return;
                        }
                        for (Barcode barcode : barcodes) {
                            String rawValue = barcode.getRawValue();
                            if (rawValue != null) {
                                parseAndHandleQR(rawValue);
                                break;
                            }
                        }
                        imageProxy.close();
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Barcode processing failed: " + e.getMessage());
                        imageProxy.close();
                    });
        } else {
            imageProxy.close();
        }
    }

    private void parseAndHandleQR(String qrContent) {
        if (qrContent == null || qrContent.trim().isEmpty()) {
            return;
        }

        isScanned = true;
        int tableNum = 0;

        // Check if table number exists in QR content (e.g. "spicegarden|table5" or "table5")
        if (qrContent.toLowerCase().contains("table")) {
            try {
                String digitsOnly = qrContent.replaceAll("[^0-9]", "");
                if (!digitsOnly.isEmpty()) {
                    tableNum = Integer.parseInt(digitsOnly);
                }
            } catch (NumberFormatException ignored) {}
        }

        final int finalTableNum = tableNum;
        runOnUiThread(() -> {
            if (finalTableNum > 0) {
                Session.getInstance().tableNumber = finalTableNum;
                Toast.makeText(ScanActivity.this, "Table #" + finalTableNum + " scanned!", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(ScanActivity.this, "QR Scanned! Opening Menu...", Toast.LENGTH_SHORT).show();
            }
            startActivity(new Intent(ScanActivity.this, MenuActivity.class));
            finish();
        });
    }

    private void showManualTableInputDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Enter Table Number");

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint("e.g. 5");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        input.setLayoutParams(lp);

        builder.setView(input);

        builder.setPositiveButton("OK", (dialog, which) -> {
            String text = input.getText().toString().trim();
            if (!text.isEmpty()) {
                try {
                    int tableNum = Integer.parseInt(text);
                    if (tableNum > 0) {
                        Session.getInstance().tableNumber = tableNum;
                        startActivity(new Intent(ScanActivity.this, MenuActivity.class));
                        finish();
                    } else {
                        Toast.makeText(ScanActivity.this, "Please enter a valid table number", Toast.LENGTH_SHORT).show();
                    }
                } catch (NumberFormatException e) {
                    Toast.makeText(ScanActivity.this, "Invalid number", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(ScanActivity.this, "Table number cannot be empty", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
        }
        if (barcodeScanner != null) {
            barcodeScanner.close();
        }
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
    }
}