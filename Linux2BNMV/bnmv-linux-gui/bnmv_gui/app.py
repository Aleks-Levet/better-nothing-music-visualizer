"""Main window and application object for BNMV Linux."""

import re
import shutil
import subprocess
import sys
import time

import gi

gi.require_version("Gtk", "4.0")
gi.require_version("Adw", "1")
gi.require_version("Gdk", "4.0")
from gi.repository import Adw, Gtk, GLib, Gio, Gdk

from . import theme
from .config import APP_NAME, SCRIPT, load_config, save_config
from .overlay import WindowOverlay
from .tabs.audio_tab import build_audio_tab
from .tabs.haptics_tab import build_haptics_tab
from .tabs.overlays_tab import build_overlays_tab
from .tabs.settings_tab import build_settings_tab
from .widgets import CavaVisualizer
from .workers import CavaWorker, StreamerWorker

CAVA_AVAILABLE = shutil.which("cava") is not None


def _fmt_time(seconds):
    seconds = max(0, int(seconds))
    h = seconds // 3600
    m = (seconds % 3600) // 60
    s = seconds % 60
    if h:
        return f"{h}:{m:02d}:{s:02d}"
    return f"{m:02d}:{s:02d}"


def _fmt_bytes(num):
    num = max(0.0, float(num))
    for unit in ("B", "KB", "MB", "GB"):
        if num < 1024.0 or unit == "GB":
            if unit == "B":
                return f"{int(num)} {unit}"
            return f"{num:.1f} {unit}"
        num /= 1024.0
    return f"{num:.1f} GB"


class BnmvWindow(Adw.ApplicationWindow):
    def __init__(self, app):
        super().__init__(application=app)
        self.set_title(APP_NAME)
        self.set_default_size(560, 760)

        self.cfg = load_config()
        self.worker = None
        self.cava_worker = None
        self.vis_widgets = []
        self.vis_window = None
        self.overlay = None
        self.stats_window = None
        self._stats_timer = None
        self._save_source_id = None
        self._css_provider = None
        self.stream_start_time = None
        self.last_session_seconds = 0.0
        self.connected_devices = set()
        self._haptic_amp = 0.0

        self.tab_view = Adw.TabView()
        tab_bar = Adw.TabBar()
        tab_bar.set_view(self.tab_view)

        # Never allow tabs to be closed
        def _block_close(view, page):
            view.close_page_finish(page, False)

        self.tab_view.connect("close-page", _block_close)

        # Bottom navigation, like the Android app
        tab_bar.set_autohide(False)
        vbox = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=0)
        vbox.append(self.tab_view)
        vbox.append(tab_bar)

        # Overlay bars drawn over the edges of this window
        overlay_host = Gtk.Overlay()
        overlay_host.set_child(vbox)
        self.overlay = WindowOverlay(self.cfg)
        overlay_host.add_overlay(self.overlay.box)
        self.set_content(overlay_host)

        self.overlays_page = None
        build_audio_tab(self, self.tab_view)
        build_haptics_tab(self, self.tab_view)
        build_overlays_tab(self, self.tab_view)
        build_settings_tab(self, self.tab_view)

        self.apply_theme()

        if CAVA_AVAILABLE:
            self._restart_cava()

        if not self.cfg.get("source"):
            self._guess_source()
        else:
            self.source_row.set_text(self.cfg["source"])

    # ------------------------------------------------------------------ tabs
    def add_tab(self, tab_view, page, title, icon_name):
        tab = tab_view.append(page)
        tab.set_title(title)
        if icon_name:
            tab.set_icon(Gio.ThemedIcon.new(icon_name))
        tab_view.set_page_pinned(tab, True)
        return tab

    def scrolled_root(self, page):
        scrolled = Gtk.ScrolledWindow()
        scrolled.set_policy(Gtk.PolicyType.NEVER, Gtk.PolicyType.AUTOMATIC)
        root = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=16)
        root.set_margin_top(16)
        root.set_margin_bottom(16)
        root.set_margin_start(16)
        root.set_margin_end(16)
        scrolled.set_child(root)
        page.set_child(scrolled)
        return root

    @staticmethod
    def title_label(text):
        label = Gtk.Label(label=text, xalign=0)
        label.add_css_class("title-1")
        return label

    # ------------------------------------------------------------------ theme
    def apply_theme(self):
        display = Gdk.Display.get_default()
        if display is None:
            return
        self._css_provider = theme.apply_theme(display, self.cfg, self._css_provider)

    def _on_theme_selected(self, value):
        self.cfg["theme"] = value
        self.apply_theme()
        self._schedule_save()

    def _on_beta_toggled(self, switch, _pspec=None):
        enabled = bool(switch.get_active())
        self.cfg["beta_features"] = enabled
        if hasattr(self, "theme_seg"):
            self.theme_seg.set_option_visible("Nothing", enabled)
            if not enabled and self.cfg.get("theme") == "Nothing":
                self.cfg["theme"] = "Default"
                self.theme_seg.set_selected("Default")
                self.apply_theme()
        self._schedule_save()

    def _on_font_selected(self, value):
        self.cfg["font"] = value
        if hasattr(self, "gsans_box"):
            self.gsans_box.set_visible(value == "Google Sans Flex")
        self.apply_theme()
        self._schedule_save()

    def _on_gsans_changed(self, _value=None):
        if hasattr(self, "gsans_weight_scale"):
            self.cfg["gsans_weight"] = int(self.gsans_weight_scale.get_value())
            self.cfg["gsans_width"] = int(self.gsans_width_scale.get_value())
            self.cfg["gsans_rounding"] = int(self.gsans_rounding_scale.get_value())
            self.cfg["gsans_slant"] = int(self.gsans_slant_scale.get_value())
            self.apply_theme()
            self._schedule_save()

    def _reset_gsans(self):
        for attr, value in [
            ("gsans_weight_scale", 400),
            ("gsans_width_scale", 100),
            ("gsans_rounding_scale", 0),
            ("gsans_slant_scale", 0),
        ]:
            scale = getattr(self, attr, None)
            if scale is not None:
                scale.set_value(value)
        self._on_gsans_changed()

    def _go_to_overlays(self):
        if self.overlays_page is not None:
            self.tab_view.set_selected_page(self.overlays_page)

    # ------------------------------------------------------------------ overlay
    def _on_overlay_toggle(self, *_args):
        if getattr(self, "overlay_switch", None) is not None:
            self.cfg["overlay_enabled"] = bool(self.overlay_switch.get_active())
        self.overlay.apply_config(self.cfg)
        self._schedule_save()

    def _on_overlay_setting(self, key, value):
        self.cfg[key] = value
        self.overlay.apply_config(self.cfg)
        self._schedule_save()

    # ------------------------------------------------------------------- save
    def _collect_cfg(self):
        c = dict(self.cfg)

        def get(attr, fn, default=None):
            w = getattr(self, attr, None)
            if w is None:
                return default
            try:
                return fn(w)
            except Exception:
                return default

        c["source"] = get("source_row", lambda w: w.get_text().strip(), c.get("source", ""))
        c["gain"] = get("gain_scale", lambda w: w.get_value(), c.get("gain", 4.0))
        c["fps"] = get("fps_scale", lambda w: w.get_value(), c.get("fps", 60.0))
        c["autogain"] = get("autogain_switch", lambda w: bool(w.get_active()), c.get("autogain", True))
        c["samplerate"] = int(get("samplerate_scale", lambda w: w.get_value(), c.get("samplerate", 48000)))
        c["fft_size"] = int(get("fft_size_scale", lambda w: w.get_value(), c.get("fft_size", 2048)))
        c["chunk_frames"] = int(get("chunk_frames_scale", lambda w: w.get_value(), c.get("chunk_frames", 256)))
        c["db_min"] = get("db_min_scale", lambda w: w.get_value(), c.get("db_min", -40.0))
        c["db_max"] = get("db_max_scale", lambda w: w.get_value(), c.get("db_max", 0.0))
        c["agc_target"] = get("agc_target_scale", lambda w: w.get_value(), c.get("agc_target", -8.0))
        c["agc_tau"] = get("agc_tau_scale", lambda w: w.get_value(), c.get("agc_tau", 4.0))
        c["agc_min_db"] = get("agc_min_db_scale", lambda w: w.get_value(), c.get("agc_min_db", -50.0))
        c["agc_max_db"] = get("agc_max_db_scale", lambda w: w.get_value(), c.get("agc_max_db", 20.0))
        c["device_name"] = get("device_name_row", lambda w: w.get_text().strip(), c.get("device_name", ""))
        c["model"] = get("model_row", lambda w: w.get_text().strip(), c.get("model", "Linux PC"))
        c["host_ip"] = get("host_ip_row", lambda w: w.get_text().strip(), c.get("host_ip", ""))
        c["vis_bars"] = int(get("vis_bars_scale", lambda w: w.get_value(), c.get("vis_bars", 48)))
        c["font"] = get("font_seg", lambda w: w.get_selected(), c.get("font", "Google Sans Flex"))
        c["theme"] = get("theme_seg", lambda w: w.get_selected(), c.get("theme", "Default"))
        c["gsans_weight"] = int(get("gsans_weight_scale", lambda w: w.get_value(), c.get("gsans_weight", 400)))
        c["gsans_width"] = int(get("gsans_width_scale", lambda w: w.get_value(), c.get("gsans_width", 100)))
        c["gsans_rounding"] = int(get("gsans_rounding_scale", lambda w: w.get_value(), c.get("gsans_rounding", 0)))
        c["gsans_slant"] = int(get("gsans_slant_scale", lambda w: w.get_value(), c.get("gsans_slant", 0)))
        c["beta_features"] = get("beta_switch", lambda w: bool(w.get_active()), c.get("beta_features", False))
        c["overlay_enabled"] = get("overlay_switch", lambda w: bool(w.get_active()), c.get("overlay_enabled", False))
        c["overlay_top_enabled"] = get("overlay_top_switch", lambda w: bool(w.get_active()), c.get("overlay_top_enabled", True))
        c["overlay_bottom_enabled"] = get("overlay_bottom_switch", lambda w: bool(w.get_active()), c.get("overlay_bottom_enabled", True))
        c["overlay_height"] = int(get("overlay_height_scale", lambda w: w.get_value(), c.get("overlay_height", 48)))
        c["overlay_opacity"] = int(get("overlay_opacity_scale", lambda w: w.get_value(), c.get("overlay_opacity", 80)))
        c["overlay_sensitivity"] = get("overlay_sensitivity_scale", lambda w: w.get_value(), c.get("overlay_sensitivity", 1.0))
        return c

    def _schedule_save(self):
        if self._save_source_id is not None:
            try:
                GLib.source_remove(self._save_source_id)
            except Exception:
                pass
        self._save_source_id = GLib.timeout_add(500, self._do_save)

    def _do_save(self):
        self._save_source_id = None
        self.cfg = self._collect_cfg()
        save_config(self.cfg)
        return False

    # --------------------------------------------------------------- source
    def _guess_source(self, force=False):
        current = self.source_row.get_text().strip() if hasattr(self, "source_row") else ""
        if current and not force:
            return
        try:
            result = subprocess.run(
                ["pactl", "get-default-sink"], capture_output=True, text=True
            )
            sink = result.stdout.strip()
            if not sink:
                self._log("Could not detect default audio sink.")
                return
            monitor = f"{sink}.monitor"
            result2 = subprocess.run(
                ["pactl", "list", "short", "sources"], capture_output=True, text=True
            )
            if monitor in result2.stdout:
                self.source_row.set_text(monitor)
                self._schedule_save()
            else:
                self._log(f"Warning: monitor source '{monitor}' not found")
        except Exception as e:
            self._log(f"Could not detect source: {e}")

    # ------------------------------------------------------------------ log
    def _log(self, msg):
        m = re.search(r"Connected to ([0-9.]+)", msg)
        if m:
            self.connected_devices.add(m.group(1))
        m = re.search(r"Device ([0-9.]+) disconnected", msg)
        if m:
            self.connected_devices.discard(m.group(1))
        if not hasattr(self, "log_view"):
            return
        buf = self.log_view.get_buffer()
        end = buf.get_end_iter()
        buf.insert(end, msg + "\n")
        mark = buf.create_mark(None, buf.get_end_iter(), False)
        self.log_view.scroll_to_mark(mark, 0.0, True, 0.0, 1.0)

    # ------------------------------------------------------------- visualizer
    def _restart_cava(self):
        if not CAVA_AVAILABLE:
            return
        if self.cava_worker is not None:
            self.cava_worker.stop()
            self.cava_worker.join(timeout=2)
        bars = int(self.cfg.get("vis_bars", 48))
        self.cava_worker = CavaWorker(self._on_cava_bars, bars=bars)
        self.cava_worker.start()

    def _on_vis_bars_changed(self):
        scale = getattr(self, "vis_bars_scale", None)
        if scale is None:
            return
        new_bars = int(scale.get_value())
        if new_bars != int(self.cfg.get("vis_bars", 48)):
            self.cfg["vis_bars"] = new_bars
            self._restart_cava()
        self._schedule_save()

    def _on_cava_bars(self, bars):
        GLib.idle_add(self._update_cava, bars)

    def _update_cava(self, bars):
        for widget in list(self.vis_widgets):
            try:
                widget.set_bars(bars)
            except Exception:
                pass
        if self.overlay is not None:
            try:
                if self.cfg.get("overlay_enabled"):
                    self.overlay.set_bars(bars)
            except Exception:
                pass
        self._update_haptics(bars)
        return False

    def _update_haptics(self, bars):
        if getattr(self, "haptic_monitor", None) is None:
            return
        if not bars:
            return
        bass = bars[: max(1, len(bars) // 6)]
        raw = (sum(bass) / len(bass)) / 100.0
        prev = self._haptic_amp
        if raw > prev:
            self._haptic_amp = prev + (raw - prev) * 0.35
        else:
            self._haptic_amp = prev + (raw - prev) * 0.08
        beat = (raw - prev) > 0.12 and raw > 0.2
        self.haptic_monitor.set_amplitude(self._haptic_amp)
        self.haptic_monitor.set_beat(beat)
        if hasattr(self, "haptic_amp_label"):
            self.haptic_amp_label.set_label(f"Amplitude: {int(self._haptic_amp * 100)}%")
        if hasattr(self, "haptic_beat_label"):
            self.haptic_beat_label.set_label("Beat: detected" if beat else "Beat: —")

    def _open_visualizer_window(self):
        if not CAVA_AVAILABLE:
            return
        if self.vis_window is not None:
            self.vis_window.present()
            return
        win = Adw.Window(application=self.get_application())
        win.set_title("Visualizer")
        win.set_default_size(900, 520)

        toolbar = Adw.ToolbarView()
        header = Adw.HeaderBar()
        toolbar.add_top_bar(header)
        vis = CavaVisualizer(height=400)
        self.vis_widgets.append(vis)
        toolbar.set_content(vis)
        win.set_content(toolbar)
        self.vis_window = win

        def _on_close(_w):
            if vis in self.vis_widgets:
                self.vis_widgets.remove(vis)
            self.vis_window = None
            return False

        win.connect("close-request", _on_close)
        win.present()

    # -------------------------------------------------------------- streaming
    def _collect_args(self):
        source = self.source_row.get_text().strip() or "auto"
        args = [
            f"--source={source}",
            "--listen-port=8888",
            "--send-port=8889",
            f"--gain={self.gain_scale.get_value()}",
            f"--fps={self.fps_scale.get_value()}",
        ]
        if not self.autogain_switch.get_active():
            args.append("--no-autogain")
        args += [
            f"--samplerate={int(self.samplerate_scale.get_value())}",
            f"--fft-size={int(self.fft_size_scale.get_value())}",
            f"--chunk-frames={int(self.chunk_frames_scale.get_value())}",
            f"--db-min={self.db_min_scale.get_value()}",
            f"--db-max={self.db_max_scale.get_value()}",
            f"--agc-target-db={self.agc_target_scale.get_value()}",
            f"--agc-tau={self.agc_tau_scale.get_value()}",
            f"--agc-min-db={self.agc_min_db_scale.get_value()}",
            f"--agc-max-db={self.agc_max_db_scale.get_value()}",
            f"--device-name={self.device_name_row.get_text().strip()}",
            f"--model={self.model_row.get_text().strip()}",
            f"--host-ip={self.host_ip_row.get_text().strip()}",
        ]
        return args

    def on_start(self):
        if self.worker and self.worker.is_alive():
            self._log("Stream already running.")
            return

        self._do_save()
        args = self._collect_args()
        self.connected_devices.clear()
        self.stream_start_time = time.monotonic()
        self.last_session_seconds = 0.0
        self.worker = StreamerWorker(args, self._log, self._on_finished)
        self.worker.start()

        self.start_btn.set_sensitive(False)
        self.stop_btn.set_sensitive(True)
        self.status_label.set_label("Streaming...")
        self._log(f"Started: python3 {SCRIPT} {' '.join(args)}")

    def on_stop(self):
        if self.worker:
            self.worker.stop()
            self.worker.join()
        self._end_session()
        self.start_btn.set_sensitive(True)
        self.stop_btn.set_sensitive(False)
        self.status_label.set_label("Ready — not streaming")
        self._log("Stream stopped.")

    def _end_session(self):
        if self.stream_start_time is not None:
            self.last_session_seconds = time.monotonic() - self.stream_start_time
            self.stream_start_time = None

    def _on_finished(self, code):
        GLib.idle_add(self._finish_ui, code)

    def _finish_ui(self, code):
        self._end_session()
        self.start_btn.set_sensitive(True)
        self.stop_btn.set_sensitive(False)
        self.status_label.set_label(f"Stopped (exit code {code})")
        self._log(f"Process exited with code {code}")
        return False

    def collect_stats(self):
        running = self.worker is not None and self.worker.is_alive()
        if running:
            elapsed = (
                time.monotonic() - self.stream_start_time
                if self.stream_start_time is not None
                else 0.0
            )
            status = "Streaming"
        else:
            elapsed = self.last_session_seconds
            status = "Stopped" if self.worker is not None else "Ready"

        devices = ", ".join(sorted(self.connected_devices)) if self.connected_devices else "None"
        try:
            fps = float(self.fps_scale.get_value())
        except Exception:
            fps = float(self.cfg.get("fps", 60))
        try:
            gain = float(self.gain_scale.get_value())
        except Exception:
            gain = float(self.cfg.get("gain", 4.0))
        try:
            source = self.source_row.get_text().strip() or "auto"
        except Exception:
            source = self.cfg.get("source", "") or "auto"

        connected_time = elapsed if self.connected_devices else 0.0
        frames = int(connected_time * fps)
        data = frames * 768

        return {
            "status": status,
            "session": _fmt_time(elapsed),
            "devices": devices,
            "frames": f"{frames:,}",
            "data": _fmt_bytes(data),
            "fps": f"{fps:.0f}",
            "gain": f"{gain:.1f}",
            "source": source,
            "ports": "8888 / 8889",
        }

    def do_close_request(self):
        if self._save_source_id is not None:
            try:
                GLib.source_remove(self._save_source_id)
            except Exception:
                pass
            self._save_source_id = None
        if self._stats_timer is not None:
            try:
                GLib.source_remove(self._stats_timer)
            except Exception:
                pass
            self._stats_timer = None
        self._do_save()
        if self.stats_window is not None:
            try:
                self.stats_window.close()
            except Exception:
                pass
            self.stats_window = None
        if self.vis_window is not None:
            try:
                self.vis_window.close()
            except Exception:
                pass
            self.vis_window = None
        if self.cava_worker is not None:
            self.cava_worker.stop()
        if self.worker is not None and self.worker.is_alive():
            self.worker.stop()
        return False


class BnmvApp(Adw.Application):
    def __init__(self):
        super().__init__(application_id="com.bnmv.linux-gui", flags=0)

    def do_activate(self):
        win = BnmvWindow(self)
        win.present()


def main():
    theme.register_fonts()
    app = BnmvApp()
    return app.run(sys.argv)
