package com.example.echovision;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.KeyEvent;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;

import java.util.ArrayList;
import java.util.Locale;

public class ChooseActivity extends AppCompatActivity {

    private CardView blind, family;
    private TextToSpeech tts;
    private SpeechRecognizer speechRecognizer;

    private static final int REQUEST_MIC = 1;

    private String instructionMsg = "Say blind for detection or family for login";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chooseactivity);

        blind = findViewById(R.id.blind);
        family = findViewById(R.id.family);

        // Request microphone permission
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_MIC);

        } else {
            initTTS();
        }

        blind.setOnClickListener(v -> navigateBlind());
        family.setOnClickListener(v -> navigateFamily());
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQUEST_MIC) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                initTTS();
            } else {
                Toast.makeText(this, "Microphone permission required", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void initTTS() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {

                tts.setLanguage(Locale.US);

                tts.speak(instructionMsg,
                        TextToSpeech.QUEUE_FLUSH, null, "init");

                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String utteranceId) {}

                    @Override
                    public void onDone(String utteranceId) {
                        runOnUiThread(() -> startVoiceListening());
                    }

                    @Override public void onError(String utteranceId) {}
                });

            } else {
                Toast.makeText(this, "TTS not supported", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void startVoiceListening() {

        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }

        try {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        } catch (Exception e) {
            Toast.makeText(this, "Speech not supported", Toast.LENGTH_SHORT).show();
            return;
        }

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

                    String choice = matches.get(0).toLowerCase();

                    Toast.makeText(ChooseActivity.this,
                            "Heard: " + choice, Toast.LENGTH_SHORT).show();

                    if (choice.contains("blind") || choice.contains("plan")) {
                        navigateBlind();

                    } else if (choice.contains("family") || choice.contains("login")) {
                        navigateFamily();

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

    // 🔥 FIXED NAVIGATION (IMPORTANT)
    private void navigateBlind() {

        // Stop voice + mic
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }

        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }

        Intent intent = new Intent(
                ChooseActivity.this,
                Speech_Cameraopen_objectdetection.class
        );

        startActivity(intent);

        // 🔥 CLOSE THIS SCREEN
        finish();
    }

    private void navigateFamily() {

        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }

        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }

        Intent intent = new Intent(
                ChooseActivity.this,
                Family_member_login.class
        );

        startActivity(intent);

        finish();
    }

    private void speak(String msg) {
        if (tts != null) {
            tts.speak(msg, TextToSpeech.QUEUE_FLUSH, null, null);
        }
    }

    private void retry() {
        speak("Please say blind or family");

        new Handler().postDelayed(this::startVoiceListening, 2000);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
                keyCode == KeyEvent.KEYCODE_VOLUME_UP) {

            speak(instructionMsg);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }
        super.onDestroy();
    }
}