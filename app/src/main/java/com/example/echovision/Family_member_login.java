package com.example.echovision;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;

import org.json.JSONObject;

public class Family_member_login extends AppCompatActivity {

    EditText Email, Password;
    Button Login;
    TextView Register;

    String Semail, Spassword;

    // 🔥 CHANGE THIS IP
    private static final String LOGIN_URL =
            "http://172.20.10.10:8000/api/login/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_family_member_login);

        Email = findViewById(R.id.loginemail);
        Password = findViewById(R.id.loginpassword);
        Login = findViewById(R.id.loginbutton);
        Register = findViewById(R.id.loginregister);

        Register.setOnClickListener(v -> {
            startActivity(new Intent(
                    Family_member_login.this,
                    Family_member_register.class
            ));
        });

        Login.setOnClickListener(v -> log());
    }

    private void log() {

        Toast.makeText(this, "Button Clicked", Toast.LENGTH_SHORT).show(); // ✅ ADD THIS

        Semail = Email.getText().toString().trim();
        Spassword = Password.getText().toString().trim();

        if (TextUtils.isEmpty(Semail)) {
            Email.setError("Enter your Email");
            return;
        }

        if (TextUtils.isEmpty(Spassword)) {
            Password.setError("Enter your Password");
            return;
        }

        try {
            JSONObject json = new JSONObject();
            json.put("username", Semail);
            json.put("password", Spassword);

            JsonObjectRequest request = new JsonObjectRequest(
                    Request.Method.POST,
                    LOGIN_URL,
                    json,

                    response -> {

                        String message = response.optString("message");
                        boolean success = response.optBoolean("success", false);

                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();

                        if (success || message.equalsIgnoreCase("Login successful")) {

                            startActivity(new Intent(
                                    Family_member_login.this,
                                    Userhome.class
                            ));

                            finish();
                        }
                    },

                    error -> {
                        error.printStackTrace();  // ✅ ADD THIS

                        Toast.makeText(this,
                                "Login Failed: " + error.toString(),
                                Toast.LENGTH_LONG).show();
                    }
            );

            // ✅ CORRECT WAY
            RequestQueue queue = Volley.newRequestQueue(this);
            queue.add(request);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}