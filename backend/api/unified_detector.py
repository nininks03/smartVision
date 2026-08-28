# =========================================================
# unified_detector.py
# =========================================================

import os
os.environ["TF_USE_LEGACY_KERAS"] = "1"

import cv2
import torch
import pickle
import threading
import numpy as np

from collections import deque
from PIL import Image
from scipy.spatial.distance import cosine
from deepface import DeepFace
from transformers import DetrImageProcessor, DetrForObjectDetection

# =========================================================
# LOAD DETR MODEL
# =========================================================
print("Loading DETR Model...")
processor = DetrImageProcessor.from_pretrained("facebook/detr-resnet-50")
model     = DetrForObjectDetection.from_pretrained("facebook/detr-resnet-50")
model.eval()
print("DETR Loaded Successfully")

# =========================================================
# OPENCV FACE DETECTOR
# =========================================================
face_cascade = cv2.CascadeClassifier(
    cv2.data.haarcascades + "haarcascade_frontalface_default.xml"
)

# =========================================================
# PATHS
# BASE_DIR  = backend/api/
# MEDIA_DIR = backend/media/faces/    ← where upload_image saves
# Both folders are scanned so registered faces are always found
# =========================================================
BASE_DIR  = os.path.dirname(os.path.abspath(__file__))

# Primary DB — upload_image() in views.py saves here
MEDIA_FACES_DIR = os.path.abspath(
    os.path.join(BASE_DIR, "..", "media", "faces")
)

# Secondary DB — reference_db inside api/ (legacy / manual uploads)
REFERENCE_FACES_DIR = os.path.abspath(
    os.path.join(BASE_DIR, "reference_db", "faces")
)

# KNOWN_FACES_DIR exported so views.py import does not break
KNOWN_FACES_DIR = MEDIA_FACES_DIR

EMBEDDING_FILE = os.path.join(BASE_DIR, "face_db.pkl")

FACE_MODEL = "VGG-Face"
FACE_DIM   = 4096

known_faces: dict = {}   # name -> [embedding, ...]

os.makedirs(MEDIA_FACES_DIR,     exist_ok=True)
os.makedirs(REFERENCE_FACES_DIR, exist_ok=True)

print(f"\n{'='*40}")
print(f"MEDIA FACES : {MEDIA_FACES_DIR}")
print(f"  persons   : {os.listdir(MEDIA_FACES_DIR)}")
print(f"REF   FACES : {REFERENCE_FACES_DIR}")
print(f"  persons   : {os.listdir(REFERENCE_FACES_DIR)}")
print(f"MODEL       : {FACE_MODEL}  dim={FACE_DIM}")
print(f"{'='*40}\n")


# =========================================================
# BUILD / REBUILD FACE DATABASE
# Scans BOTH face folders so nothing is missed
# =========================================================
def create_face_database():
    global known_faces
    known_faces = {}
    print("Building Face Database...")

    for root_dir in [MEDIA_FACES_DIR, REFERENCE_FACES_DIR]:
        if not os.path.exists(root_dir):
            continue
        for person_name in os.listdir(root_dir):
            person_path = os.path.join(root_dir, person_name)
            if not os.path.isdir(person_path):
                continue
            embeddings = known_faces.get(person_name, [])
            for image_name in os.listdir(person_path):
                if not image_name.lower().endswith((".jpg", ".jpeg", ".png")):
                    continue
                image_path = os.path.join(person_path, image_name)
                try:
                    img = cv2.imread(image_path)
                    if img is None:
                        continue
                    face = cv2.resize(img, (160, 160))
                    rgb  = cv2.cvtColor(face, cv2.COLOR_BGR2RGB)
                    emb  = DeepFace.represent(
                        img_path=rgb,
                        model_name=FACE_MODEL,
                        detector_backend="skip",
                        enforce_detection=False,
                    )[0]["embedding"]
                    embeddings.append(emb)
                    print(f"  OK  {person_name}/{image_name}  dim={len(emb)}")
                except Exception as e:
                    print(f"  ERR {image_name}: {e}")
            if embeddings:
                known_faces[person_name] = embeddings

    with open(EMBEDDING_FILE, "wb") as f:
        pickle.dump(known_faces, f)
    print(f"Face DB saved — persons: {list(known_faces.keys())}")


def _validate_and_load():
    global known_faces
    if not os.path.exists(EMBEDDING_FILE):
        create_face_database()
        return
    try:
        with open(EMBEDDING_FILE, "rb") as f:
            loaded = pickle.load(f)
        # Validate embedding dimension
        for name, embs in loaded.items():
            if embs and len(embs[0]) != FACE_DIM:
                print(f"[FaceDB] Dim mismatch ({len(embs[0])} != {FACE_DIM}) — rebuilding...")
                os.remove(EMBEDDING_FILE)
                create_face_database()
                return
        known_faces = loaded
        print(f"Face DB Loaded — persons: {list(known_faces.keys())}")
    except Exception as e:
        print(f"Face DB load error: {e} — rebuilding...")
        if os.path.exists(EMBEDDING_FILE):
            os.remove(EMBEDDING_FILE)
        create_face_database()


def reload_known_faces():
    """Called by views.py after a new face image is uploaded."""
    if os.path.exists(EMBEDDING_FILE):
        os.remove(EMBEDDING_FILE)
    create_face_database()
    print("Face DB reloaded.")


_validate_and_load()


# =========================================================
# POSITION HELPER
# =========================================================
def get_position(x1, x2, width):
    cx = (x1 + x2) / 2
    if cx < width * 0.33:
        return "left"
    if cx < width * 0.66:
        return "front"
    return "right"


# =========================================================
# FACE RECOGNITION
# Returns (name: str, distance: float)
# views.py face_recognize() expects this tuple signature
# =========================================================
_last_name     = "unknown"
_last_distance = 1.0


def recognize_face(face_img) -> tuple:
    """
    Accepts either:
      - np.ndarray  (BGR frame from webcam / detect pipeline)
      - str         (file path — called from views.face_recognize)
    Returns (name, distance).  name == "unknown" when no match.
    """
    global _last_name, _last_distance
    try:
        if isinstance(face_img, np.ndarray):
            if face_img.size == 0:
                return ("unknown", 1.0)
            face_img = cv2.resize(face_img, (160, 160))
            rgb = cv2.cvtColor(face_img, cv2.COLOR_BGR2RGB)
            input_img = rgb
        else:
            # file path passed directly
            input_img = face_img

        emb = DeepFace.represent(
            img_path=input_img,
            model_name=FACE_MODEL,
            detector_backend="skip",
            enforce_detection=False,
        )[0]["embedding"]

        emb_arr   = np.array(emb)
        best_name = "unknown"
        best_dist = 1.0

        for person_name, embeddings in known_faces.items():
            for db_emb in embeddings:
                if len(db_emb) != len(emb_arr):
                    continue
                dist = float(cosine(emb_arr, np.array(db_emb)))
                if dist < best_dist:
                    best_dist = dist
                    best_name = person_name

        print(f"[FaceRec] best={best_name}  dist={best_dist:.4f}")

        if best_dist < 0.40:
            _last_name     = best_name
            _last_distance = best_dist
            return (best_name, best_dist)

        # Soft temporal fallback
        if best_dist < 0.55 and _last_name != "unknown":
            return (_last_name, best_dist)

        _last_name     = "unknown"
        _last_distance = 1.0
        return ("unknown", best_dist)

    except Exception as e:
        print(f"Recognition Error: {e}")
        return ("unknown", 1.0)


# =========================================================
# FACE RECOGNITION BACKGROUND WORKER
# Single dedicated thread — DeepFace is not thread-safe.
# Stores result by position slot; detect_objects_and_faces
# reads result non-blocking so the API response is never held up.
# =========================================================
_face_job_queue    = deque(maxlen=1)    # (face_crop_bgr, slot_key)
_face_result_store: dict = {}           # slot_key -> label string (for detections)
_face_result_lock  = threading.Lock()
_face_call_counter: dict = {}
_FACE_REC_EVERY    = 5                  # submit new job every N calls per slot


def _face_rec_worker():
    while True:
        if not _face_job_queue:
            threading.Event().wait(0.01)
            continue
        face_bgr, key = _face_job_queue.pop()
        name, dist = recognize_face(face_bgr)
        with _face_result_lock:
            _face_result_store[key] = name
        print(f"[FaceWorker] {key} -> {name}  dist={dist:.4f}")


threading.Thread(target=_face_rec_worker, daemon=True, name="FaceRecWorker").start()


# =========================================================
# MAIN DETECTOR
# =========================================================
def detect_objects_and_faces(frame):

    detections = []

    frame  = cv2.resize(frame, (416, 320))
    height, width = frame.shape[:2]

    USEFUL_OBJECTS = [
        "person", "cell phone", "chair", "bottle",
        "cup", "laptop", "book", "tv", "keyboard",
        "mouse", "table",
    ]

    # =====================================================
    # DETR OBJECT DETECTION
    # =====================================================
    try:
        pil_image = Image.fromarray(cv2.cvtColor(frame, cv2.COLOR_BGR2RGB))
        inputs    = processor(images=pil_image, return_tensors="pt")
        with torch.no_grad():
            outputs = model(**inputs)

        target_sizes = torch.tensor([pil_image.size[::-1]])
        results = processor.post_process_object_detection(
            outputs, target_sizes=target_sizes, threshold=0.45
        )[0]

        added = []
        for score, label, box in zip(
            results["scores"], results["labels"], results["boxes"]
        ):
            confidence = score.item()
            label_name = model.config.id2label[label.item()]
            if label_name not in USEFUL_OBJECTS:
                continue
            x1, y1, x2, y2 = map(int, box.tolist())
            if (x2 - x1) < 40 or (y2 - y1) < 40:
                continue
            position = get_position(x1, x2, width)
            key = f"{label_name}_{position}"
            if key in added:
                continue
            added.append(key)
            detections.append({
                "label":      label_name,
                "position":   position,
                "box":        [x1, y1, x2, y2],
                "confidence": confidence,
                "is_face":    False,
                "priority":   3,
            })
    except Exception as e:
        print(f"DETR Error: {e}")

    # =====================================================
    # FACE DETECTION + RECOGNITION
    # =====================================================
    try:
        gray  = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
        faces = face_cascade.detectMultiScale(
            gray,
            scaleFactor=1.1,
            minNeighbors=5,
            minSize=(60, 60),
        )

        for (x, y, w, h) in faces:
            if w > width * 0.8 and h > height * 0.8:
                continue

            face_crop = frame[y:y + h, x:x + w]
            if face_crop.size == 0:
                continue

            gray_face  = cv2.cvtColor(face_crop, cv2.COLOR_BGR2GRAY)
            blur_score = cv2.Laplacian(gray_face, cv2.CV_64F).var()
            brightness = np.mean(gray_face)
            if blur_score < 20 or brightness < 30:
                continue

            position = get_position(x, x + w, width)
            slot_key = f"face_{position}"

            # Submit to background worker every _FACE_REC_EVERY calls
            _face_call_counter[slot_key] = _face_call_counter.get(slot_key, 0) + 1
            if _face_call_counter[slot_key] % _FACE_REC_EVERY == 1:
                _face_job_queue.append((face_crop.copy(), slot_key))

            # Read last known result immediately (non-blocking)
            with _face_result_lock:
                name = _face_result_store.get(slot_key, "unknown person")

            # Normalise "unknown" variants to display label
            display_name = name if name not in ("unknown", "") else "unknown person"

            detections.append({
                "label":      display_name,
                "position":   position,
                "box":        [x, y, x + w, y + h],
                "confidence": 1.0,
                "is_face":    True,
                "priority":   1 if display_name != "unknown person" else 2,
            })

    except Exception as e:
        print(f"Face Error: {e}")

    # =====================================================
    # SUPPRESS generic "person" when a known face is found
    # =====================================================
    has_known_face = any(
        d["is_face"] and d["label"] != "unknown person"
        for d in detections
    )
    if has_known_face:
        detections = [d for d in detections if d["label"] != "person"]

    detections.sort(key=lambda x: x["priority"])

    if not detections:
        detections.append({
            "label":      "no object detected",
            "position":   "front",
            "box":        [0, 0, 0, 0],
            "confidence": 0,
            "is_face":    False,
            "priority":   99,
        })

    print("DETECTIONS:", detections)
    return detections