package com.example.echovision;

public interface config {
    // ── Grok / Groq ──────────────────────────────────────────────────────────
    String ML = "YOUR_GROQ_API_KEY";
    String MODEL = "meta-llama/llama-4-scout-17b-16e-instruct";

    // ── PHP back-end (existing) ───────────────────────────────────────────────
    String baseurl = "http://192.168.33.207:8080/blind_project/";
    String imgurl  = "http://192.168.33.207:8080/blind_project/uploads/";

    // ── Django AI back-end ───────────────────────────────────────────────────
    // Change this IP to the machine running the Django server on your network.
    String DJANGO_BASE_URL        = "http://192.168.33.207:8000";
    String DJANGO_FACE_RECOG      = DJANGO_BASE_URL + "/api/face/recognize/";
    String DJANGO_CACHE_REFS      = DJANGO_BASE_URL + "/api/face/cache-references/";
    String DJANGO_OBJ_DETECT      = DJANGO_BASE_URL + "/api/detect/objects/";
    String DJANGO_HEALTH          = DJANGO_BASE_URL + "/api/health/";
}
