# =========================================================
# api/urls.py
# FINAL CORRECTED VERSION
# =========================================================

from django.urls import path

from . import views

urlpatterns = [

    # =====================================================
    # HOME API
    # =====================================================
    path(
        '',
        views.home,
        name='home'
    ),

    # =====================================================
    # HEALTH CHECK API
    # =====================================================
    path(
        'health/',
        views.health_check,
        name='health_check'
    ),

    # =====================================================
    # DETR + DEEPFACE DETECTION API
    # =====================================================
    path(
        'detect/',
        views.detect_view,
        name='detect_view'
    ),
]