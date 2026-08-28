# =========================================================
# views.py
# FINAL CORRECTED VERSION
# =========================================================

import cv2
import base64
import numpy as np

from rest_framework.decorators import api_view
from rest_framework.response import Response

from .unified_detector import detect_objects_and_faces

# =========================================================
# HOME API
# =========================================================
@api_view(["GET"])
def home(request):

    return Response({
        "message": "EchoVision Backend Running"
    })

# =========================================================
# HEALTH CHECK API
# =========================================================
@api_view(["GET"])
def health_check(request):

    return Response({
        "status": "Backend Running"
    })

# =========================================================
# DETECT API
# =========================================================
@api_view(["POST"])
def detect_view(request):

    try:

        # =================================================
        # GET IMAGE
        # =================================================
        image_data = request.data.get("image")

        if image_data is None:

            return Response({
                "error": "No image provided"
            }, status=400)

        # =================================================
        # REMOVE BASE64 HEADER
        # =================================================
        if "," in image_data:

            image_data = image_data.split(",")[1]

        # =================================================
        # DECODE IMAGE
        # =================================================
        image_bytes = base64.b64decode(image_data)

        np_arr = np.frombuffer(
            image_bytes,
            np.uint8
        )

        frame = cv2.imdecode(
            np_arr,
            cv2.IMREAD_COLOR
        )

        if frame is None:

            return Response({
                "error": "Invalid image"
            }, status=400)

        # =================================================
        # DETECT
        # =================================================
        detections = detect_objects_and_faces(frame)

        # =================================================
        # RESPONSE
        # =================================================
        return Response({
            "detections": detections
        })

    except Exception as e:

        print("Detection API Error:", e)

        return Response({
            "error": str(e)
        }, status=500)