"""App constants and saved configuration for BNMV Linux."""

import json
import os
import socket

APP_NAME = "BNMV Linux"
APP_VERSION = "0.1.0"
REPO_URL = "https://github.com/NoName0174/better-nothing-music-visualizer"
CHANGELOG_URL = REPO_URL + "/blob/main/CHANGELOG.md"
LICENSE_PAGE_URL = REPO_URL + "/blob/main/LICENSE.md"
LICENSE_RAW_URL = (
    "https://raw.githubusercontent.com/NoName0174/"
    "better-nothing-music-visualizer/main/LICENSE.md"
)
UPDATES_API_URL = (
    "https://api.github.com/repos/NoName0174/"
    "better-nothing-music-visualizer/releases/latest"
)
DISCORD_URL = "https://discord.gg/h7DYNttc8K"

PROJECT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SCRIPT = os.path.join(PROJECT_ROOT, "bnmv_stream.py")
FONTS_DIR = os.path.join(PROJECT_ROOT, "fonts")

CONFIG_DIR = os.path.join(
    os.environ.get("XDG_CONFIG_HOME", os.path.expanduser("~/.config")),
    "bnmv-linux-gui",
)
CONFIG_PATH = os.path.join(CONFIG_DIR, "config.json")

DEFAULTS = {
    "source": "",
    "gain": 4.0,
    "fps": 60.0,
    "autogain": True,
    "samplerate": 48000,
    "fft_size": 2048,
    "chunk_frames": 256,
    "db_min": -40.0,
    "db_max": 0.0,
    "agc_target": -8.0,
    "agc_tau": 4.0,
    "agc_min_db": -50.0,
    "agc_max_db": 20.0,
    "device_name": "",
    "model": "Linux PC",
    "host_ip": "",
    "vis_bars": 48,
    "theme": "Default",
    "font": "Google Sans Flex",
    "gsans_weight": 400,
    "gsans_width": 100,
    "gsans_rounding": 0,
    "gsans_slant": 0,
    "beta_features": False,
    "overlay_enabled": False,
    "overlay_top_enabled": True,
    "overlay_bottom_enabled": True,
    "overlay_height": 48,
    "overlay_opacity": 80,
    "overlay_sensitivity": 1.0,
}


def load_config():
    cfg = dict(DEFAULTS)
    try:
        with open(CONFIG_PATH, "r", encoding="utf-8") as f:
            data = json.load(f)
        if isinstance(data, dict):
            for key, value in data.items():
                if key in cfg and isinstance(value, (int, float, str, bool)):
                    cfg[key] = value
    except (OSError, ValueError):
        pass
    if not cfg.get("device_name"):
        cfg["device_name"] = socket.gethostname()
    if not cfg.get("beta_features") and cfg.get("theme") == "Nothing":
        cfg["theme"] = "Default"
    return cfg


def save_config(cfg):
    try:
        os.makedirs(CONFIG_DIR, exist_ok=True)
        with open(CONFIG_PATH, "w", encoding="utf-8") as f:
            json.dump(cfg, f, indent=2)
    except OSError:
        pass
