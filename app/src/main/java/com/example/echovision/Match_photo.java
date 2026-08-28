package com.example.echovision;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.widget.Button;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class Match_photo extends AppCompatActivity {

    private static final int PICK_IMAGE = 100;

    private Uri imageUri;
    private Button selectButton, uploadButton;

    // 🔊 TTS variables
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean nameSpokenOnce = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_match_photo);

        selectButton = findViewById(R.id.selectButton);
        uploadButton = findViewById(R.id.uploadButton);

        // 🔊 Initialize TTS
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.US);
                tts.setSpeechRate(1.4f);
                tts.setPitch(1.0f);
                ttsReady = true;
            }
        });

        selectButton.setOnClickListener(v -> openGallery());

        uploadButton.setOnClickListener(v -> {
            if (imageUri != null) {
                nameSpokenOnce = false; // 🔁 reset when new image selected
                uploadPhoto(imageUri);
            } else {
                Toast.makeText(this, "Select a photo first", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(intent, PICK_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_IMAGE && resultCode == RESULT_OK && data != null) {
            imageUri = data.getData();
            Toast.makeText(this, "Image Selected", Toast.LENGTH_SHORT).show();
        }
    }

    private void uploadPhoto(Uri photoUri) {
        String filePath = getRealPathFromURI(photoUri);
        if (filePath == null) {
            Toast.makeText(this, "Invalid image path", Toast.LENGTH_SHORT).show();
            return;
        }

        File file = new File(filePath);

        MultipartBody requestBody = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                        "photo",
                        file.getName(),
                        RequestBody.create(MediaType.parse("image/*"), file)
                )
                .build();

        Request request = new Request.Builder()
                .url("http://192.168.1.51:8080/blind_project/match_photo.php") // 🔁 change IP if needed
                .post(requestBody)
                .build();

        OkHttpClient client = new OkHttpClient();

        client.newCall(request).enqueue(new Callback() {

            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() ->
                        Toast.makeText(Match_photo.this,
                                "Upload failed", Toast.LENGTH_SHORT).show()
                );
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String res = response.body().string();

                runOnUiThread(() -> {
                    try {
                        JSONObject json = new JSONObject(res);

                        if (json.getString("status").equals("success")) {
                            String name = json.getString("name");

                            Toast.makeText(Match_photo.this,
                                    "Match: " + name, Toast.LENGTH_LONG).show();

                            speakNameOnce(name); // 🔊 speak only once

                        } else {
                            Toast.makeText(Match_photo.this,
                                    "No match found", Toast.LENGTH_LONG).show();
                        }

                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            }
        });
    }

    // 🔊 Speak name ONLY ONCE
    private void speakNameOnce(String name) {
        if (tts != null && ttsReady && !nameSpokenOnce && !isFinishing()) {
            tts.speak(name, TextToSpeech.QUEUE_FLUSH, null, "tts_match");
            nameSpokenOnce = true;
        }
    }

    // 📂 Get real file path
    private String getRealPathFromURI(Uri contentUri) {
        String[] proj = {MediaStore.Images.Media.DATA};
        Cursor cursor = getContentResolver().query(contentUri, proj, null, null, null);
        if (cursor == null) return null;
        int columnIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATA);
        cursor.moveToFirst();
        String path = cursor.getString(columnIndex);
        cursor.close();
        return path;
    }

    // 🔚 Cleanup
    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        ttsReady = false;
        nameSpokenOnce = false;
        super.onDestroy();
    }
}
