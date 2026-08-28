"""
detr_utils.py – thin wrapper kept for backwards compatibility.
All detection logic lives in unified_detector.py.
"""

from .unified_detector import detect_objects_and_faces  # noqa: F401
