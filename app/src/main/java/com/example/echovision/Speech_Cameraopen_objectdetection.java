package com.example.echovision;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.util.Base64;
import android.util.Log;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.Request;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import com.google.common.util.concurrent.ListenableFuture;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Speech_Cameraopen_objectdetection extends AppCompatActivity {

    private static final int REQUEST_CAMERA_PERMISSION = 100;
    private static final String SERVER_URL = "http://172.20.10.10:8000/api/detect/";

    private PreviewView previewView;
    private TextView objectName;

    private ExecutorService cameraExecutor;
    private boolean isProcessing = false;

    private TextToSpeech tts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_speech_cameraopen_objectdetection);

        previewView = findViewById(R.id.previewView);
        objectName = findViewById(R.id.objectName);

        objectName.setText("Camera Starting...");

        cameraExecutor = Executors.newSingleThreadExecutor();

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.US);
            }
        });

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA},
                    REQUEST_CAMERA_PERMISSION);

        } else {
            startCamera();
        }
    }

    private void startCamera() {

        ListenableFuture<ProcessCameraProvider> future =
                ProcessCameraProvider.getInstance(this);

        future.addListener(() -> {
            try {
                ProcessCameraProvider provider = future.get();

                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();

                analysis.setAnalyzer(cameraExecutor, image -> {

                    if (!isProcessing) {
                        isProcessing = true;

                        Bitmap bitmap = imageProxyToBitmap(image);

                        if (bitmap != null) {



                            Bitmap resized = Bitmap.createScaledBitmap(bitmap, 416, 416, false);
                            String base64 = bitmapToBase64(resized);

                            detectObjectsViaAPI(base64);
                        } else {
                            isProcessing = false;
                        }
                    }

                    image.close();
                });

                provider.unbindAll();

                provider.bindToLifecycle(
                        this,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                );

            } catch (Exception e) {
                e.printStackTrace();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void detectObjectsViaAPI(String base64Image) {

        try {
            JSONObject body = new JSONObject();
            body.put("image", base64Image);

            JsonObjectRequest request = new JsonObjectRequest(
                    Request.Method.POST,
                    SERVER_URL,
                    body,

                    response -> {

                        Log.d("API_RESPONSE", response.toString());

                        try {
                            JSONArray detections = response.optJSONArray("detections");

                            String message = "No objects detected";

                            if (detections != null && detections.length() > 0) {

                                JSONObject obj = detections.getJSONObject(0);

                                String label = obj.getString("label");
                                String position = obj.optString("position", "center");

                                if (position.equals("center") || position.equals("front")) {
                                    message = label + " in front of you";
                                } else {
                                    message = label + " on your " + position;
                                }
                            }

                            String finalMessage = message;

                            runOnUiThread(() -> {
                                objectName.setText(finalMessage);
                                speak(finalMessage);
                            });

                        } catch (Exception e) {
                            runOnUiThread(() -> objectName.setText("Parsing Error"));
                        }

                        isProcessing = false;
                    },

                    error -> {
                        Log.e("API_ERROR", error.toString());

                        runOnUiThread(() ->
                                objectName.setText("Connection Error")
                        );

                        isProcessing = false;
                    }
            );

            request.setRetryPolicy(new DefaultRetryPolicy(
                    15000, 1, 1
            ));

            Volley.newRequestQueue(this).add(request);

        } catch (Exception e) {
            e.printStackTrace();
            isProcessing = false;
        }
    }

    private void speak(String text) {
        if (tts != null) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tts");
        }
    }

    private String bitmapToBase64(Bitmap bitmap) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 60, out);
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }

    private Bitmap imageProxyToBitmap(ImageProxy imageProxy) {
        try {
            ImageProxy.PlaneProxy[] planes = imageProxy.getPlanes();

            ByteBuffer yBuffer = planes[0].getBuffer();
            ByteBuffer uBuffer = planes[1].getBuffer();
            ByteBuffer vBuffer = planes[2].getBuffer();

            int ySize = yBuffer.remaining();
            int uSize = uBuffer.remaining();
            int vSize = vBuffer.remaining();

            byte[] nv21 = new byte[ySize + uSize + vSize];

            yBuffer.get(nv21, 0, ySize);
            vBuffer.get(nv21, ySize, vSize);
            uBuffer.get(nv21, ySize + vSize, uSize);

            YuvImage yuvImage = new YuvImage(
                    nv21,
                    ImageFormat.NV21,
                    imageProxy.getWidth(),
                    imageProxy.getHeight(),
                    null
            );

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            yuvImage.compressToJpeg(
                    new Rect(0, 0, imageProxy.getWidth(), imageProxy.getHeight()),
                    75,
                    out
            );

            byte[] imageBytes = out.toByteArray();

            return BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);

        } catch (Exception e) {
            e.printStackTrace();
            return null;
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