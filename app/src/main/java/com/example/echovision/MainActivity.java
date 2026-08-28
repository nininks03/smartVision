package com.example.echovision;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.view.KeyEvent;

import androidx.appcompat.app.AppCompatActivity;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;

import org.json.JSONObject;
import org.json.JSONArray;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Locale;
import android.util.Base64;

public class MainActivity extends AppCompatActivity {

    private TextToSpeech tts;
    private SpeechRecognizer speechRecognizer;

    private String instructionMsg = "Say register or login. You can also say detect.";

    // 🔥 CHANGE THIS TO YOUR PC IP
    private String SERVER_URL = "http://172.20.10.10:8000/api/detect/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.US);

                tts.speak("Welcome to SmartVision. " + instructionMsg,
                        TextToSpeech.QUEUE_FLUSH, null, "welcome");

                startVoiceListening();
            }
        });
    }

    // =========================
    // VOICE LISTENING
    // =========================
    private void startVoiceListening() {

        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);

        speechRecognizer.setRecognitionListener(new RecognitionListener() {

            @Override public void onReadyForSpeech(Bundle params) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float rmsdB) {}
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() {}

            @Override
            public void onError(int error) {
                retry();
            }

            @Override
            public void onResults(Bundle results) {

                ArrayList<String> matches =
                        results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);

                if (matches != null && !matches.isEmpty()) {

                    String command = matches.get(0).toLowerCase();

                    if (command.contains("register")) {
                        startActivity(new Intent(MainActivity.this, RegistrationActivity.class));

                    } else if (command.contains("login")) {
                        startActivity(new Intent(MainActivity.this, LoginActivity.class));

                    } else if (command.contains("detect")) {
                        tts.speak("Starting object detection",
                                TextToSpeech.QUEUE_FLUSH, null, null);

                        // 🔥 CALL BACKEND
                        sendDummyImage(); // replace with real camera later

                    } else {
                        retry();
                    }
                }
            }

            @Override public void onPartialResults(Bundle partialResults) {}
            @Override public void onEvent(int eventType, Bundle params) {}
        });

        speechRecognizer.startListening(intent);
    }

    // =========================
    // SEND IMAGE TO BACKEND
    // =========================
    private void sendDummyImage() {

        // ⚠️ For now sending blank image (test API)
        Bitmap bitmap = Bitmap.createBitmap(224, 224, Bitmap.Config.ARGB_8888);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos);

        String base64 = Base64.encodeToString(baos.toByteArray(), Base64.DEFAULT);

        try {
            JSONObject json = new JSONObject();
            json.put("image", base64);

            JsonObjectRequest request = new JsonObjectRequest(
                    Request.Method.POST,
                    SERVER_URL,
                    json,

                    response -> {
                        try {
                            JSONArray detections = response.optJSONArray("detections");

                            String message = "";

                            if (detections != null && detections.length() > 0) {
                                JSONObject obj = detections.getJSONObject(0);
                                message = obj.getString("label") + " detected";
                            }
                            tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, null);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    },

                    error -> {
                        tts.speak("Connection error", TextToSpeech.QUEUE_FLUSH, null, null);
                    }
            );

            RequestQueue queue = Volley.newRequestQueue(this);
            queue.add(request);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void retry() {
        tts.speak("Please say register, login, or detect",
                TextToSpeech.QUEUE_FLUSH, null, null);
        startVoiceListening();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        if (speechRecognizer != null) speechRecognizer.destroy();
        super.onDestroy();
    }

}

