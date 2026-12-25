"""Font loading and theme CSS for BNMV Linux."""

import ctypes
import ctypes.util
import os

import gi

gi.require_version("Gtk", "4.0")
from gi.repository import Gtk

from .config import FONTS_DIR

FONT_FILES = [
    "ndot55.otf",
    "ndot57.otf",
    "ntype82.otf",
    "google_sans_flex.ttf",
]

FONT_FAMILIES = {
    "NDot": "Ndot 57",
    "NType": "NType 82",
    "Google Sans Flex": "Google Sans Flex",
}

BASE_CSS = """
.link-card {
    padding: 0;
    border-radius: 16px;
    background-color: alpha(currentColor, 0.06);
    border: 1px solid alpha(currentColor, 0.08);
    box-shadow: none;
}
.link-card:hover {
    background-color: alpha(currentColor, 0.11);
}
.link-card-title {
    font-weight: bold;
}
.link-card-subtitle {
    font-size: 0.9em;
    opacity: 0.7;
}
.discord-card {
    background-color: alpha(@accent_bg_color, 0.18);
    border: 1px solid alpha(@accent_bg_color, 0.55);
}
.discord-card:hover {
    background-color: alpha(@accent_bg_color, 0.28);
}
.overlay-window {
    background-color: transparent;
}
"""

# Beta "Nothing" theme: black background, Nothing Red accent, white text.
NOTHING_CSS = """
@define-color accent_color #D71921;
@define-color accent_bg_color #D71921;
@define-color accent_fg_color #FFFFFF;
@define-color window_bg_color #000000;
@define-color window_fg_color #FFFFFF;
@define-color view_bg_color #000000;
@define-color view_fg_color #FFFFFF;
@define-color card_bg_color #111111;
@define-color card_fg_color #FFFFFF;
@define-color headerbar_bg_color #000000;
@define-color headerbar_fg_color #FFFFFF;
@define-color popover_bg_color #111111;
@define-color popover_fg_color #FFFFFF;
@define-color sidebar_bg_color #000000;
@define-color sidebar_fg_color #FFFFFF;
"""

_fonts_registered = False


def register_fonts():
    """Register bundled fonts with fontconfig for this process."""
    global _fonts_registered
    if _fonts_registered:
        return
    _fonts_registered = True
    lib = ctypes.util.find_library("fontconfig")
    if not lib:
        return
    try:
        fc = ctypes.CDLL(lib)
        fc.FcConfigAppFontAddFile.argtypes = [ctypes.c_void_p, ctypes.c_char_p]
        fc.FcConfigAppFontAddFile.restype = ctypes.c_int
        for name in FONT_FILES:
            path = os.path.join(FONTS_DIR, name)
            if os.path.isfile(path):
                fc.FcConfigAppFontAddFile(None, path.encode("utf-8"))
    except Exception:
        pass


def build_css(cfg):
    css = ""
    if cfg.get("theme") == "Nothing":
        css += NOTHING_CSS
    css += BASE_CSS

    font = cfg.get("font", "Google Sans Flex")
    family = FONT_FAMILIES.get(font, "Google Sans Flex")
    css += f'window {{ font-family: "{family}"; }}\n'

    if font == "Google Sans Flex":
        weight = int(cfg.get("gsans_weight", 400))
        width = int(cfg.get("gsans_width", 100))
        rounding = int(cfg.get("gsans_rounding", 0))
        slant = -int(cfg.get("gsans_slant", 0))
        css += (
            "window { font-variation-settings: "
            f"'wght' {weight}, 'wdth' {width}, 'ROND' {rounding}, 'slnt' {slant}; }}\n"
        )
    return css


def apply_theme(display, cfg, old_provider=None):
    """Apply the theme CSS to the display. Returns the new provider."""
    if old_provider is not None:
        try:
            Gtk.StyleContext.remove_provider_for_display(display, old_provider)
        except Exception:
            pass
    provider = Gtk.CssProvider()
    css = build_css(cfg)
    try:
        provider.load_from_data(css.encode("utf-8"))
    except Exception:
        # Fall back to the base CSS without variation settings.
        try:
            provider.load_from_data((BASE_CSS).encode("utf-8"))
        except Exception:
            pass
    try:
        Gtk.StyleContext.add_provider_for_display(
            display, provider, Gtk.STYLE_PROVIDER_PRIORITY_USER
        )
    except Exception:
        pass
    return provider
