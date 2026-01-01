package com.example.projectcomvis;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.graphics.RectF;
import android.media.Image;
import android.os.Bundle;
import android.util.Log;
import android.util.Size;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.tasks.Task;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private PreviewView viewFinder;
    private OverlayView overlayView;
    private TextView tvStatus, tvInference;
    private View viewDangerFlash;

    private ExecutorService cameraExecutor;
    private FaceDetector faceDetector;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 1. Setup UI
        viewFinder = findViewById(R.id.viewFinder);
        overlayView = findViewById(R.id.overlayView);
        tvStatus = findViewById(R.id.tv_status);
        tvInference = findViewById(R.id.tv_inference);
        viewDangerFlash = findViewById(R.id.view_danger_flash);

        // 2. Setup Detektor Wajah (ML Kit)
        // PENTING: CLASSIFICATION_MODE_ALL wajib ada biar bisa baca mata
        FaceDetectorOptions options = new FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_NONE)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .build();
        faceDetector = FaceDetection.getClient(options);

        cameraExecutor = Executors.newSingleThreadExecutor();

        // 3. Cek Izin Kamera
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, 101);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                // Setup Preview (Layar Kamera)
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(viewFinder.getSurfaceProvider());

                // Setup Analisa Gambar (Untuk Tracking Wajah)
                ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                        .setTargetResolution(new Size(480, 640)) // Resolusi Analisa
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();

                imageAnalysis.setAnalyzer(cameraExecutor, new ImageAnalysis.Analyzer() {
                    @Override
                    public void analyze(@NonNull ImageProxy imageProxy) {
                        processImage(imageProxy);
                    }
                });

                // Pilih Kamera Depan
                CameraSelector cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA;

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis);

            } catch (ExecutionException | InterruptedException e) {
                Log.e("Camera", "Gagal start kamera", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    // --- LOGIKA UTAMA TRACKING ---
    @SuppressLint("UnsafeOptInUsageError")
    private void processImage(ImageProxy imageProxy) {
        Image mediaImage = imageProxy.getImage();
        if (mediaImage != null) {
            InputImage image = InputImage.fromMediaImage(mediaImage, imageProxy.getImageInfo().getRotationDegrees());
            long startTime = System.currentTimeMillis();

            Task<List<Face>> result = faceDetector.process(image)
                    .addOnSuccessListener(faces -> {
                        // Kalau sukses deteksi
                        long inferenceTime = System.currentTimeMillis() - startTime;
                        // Panggil fungsi penggambar kotak
                        drawFaceBoxes(faces, imageProxy.getWidth(), imageProxy.getHeight(), inferenceTime);
                    })
                    .addOnFailureListener(e -> {
                        // Kalau gagal
                        Log.e("Detector", "Gagal deteksi", e);
                    })
                    .addOnCompleteListener(task -> {
                        // Wajib tutup imageProxy biar ga macet
                        imageProxy.close();
                    });
        } else {
            imageProxy.close();
        }
    }

    // --- LOGIKA MENGGAMBAR KOTAK & DETEKSI MATA MEREM ---
    private void drawFaceBoxes(List<Face> faces, int imageWidth, int imageHeight, long inferenceTime) {
        runOnUiThread(() -> {
            List<OverlayView.Box> boxes = new ArrayList<>();

            // Rumus Skala (Penting biar kotak pas di muka)
            float scaleX = overlayView.getWidth() / (float) imageHeight;
            float scaleY = overlayView.getHeight() / (float) imageWidth;

            boolean isAllSafe = true; // Anggap aman dulu

            for (Face face : faces) {
                Rect bounds = face.getBoundingBox();

                // 1. Ambil Data Mata (Nilai 0.0 - 1.0)
                Float leftEyeObj = face.getLeftEyeOpenProbability();
                Float rightEyeObj = face.getRightEyeOpenProbability();

                // Konversi ke float, jika null anggap -1
                float leftEye = (leftEyeObj != null) ? leftEyeObj : -1f;
                float rightEye = (rightEyeObj != null) ? rightEyeObj : -1f;

                // 2. Cek Apakah Merem? (Threshold 0.5 atau 0.4)
                // Jika mata terdeteksi DAN nilainya di bawah 0.5, berarti tertutup
                boolean isLeftClosed = (leftEye != -1f && leftEye < 0.5f);
                boolean isRightClosed = (rightEye != -1f && rightEye < 0.5f);

                String label = "SAFE";

                // Jika KEDUA mata tertutup -> NGANTUK
                if (isLeftClosed && isRightClosed) {
                    label = "DROWSY";
                    isAllSafe = false;
                }

                // 3. Hitung Koordinat Kotak (Mirroring Kamera Depan)
                float left = overlayView.getWidth() - (bounds.right * scaleX);
                float top = bounds.top * scaleY;
                float right = overlayView.getWidth() - (bounds.left * scaleX);
                float bottom = bounds.bottom * scaleY;

                RectF mappedRect = new RectF(left, top, right, bottom);

                // Masukkan ke daftar kotak untuk digambar
                // Score kita pakai probability mata biar bisa dilihat angkanya
                boxes.add(new OverlayView.Box(mappedRect, label, leftEye));
            }

            // 4. Update UI Status Dashboard
            tvInference.setText(inferenceTime + " ms");

            if (faces.isEmpty()) {
                tvStatus.setText("NO DRIVER");
                tvStatus.setTextColor(getColor(R.color.white));
                viewDangerFlash.setAlpha(0f);
            } else if (!isAllSafe) {
                // --- KONDISI BAHAYA (MEREM) ---
                tvStatus.setText("WARNING!");
                tvStatus.setTextColor(getColor(R.color.neon_red));
                viewDangerFlash.setAlpha(0.6f); // Layar Merah Nyala
            } else {
                // --- KONDISI AMAN (MELEK) ---
                tvStatus.setText("SYSTEM ACTIVE");
                tvStatus.setTextColor(getColor(R.color.neon_green));
                viewDangerFlash.setAlpha(0f); // Layar Merah Mati
            }

            overlayView.setResults(boxes);
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 101 && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            Toast.makeText(this, "Izin kamera diperlukan", Toast.LENGTH_SHORT).show();
        }
    }
}