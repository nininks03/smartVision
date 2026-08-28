import pyttsx3
import threading

# Use a lock to prevent concurrent calls to the same engine instance.
# We recreate the engine per call on some platforms (Windows/Linux) to
# avoid "run loop already started" errors from pyttsx3.
_lock = threading.Lock()


def speak(text):
    """Fire-and-forget TTS in a daemon thread."""
    thread = threading.Thread(target=_speak, args=(text,), daemon=True)
    thread.start()


def _speak(text):
    with _lock:
        try:
            engine = pyttsx3.init()
            engine.setProperty("rate", 160)   # slightly slower = clearer
            engine.say(text)
            engine.runAndWait()
            engine.stop()
        except Exception as e:
            print("TTS error:", e)