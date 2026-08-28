package com.example.echovision;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.Toast;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

public class Useruploadlistpage extends AppCompatActivity {

    private RecyclerView recyclerView;
    private ProgressBar progressBar;

    private ArrayList<useruploadmodel> dataList;
    private useruploadadapter adapter;

    // 🔥 IMPORTANT
    private String BASE_URL = "http://172.20.10.10:8000";

    private String url = BASE_URL + "/api/images/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_useruploadlistpage);

        recyclerView = findViewById(R.id.cycle1231book);
        progressBar = findViewById(R.id.bar123book);

        recyclerView.setLayoutManager(
                new LinearLayoutManager(this)
        );

        dataList = new ArrayList<>();

        loadImages();
    }

    private void loadImages() {

        progressBar.setVisibility(View.VISIBLE);

        JsonObjectRequest request = new JsonObjectRequest(
                Request.Method.GET,
                url,
                null,

                response -> {

                    progressBar.setVisibility(View.GONE);

                    try {

                        dataList.clear();

                        JSONArray array =
                                response.getJSONArray("data");

                        for (int i = 0; i < array.length(); i++) {

                            JSONObject obj =
                                    array.getJSONObject(i);

                            String name =
                                    obj.getString("name");

                            String imagePath =
                                    obj.getString("image");

                            // 🔥 FULL URL FIX
                            String image;

                            if (imagePath.startsWith("http")) {
                                image = imagePath;
                            } else {
                                image = BASE_URL + imagePath;
                            }

                            dataList.add(
                                    new useruploadmodel(
                                            "",
                                            name,
                                            "",
                                            name,
                                            image
                                    )
                            );
                        }

                        adapter = new useruploadadapter(
                                Useruploadlistpage.this,
                                dataList
                        );

                        recyclerView.setAdapter(adapter);

                    } catch (Exception e) {

                        e.printStackTrace();

                        Toast.makeText(
                                this,
                                "Parsing error: " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                },

                error -> {

                    progressBar.setVisibility(View.GONE);

                    error.printStackTrace();

                    Toast.makeText(
                            this,
                            "Error: " + error.toString(),
                            Toast.LENGTH_LONG
                    ).show();
                }
        );

        RequestQueue queue =
                Volley.newRequestQueue(this);

        queue.add(request);
    }
}