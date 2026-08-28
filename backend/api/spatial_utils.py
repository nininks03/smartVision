def get_position(box, width):
    """
    Returns "left", "front", or "right" based on the horizontal center of box.
    box: [x1, y1, x2, y2]
    Uses "front" (not "center") to match the voice output strings.
    """
    try:
        x1, y1, x2, y2 = box
        if width <= 0:
            return "front"
        center_x = (x1 + x2) / 2
        if center_x < width / 3:
            return "left"
        elif center_x < 2 * width / 3:
            return "front"
        else:
            return "right"
    except Exception as e:
        print("Position error:", e)
        return "front"