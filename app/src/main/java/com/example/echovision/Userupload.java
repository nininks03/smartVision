package com.example.echovision;

import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.Volley;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class Userupload extends AppCompatActivity {

    EditText name;
    Button selectBtn, uploadBtn;
    ImageView imageView;

    Uri imageUri = null;

    String uploadUrl = "http://172.20.10.10:8000/api/upload/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_userupload);

        name = findViewById(R.id.sproname);
        selectBtn = findViewById(R.id.selectBtn);
        uploadBtn = findViewById(R.id.supload);
        imageView = findViewById(R.id.simg);

        // SELECT IMAGE
        selectBtn.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            startActivityForResult(intent, 1);
        });

        // UPLOAD IMAGE
        uploadBtn.setOnClickListener(v -> {

            if (imageUri == null) {
                Toast.makeText(this, "Select image first", Toast.LENGTH_SHORT).show();
                return;
            }

            if (name.getText().toString().isEmpty()) {
                name.setError("Enter name");
                return;
            }

            uploadImage();
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode == RESULT_OK && requestCode == 1) {
            imageUri = data.getData();
            imageView.setImageURI(imageUri);
        }
    }

    private void uploadImage() {

        ProgressDialog dialog = new ProgressDialog(this);
        dialog.setMessage("Uploading...");
        dialog.show();

        try {

            InputStream iStream = getContentResolver().openInputStream(imageUri);
            byte[] inputData = getBytes(iStream);

            VolleyMultipartRequest request = new VolleyMultipartRequest(
                    Request.Method.POST,
                    uploadUrl,

                    response -> {
                        dialog.dismiss();
                        Toast.makeText(this, "Upload Success", Toast.LENGTH_SHORT).show();

                        startActivity(new Intent(this, Userhome.class));
                        finish();
                    },

                    error -> {
                        dialog.dismiss();
                        Toast.makeText(this, error.toString(), Toast.LENGTH_LONG).show();
                    }
            ) {
                @Override
                protected java.util.Map<String, String> getParams() {
                    java.util.Map<String, String> params = new java.util.HashMap<>();
                    params.put("person_name", name.getText().toString());
                    return params;
                }

                @Override
                protected java.util.Map<String, DataPart> getByteData() {
                    java.util.Map<String, DataPart> params = new java.util.HashMap<>();
                    params.put("filename", new DataPart("image.jpg", inputData));
                    return params;
                }
            };

            RequestQueue queue = Volley.newRequestQueue(this);
            queue.add(request);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private byte[] getBytes(InputStream inputStream) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int nRead;
        byte[] data = new byte[1024];

        while ((nRead = inputStream.read(data)) != -1) {
            buffer.write(data, 0, nRead);
        }

        return buffer.toByteArray();
    }
}