"""Visualizer overlay drawn on the edges of the BNMV window itself."""

import gi

gi.require_version("Gtk", "4.0")
from gi.repository import Gtk

from .widgets import CavaVisualizer


class WindowOverlay:
    """Top and bottom visualizer strips over the app window content."""

    def __init__(self, cfg):
        self.top = CavaVisualizer(height=int(cfg.get("overlay_height", 48)),
                                  transparent=True, flip=True)
        self.bottom = CavaVisualizer(height=int(cfg.get("overlay_height", 48)),
                                     transparent=True)

        self.box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=0)
        self.box.set_halign(Gtk.Align.FILL)
        self.box.set_valign(Gtk.Align.FILL)
        self.box.set_can_target(False)
        self.box.append(self.top)
        spacer = Gtk.Box()
        spacer.set_vexpand(True)
        spacer.set_can_target(False)
        self.box.append(spacer)
        self.box.append(self.bottom)
        self.apply_config(cfg)

    def apply_config(self, cfg):
        height = int(cfg.get("overlay_height", 48))
        opacity = max(0.1, min(1.0, float(cfg.get("overlay_opacity", 80)) / 100.0))
        enabled = bool(cfg.get("overlay_enabled", False))
        sensitivity = float(cfg.get("overlay_sensitivity", 1.0))
        for widget, edge_key in (
            (self.top, "overlay_top_enabled"),
            (self.bottom, "overlay_bottom_enabled"),
        ):
            widget.set_content_height(height)
            widget.sensitivity = sensitivity
            widget.set_opacity(opacity)
            widget.set_visible(enabled and bool(cfg.get(edge_key, True)))
            widget.queue_draw()

    def set_bars(self, bars):
        self.top.set_bars(bars)
        self.bottom.set_bars(bars)
