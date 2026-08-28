"""
realtime_face_recognition.py
FINAL STABLE VERSION
"""

import os
os.environ["TF_USE_LEGACY_KERAS"] = "1"

import sys
import time
import cv2

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from api.unified_detector import detect_objects_and_faces
from api.voice_output import speak

# =====================================================
# CAMERA
# =====================================================
cap = cv2.VideoCapture(0, cv2.CAP_DSHOW)

if not cap.isOpened():

    print("Camera not accessible")

    sys.exit(1)

print("Starting EchoVision")
print("Press 'q' to quit")

# =====================================================
# VARIABLES
# =====================================================
frame_count = 0

detections = []

last_spoken_message = ""

last_spoken_time = 0

# IMPORTANT
# LONGER SPEECH COOLDOWN
COOLDOWN = 6

# IMPORTANT
# DETECT LESS FREQUENTLY
DETECTION_INTERVAL = 30

prev_time = time.time()

# =====================================================
# MAIN LOOP
# =====================================================
while True:

    ret, frame = cap.read()

    if not ret:

        print("Camera read error")

        break

    frame = cv2.resize(frame, (640, 480))

    frame_count += 1

    # =================================================
    # RUN DETECTION EVERY 30 FRAMES
    # =================================================
    if frame_count % DETECTION_INTERVAL == 0:

        try:

            detections = detect_objects_and_faces(frame)

        except Exception as e:

            print("Detection error:", e)

            detections = []

    # =================================================
    # SORT
    # =================================================
    detections = sorted(
        detections,
        key=lambda x: x.get("priority", 3)
    )

    current_time = time.time()

    # =================================================
    # SPEAK ONLY ONE IMPORTANT DETECTION
    # =================================================
    if len(detections) > 0:

        best = detections[0]

        label = best["label"]

        position = best["position"]

        x1, y1, x2, y2 = best["box"]

        # IGNORE EMPTY
        if label != "no object detected":

            # NATURAL MESSAGE
            if position == "front":

                message = f"{label} in front of you"

            elif position == "left":

                message = f"{label} on your left"

            else:

                message = f"{label} on your right"

            # IMPORTANT FIX
            if (
                message != last_spoken_message
                and
                (current_time - last_spoken_time) > COOLDOWN
            ):

                print("SPEAKING:", message)

                speak(message)

                last_spoken_message = message

                last_spoken_time = current_time

        # =================================================
        # DRAW ONLY BEST DETECTION
        # =================================================
        if x2 != 0 and y2 != 0:

            cv2.rectangle(
                frame,
                (x1, y1),
                (x2, y2),
                (0, 255, 0),
                2
            )

            cv2.putText(
                frame,
                message,
                (x1, max(y1 - 10, 10)),
                cv2.FONT_HERSHEY_SIMPLEX,
                0.7,
                (0, 255, 0),
                2
            )

    # =================================================
    # FPS
    # =================================================
    now = time.time()

    fps = 1 / max(now - prev_time, 1e-6)

    prev_time = now

    cv2.putText(
        frame,
        f"FPS: {int(fps)}",
        (10, 30),
        cv2.FONT_HERSHEY_SIMPLEX,
        0.7,
        (0, 255, 255),
        2
    )

    # =================================================
    # SHOW
    # =================================================
    cv2.imshow(
        "EchoVision Detection",
        frame
    )

    # =================================================
    # EXIT
    # =================================================
    if cv2.waitKey(1) & 0xFF == ord("q"):

        break

    # =================================================
    # IMPORTANT FPS SLOWDOWN
    # =================================================
    time.sleep(0.08)

# =====================================================
# CLEANUP
# =====================================================
cap.release()

cv2.destroyAllWindows()