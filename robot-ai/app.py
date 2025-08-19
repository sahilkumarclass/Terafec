from flask import Flask, request, jsonify
import base64
import re
import io
import threading
import time

import numpy as np
import cv2  # type: ignore
import requests


app = Flask(__name__)

BACKEND_URL = "http://localhost:8080"


def decode_data_uri_to_bgr(data_uri: str) -> np.ndarray | None:
    if not isinstance(data_uri, str):
        return None
    match = re.match(r"^data:image/[^;]+;base64,(.*)$", data_uri)
    payload_b64 = match.group(1) if match else data_uri
    try:
        raw = base64.b64decode(payload_b64, validate=False)
        arr = np.frombuffer(raw, dtype=np.uint8)
        img = cv2.imdecode(arr, cv2.IMREAD_COLOR)
        return img
    except Exception:
        return None


def choose_action_from_image(bgr_image: np.ndarray) -> dict:
    # Downscale for speed
    h, w = bgr_image.shape[:2]
    scale = 0.5 if max(h, w) > 800 else 1.0
    if scale != 1.0:
        bgr_image = cv2.resize(bgr_image, (int(w * scale), int(h * scale)))
        h, w = bgr_image.shape[:2]

    # Convert to HSV; obstacles are bright green cubes
    hsv = cv2.cvtColor(bgr_image, cv2.COLOR_BGR2HSV)

    # Green mask (tuned broadly)
    lower_green = np.array([40, 40, 40])
    upper_green = np.array([85, 255, 255])
    mask = cv2.inRange(hsv, lower_green, upper_green)

    # Focus on lower half of the image (what is in front)
    roi = mask[int(h * 0.5): h, :]
    roi_h, roi_w = roi.shape[:2]
    thirds = roi_w // 3
    left = roi[:, 0:thirds]
    center = roi[:, thirds: 2 * thirds]
    right = roi[:, 2 * thirds:]

    def density(m: np.ndarray) -> float:
        return float(np.count_nonzero(m)) / float(m.size)

    d_left = density(left)
    d_center = density(center)
    d_right = density(right)

    # Heuristic: if center is obstructed, prefer the clearer side
    center_blocked = d_center > 0.05  # 5% pixels green

    if center_blocked:
        if d_left < d_right:
            return {"turn": -20, "distance": 0.0}
        else:
            return {"turn": 20, "distance": 0.0}
    else:
        # Go forward a bit; adjust small steering toward clearer side
        steer = 0
        if abs(d_left - d_right) > 0.03:
            steer = -10 if d_left < d_right else 10
        return {"turn": steer, "distance": 1.0}


def backend_post(path: str, json: dict | None = None) -> None:
    try:
        requests.post(f"{BACKEND_URL}{path}", json=json, timeout=2.5)
    except Exception:
        pass


@app.route('/process-image', methods=['POST'])
def process_image():
    """Receive image from simulator via backend, compute action, command move, and request next capture."""
    data = request.get_json(silent=True) or {}
    image = data.get('image')
    bgr = decode_data_uri_to_bgr(image)

    if bgr is None:
        return jsonify({"ok": False, "error": "invalid_image"}), 400

    action = choose_action_from_image(bgr)

    # Command the simulator to move and request the next frame
    backend_post('/api/move_rel', action)
    backend_post('/api/capture', None)

    return jsonify({
        "ok": True,
        "action": action,
    })


def bootstrap():
    # Set a goal near a corner and kick off the first capture
    try:
        backend_post('/api/goal', {"x": 40, "y": 0, "z": 40})
        backend_post('/api/capture', None)
    except Exception:
        pass

# Start bootstrap thread at import time (Flask 3.x removed before_first_request)
threading.Thread(target=bootstrap, daemon=True).start()


if __name__ == '__main__':
    app.run(host='0.0.0.0', port=5001)


