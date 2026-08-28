package com.example.echovision;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

public class Userhome extends AppCompatActivity {

    ImageView Profile, Upload, List;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_userhome);

        Profile = findViewById(R.id.Homeprofile);
        Upload = findViewById(R.id.Homeupload);
        List = findViewById(R.id.listview);

        Profile.setOnClickListener(v -> {
            Intent pro = new Intent(Userhome.this, Userprofile.class);
            startActivity(pro);
        });

        Upload.setOnClickListener(v -> {
            Intent N = new Intent(Userhome.this, Userupload.class);
            startActivity(N);
        });

        List.setOnClickListener(v -> {
            Intent O = new Intent(Userhome.this, Useruploadlistpage.class);
            startActivity(O);
        });
    }
}