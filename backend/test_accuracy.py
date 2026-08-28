import cv2
from api.unified_detector import detect_objects_and_faces

# =========================
# VARIABLES
# =========================
total_tests = 0
correct_object = 0
correct_face = 0

print("\n==============================")
print("ECHOVISION ACCURACY TEST")
print("==============================")
print("Instructions:")
print("1. Show object/person to camera")
print("2. Press:")
print("   y = correct")
print("   n = wrong")
print("   q = quit")
print("==============================\n")

# =========================
# CAMERA
# =========================
cap = cv2.VideoCapture(0)

if not cap.isOpened():
    print("❌ Camera not accessible")
    exit()

while True:

    ret, frame = cap.read()

    if not ret:
        print("❌ Camera error")
        break

    frame = cv2.resize(frame, (640, 480))

    # =========================
    # RUN DETECTION
    # =========================
    detections = detect_objects_and_faces(frame)

    print("\nDetected Objects/Faces:")

    for det in detections:

        label = det["label"]
        position = det["position"]
        confidence = det.get("confidence", 0)

        print(f"➡ {label} | Position: {position} | Confidence: {confidence:.2f}")

        x1, y1, x2, y2 = det["box"]

        # Draw box
        cv2.rectangle(frame, (x1, y1), (x2, y2), (0, 255, 0), 2)

        cv2.putText(
            frame,
            f"{label} ({confidence:.2f})",
            (x1, y1 - 10),
            cv2.FONT_HERSHEY_SIMPLEX,
            0.6,
            (0, 255, 0),
            2
        )

    cv2.imshow("Accuracy Test", frame)

    # =========================
    # USER INPUT
    # =========================
    key = cv2.waitKey(0)

    # Quit
    if key == ord('q'):
        break

    # Correct
    elif key == ord('y'):

        total_tests += 1

        for det in detections:

            if det.get("is_face"):

                if det["label"] != "unknown person":
                    correct_face += 1

            else:
                correct_object += 1

        print("✅ Marked as CORRECT")

    # Wrong
    elif key == ord('n'):

        total_tests += 1
        print("❌ Marked as WRONG")

# =========================
# FINAL RESULTS
# =========================
cap.release()
cv2.destroyAllWindows()

print("\n==============================")
print("FINAL ACCURACY RESULTS")
print("==============================")

# Object Accuracy
if total_tests > 0:
    object_accuracy = (correct_object / total_tests) * 100
    face_accuracy = (correct_face / total_tests) * 100

    overall_accuracy = (
        (correct_object + correct_face)
        / (2 * total_tests)
    ) * 100

    print(f"Object Detection Accuracy : {object_accuracy:.2f}%")
    print(f"Face Recognition Accuracy : {face_accuracy:.2f}%")
    print(f"Overall System Accuracy   : {overall_accuracy:.2f}%")

else:
    print("No tests performed.")

print("==============================")