package com.example.echovision;

import android.content.Intent;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import java.util.Locale;
import java.util.concurrent.Executor;

public class LoginActivity extends AppCompatActivity {

    private TextToSpeech tts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        initTTS();
        authenticateUser();
    }

    // =========================
    // TTS INITIALIZATION
    // =========================
    private void initTTS() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int result = tts.setLanguage(Locale.US);

                if (result == TextToSpeech.LANG_MISSING_DATA ||
                        result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Toast.makeText(this, "TTS Language not supported",
                            Toast.LENGTH_SHORT).show();
                } else {
                    tts.setSpeechRate(1.1f);
                    tts.setPitch(1.0f);
                    speak("Please authenticate with your fingerprint to login.");
                }
            }
        });
    }

    // =========================
    // BIOMETRIC AUTH
    // =========================
    private void authenticateUser() {

        Executor executor = ContextCompat.getMainExecutor(this);

        BiometricPrompt biometricPrompt =
                new BiometricPrompt(this, executor,
                        new BiometricPrompt.AuthenticationCallback() {

                            @Override
                            public void onAuthenticationError(int errorCode,
                                                              @NonNull CharSequence errString) {
                                super.onAuthenticationError(errorCode, errString);
                                speak("Authentication error. " + errString);
                            }

                            @Override
                            public void onAuthenticationSucceeded(
                                    @NonNull BiometricPrompt.AuthenticationResult result) {

                                super.onAuthenticationSucceeded(result);

                                speak("Login successful. Welcome to EchoVision.");

                                Toast.makeText(getApplicationContext(),
                                        "Login Successful!", Toast.LENGTH_SHORT).show();

                                // Navigate to detection screen
                                Intent intent = new Intent(LoginActivity.this,
                                        Speech_Cameraopen_objectdetection.class);

                                startActivity(intent);
                                finish();
                            }

                            @Override
                            public void onAuthenticationFailed() {
                                super.onAuthenticationFailed();
                                speak("Authentication failed. Please try again.");
                            }
                        });

        BiometricPrompt.PromptInfo promptInfo =
                new BiometricPrompt.PromptInfo.Builder()
                        .setTitle("EchoVision Login")
                        .setSubtitle("Use your fingerprint to login")
                        .setNegativeButtonText("Cancel")
                        .build();

        biometricPrompt.authenticate(promptInfo);
    }

    // =========================
    // TTS SPEAK FUNCTION
    // =========================
    private void speak(String message) {
        if (tts != null) {
            tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "tts_login");
        }
    }

    // =========================
    // CLEANUP
    // =========================
    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}