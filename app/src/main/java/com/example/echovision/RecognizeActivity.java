package com.example.echovision;

import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.util.Base64;
import android.util.Log;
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
import com.google.common.util.concurrent.ListenableFuture;

import com.android.volley.AuthFailureError;
import com.android.volley.DefaultRetryPolicy;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public class RecognizeActivity extends AppCompatActivity {

    private static final String TAG = "RecognizeActivity";
    private static final int    CAMERA_PERMISSION_CODE = 1001;
    /** Minimum ms between API calls – prevents flooding the server. */
    private static final long   FRAME_INTERVAL_MS = 2000;

    private PreviewView previewView;
    private TextView    personNameText;
    private TextView    statusText;
    private TextToSpeech tts;

    private FaceDetector faceDetector;
    private boolean useMLKitFaceDetector = false; // Toggle for ML Kit face detection
    private RequestQueue requestQueue;
    private Executor     analysisExecutor;

    // Family reference faces
    private final List<JSONObject> familyImagesBase64 = new ArrayList<>();
    private volatile boolean isFamilyLoading = false;
    private volatile boolean isFamilyReady   = false;
    private volatile String  familyLoadError  = null;

    // Real-time recognition state
    private volatile String  cacheKey          = null;
    private volatile boolean apiCallInProgress = false;
    private volatile long    lastFrameSentMs    = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recognize);

        previewView    = findViewById(R.id.previewView);
        personNameText = findViewById(R.id.personNameText);
        statusText     = findViewById(R.id.statusText);

        analysisExecutor = Executors.newSingleThreadExecutor();
        requestQueue     = Volley.newRequestQueue(this);

        // TTS
        tts = new TextToSpeech(this, s -> {
            if (s == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.US);
                tts.setSpeechRate(0.95f);
            }
        });

        // ML Kit fast face detector
        if (useMLKitFaceDetector) {
            FaceDetectorOptions opts = new FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .build();
            faceDetector = FaceDetection.getClient(opts);
        } else {
            faceDetector = null;
        }

        // Step 1: load family images → Step 2: cache on server → Step 3: start camera
        loadFamilyImages();
    }

    // ── Step 1: Load family images from PHP server ──────────────────────────
    private void loadFamilyImages() {
        if (isFamilyLoading) return;
        isFamilyLoading = true;
        isFamilyReady   = false;
        familyLoadError = null;
        setStatus("Loading family images…");

        new Thread(() -> {
            try {
                URL u = new URL(config.baseurl + "fetch_family.php");
                HttpURLConnection conn = (HttpURLConnection) u.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(10_000);
                conn.setReadTimeout(15_000);
                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK)
                    throw new IOException("HTTP " + conn.getResponseCode());

                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();

                JSONArray arr = new JSONArray(sb.toString());
                familyImagesBase64.clear();
                int loaded = 0;

                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    String name     = obj.getString("personname");
                    String photoUrl = config.imgurl + obj.getString("personimage");
                    byte[] bytes    = downloadBytes(photoUrl);
                    if (bytes == null) continue;
                    BitmapFactory.Options bOpts = new BitmapFactory.Options();
                    bOpts.inSampleSize = 2;
                    Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bOpts);
                    if (bmp == null) continue;

// 🔥 resize to max 600px
                    bmp = resizeBitmap(bmp, 600);

// 🔥 compress quality
                    String compressedBase64 = bitmapToBase64(bmp,70);

                    JSONObject ref = new JSONObject();
                    ref.put("name", name);
                    ref.put("image", compressedBase64);
                    familyImagesBase64.add(ref);
                    loaded++;
                }

                int finalLoaded = loaded;
                if (loaded == 0) {
                    familyLoadError = arr.length() == 0 ? "No family images on server" : "Failed to download images";
                    setStatus(familyLoadError);
                } else {
                    isFamilyReady = true;
                    setStatus("Family ready (" + finalLoaded + "). Caching on server…");
                    cacheReferencesOnServer();
                }

            } catch (Exception e) {
                Log.e(TAG, "loadFamilyImages error", e);
                familyLoadError = "Failed to load family images";
                setStatus(familyLoadError);
            } finally {
                isFamilyLoading = false;
            }
        }).start();
    }

    private Bitmap resizeBitmap(Bitmap original, int maxSize) {
        int width = original.getWidth();
        int height = original.getHeight();

        float ratio = (float) width / height;

        if (width > height) {
            width = maxSize;
            height = (int) (width / ratio);
        } else {
            height = maxSize;
            width = (int) (height * ratio);
        }

        return Bitmap.createScaledBitmap(original, width, height, true);
    }

    // ── Step 2: POST reference faces to server → get cache_key ─────────────
    private void cacheReferencesOnServer() {
        try {
            JSONObject body = new JSONObject();
            JSONArray refArray = new JSONArray();
            for (JSONObject ref : familyImagesBase64) refArray.put(ref);
            body.put("reference_faces", refArray);

            JsonObjectRequest req = new JsonObjectRequest(
                    Request.Method.POST,
                    config.DJANGO_CACHE_REFS,
                    body,
                    response -> {
                        cacheKey = response.optString("cache_key", null);
                        int count = response.optInt("count", 0);
                        Log.d(TAG, "References cached: key=" + cacheKey + " count=" + count);
                        setStatus("Ready – scanning…");
                        startCamera();
                    },
                    error -> {
                        Log.e(TAG, "cache-references failed: " + error);
                        // Fallback: start camera without cache (sends full refs per request)
                        setStatus("Ready (no server cache) – scanning…");
                        startCamera();
                    }
            ) {
                @Override public Map<String, String> getHeaders() throws AuthFailureError {
                    Map<String, String> h = new HashMap<>();
                    h.put("Content-Type", "application/json");
                    return h;
                }
            };
            req.setRetryPolicy(new DefaultRetryPolicy(30_000, 1, 1f));
            requestQueue.add(req);
        } catch (Exception e) {
            Log.e(TAG, "cacheReferencesOnServer error", e);
            startCamera();
        }
    }

    // ── Step 3: Start CameraX ───────────────────────────────────────────────
    private void startCamera() {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{android.Manifest.permission.CAMERA}, CAMERA_PERMISSION_CODE);
            return;
        }
        ListenableFuture<ProcessCameraProvider> future =
                ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                bindCamera(future.get());
            } catch (ExecutionException | InterruptedException e) {
                Log.e(TAG, "CameraX start failed", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void bindCamera(ProcessCameraProvider cameraProvider) {
        CameraSelector selector = new CameraSelector.Builder()
                .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                .build();
        // Live preview
        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());
        // Frame analysis
        ImageAnalysis analysis = new ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();
        analysis.setAnalyzer(analysisExecutor, this::analyzeFrame);
        cameraProvider.unbindAll();
        cameraProvider.bindToLifecycle(this, selector, preview, analysis);
    }

    // ── Step 4: Per-frame analysis ──────────────────────────────────────────
    private void analyzeFrame(ImageProxy imageProxy) {
        try {
            long now = System.currentTimeMillis();
            if (apiCallInProgress
                    || (now - lastFrameSentMs) < FRAME_INTERVAL_MS
                    || !isFamilyReady) {
                return;
            }
            Bitmap bitmap = imageProxyToBitmap(imageProxy);
            if (bitmap == null) return;

            // Rotate to match device orientation
            int rotation = imageProxy.getImageInfo().getRotationDegrees();
            if (rotation != 0) {
                Matrix m = new Matrix();
                m.postRotate(rotation);
                bitmap = Bitmap.createBitmap(bitmap, 0, 0,
                        bitmap.getWidth(), bitmap.getHeight(), m, true);
            }

            final Bitmap finalBitmap = bitmap;
            if (useMLKitFaceDetector && faceDetector != null) {
                InputImage inputImage = InputImage.fromBitmap(finalBitmap, 0);
                faceDetector.process(inputImage)
                        .addOnSuccessListener(faces -> {
                            if (!faces.isEmpty()) {
                                Bitmap cropped = cropFace(finalBitmap,
                                        faces.get(0).getBoundingBox());
                                if (cropped != null) {
                                    lastFrameSentMs   = System.currentTimeMillis();
                                    apiCallInProgress = true;
                                    sendToRecognizeApi(cropped);
                                }
                            }
                        })
                        .addOnFailureListener(e ->
                                Log.w(TAG, "face detect error: " + e.getMessage()));
            } else {
                // ML Kit disabled: send full frame to API
                lastFrameSentMs   = System.currentTimeMillis();
                apiCallInProgress = true;
                sendToRecognizeApi(finalBitmap);
            }
        } finally {
            imageProxy.close();
        }
    }

    // ── Step 5: Send cropped face to Django ─────────────────────────────────
    private void sendToRecognizeApi(Bitmap faceBitmap) {
        try {
            JSONObject body = new JSONObject();
// 🔥 resize before sending (important for speed)
            Bitmap resizedFace = resizeBitmap(faceBitmap, 600);

// 🔥 compress + convert
            body.put("image", bitmapToBase64(resizedFace, 70));
            if (cacheKey != null) {
                // Fast path – server has references cached
                body.put("cache_key", cacheKey);
            } else {
                // Fallback – send full reference list inline
                JSONArray refArray = new JSONArray();
                for (JSONObject ref : familyImagesBase64) refArray.put(ref);
                body.put("reference_faces", refArray);
            }

            JsonObjectRequest req = new JsonObjectRequest(
                    Request.Method.POST,
                    config.DJANGO_FACE_RECOG,
                    body,
                    response -> {
                        apiCallInProgress = false;
                        boolean matched = response.optBoolean("matched", false);
                        if (matched) {
                            String name       = response.optString("name", "Unknown");
                            double confidence = response.optDouble("confidence", 0.0);
                            String msg = name + " (" + String.format("%.0f", confidence * 100) + "%)";
                            runOnUiThread(() -> personNameText.setText(msg));
                            if (tts != null) tts.speak(name, TextToSpeech.QUEUE_FLUSH, null, null);
                        } else {
                            runOnUiThread(() -> personNameText.setText("No match found"));
                        }
                    },
                    error -> {
                        apiCallInProgress = false;
                        Log.e(TAG, "recognize API error: " + error);
                        runOnUiThread(() -> personNameText.setText("API error"));
                    }
            ) {
                @Override public Map<String, String> getHeaders() throws AuthFailureError {
                    Map<String, String> h = new HashMap<>();
                    h.put("Content-Type", "application/json");
                    return h;
                }
            };
            req.setRetryPolicy(new DefaultRetryPolicy(240_000, 3, 1f));
            requestQueue.add(req);
        } catch (Exception e) {
            apiCallInProgress = false;
            Log.e(TAG, "sendToRecognizeApi error", e);
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /** Convert an ImageProxy (YUV_420_888) from CameraX to a Bitmap. */
    private Bitmap imageProxyToBitmap(ImageProxy image) {
        try {
            @SuppressLint("UnsafeOptInUsageError")
            android.media.Image yuvImage = image.getImage();
            if (yuvImage == null) return null;

            ByteBuffer yBuffer = yuvImage.getPlanes()[0].getBuffer();
            ByteBuffer uBuffer = yuvImage.getPlanes()[1].getBuffer();
            ByteBuffer vBuffer = yuvImage.getPlanes()[2].getBuffer();

            int ySize = yBuffer.remaining();
            int uSize = uBuffer.remaining();
            int vSize = vBuffer.remaining();

            byte[] nv21 = new byte[ySize + uSize + vSize];
            yBuffer.get(nv21, 0, ySize);
            vBuffer.get(nv21, ySize, vSize);
            uBuffer.get(nv21, ySize + vSize, uSize);

            YuvImage yuv = new YuvImage(nv21, ImageFormat.NV21, image.getWidth(), image.getHeight(), null);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            yuv.compressToJpeg(new Rect(0, 0, image.getWidth(), image.getHeight()), 100, out);
            byte[] jpegBytes = out.toByteArray();
            Bitmap bmp = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.length);
            if (bmp != null && bmp.getConfig() != Bitmap.Config.ARGB_8888) {
                Bitmap colorBmp = bmp.copy(Bitmap.Config.ARGB_8888, false);
                return colorBmp;
            }
            return bmp;
        } catch (Exception e) {
            Log.e(TAG, "imageProxyToBitmap error", e);
            return null;
        }
    }

    private Bitmap cropFace(Bitmap bitmap, Rect box) {
        int x = Math.max(box.left, 0);
        int y = Math.max(box.top, 0);
        int w = Math.min(box.width(),  bitmap.getWidth()  - x);
        int h = Math.min(box.height(), bitmap.getHeight() - y);
        if (w <= 0 || h <= 0) return null;
        return Bitmap.createBitmap(bitmap, x, y, w, h);
    }

    private String bitmapToBase64(Bitmap bitmap, int quality) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos);
        byte[] byteArray = baos.toByteArray();
        return Base64.encodeToString(byteArray, Base64.NO_WRAP);
    }

    private static byte[] downloadBytes(String urlStr) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(10_000);
            conn.setReadTimeout(15_000);
            conn.setInstanceFollowRedirects(true);
            try (InputStream is = conn.getInputStream();
                 ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[16 * 1024];
                int n;
                while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                return bos.toByteArray();
            }
        } catch (Exception e) { return null; }
    }

    private void setStatus(String msg) {
        runOnUiThread(() -> { if (statusText != null) statusText.setText(msg); });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_CODE
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            setStatus("Camera permission denied");
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
