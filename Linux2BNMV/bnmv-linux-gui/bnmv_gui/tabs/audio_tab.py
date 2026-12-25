"""The BNMV tab: audio source, audio adjustments, stream controls and log."""

import gi

gi.require_version("Gtk", "4.0")
gi.require_version("Adw", "1")
from gi.repository import Gtk, Adw

from ..widgets import make_slider_row


def build_audio_tab(win, tab_view):
    page = Adw.NavigationPage(title="BNMV")
    root = win.scrolled_root(page)
    root.append(win.title_label("BNMV"))

    win.status_label = Gtk.Label(label="Ready - not streaming", xalign=0)
    win.status_label.add_css_class("title-3")
    root.append(win.status_label)

    # ---- Audio source ----
    group = Adw.PreferencesGroup()
    root.append(group)
    src_exp = Adw.ExpanderRow()
    src_exp.set_title("Audio source")
    src_exp.set_subtitle("PulseAudio / PipeWire source to capture")
    src_exp.add_prefix(Gtk.Image.new_from_icon_name("audio-input-microphone-symbolic"))
    src_exp.set_expanded(True)
    group.add(src_exp)

    win.source_row = Adw.EntryRow(title="Source")
    detect_btn = Gtk.Button.new_from_icon_name("view-refresh-symbolic")
    detect_btn.set_tooltip_text("Detect default audio source")
    detect_btn.add_css_class("flat")
    detect_btn.connect("clicked", lambda _b: win._guess_source(force=True))
    win.source_row.add_suffix(detect_btn)
    win.source_row.connect("notify::text", lambda *_: win._schedule_save())
    src_exp.add_row(win.source_row)

    listen_row = Adw.ActionRow(title="Listen port", subtitle="UDP 8888 (fixed)")
    listen_row.set_activatable(False)
    src_exp.add_row(listen_row)
    send_row = Adw.ActionRow(title="Send port", subtitle="UDP 8889 (fixed)")
    send_row.set_activatable(False)
    src_exp.add_row(send_row)

    # ---- Audio adjustments ----
    group2 = Adw.PreferencesGroup()
    root.append(group2)
    adj_exp = Adw.ExpanderRow()
    adj_exp.set_title("Audio adjustments")
    adj_exp.set_subtitle("Gain, FPS and auto-gain")
    adj_exp.add_prefix(Gtk.Image.new_from_icon_name("audio-volume-high-symbolic"))
    adj_exp.set_expanded(True)
    group2.add(adj_exp)

    cfg = win.cfg
    box, win.gain_scale = make_slider_row(
        "Gain",
        0.0,
        20.0,
        0.5,
        float(cfg["gain"]),
        lambda v: f"{v:.1f}",
        lambda _v: win._schedule_save(),
    )
    adj_exp.add_row(box)

    box, win.fps_scale = make_slider_row(
        "FPS",
        1.0,
        120.0,
        1.0,
        float(cfg["fps"]),
        lambda v: f"{int(v)}",
        lambda _v: win._schedule_save(),
    )
    adj_exp.add_row(box)

    win.autogain_switch = Adw.SwitchRow(title="Auto-gain", subtitle="Adapt gain to the audio")
    win.autogain_switch.set_active(bool(cfg.get("autogain", True)))
    win.autogain_switch.connect("notify::active", lambda *_a: win._schedule_save())
    adj_exp.add_row(win.autogain_switch)

    # ---- Advanced audio ----
    group3 = Adw.PreferencesGroup()
    root.append(group3)
    adv_exp = Adw.ExpanderRow()
    adv_exp.set_title("Advanced audio")
    adv_exp.set_subtitle("Samplerate, FFT, chunks and AGC")
    adv_exp.add_prefix(Gtk.Image.new_from_icon_name("emblem-system-symbolic"))
    group3.add(adv_exp)

    box, win.samplerate_scale = make_slider_row(
        "Samplerate", 8000, 192000, 1000, float(cfg["samplerate"]),
        lambda v: f"{int(v)} Hz", lambda _v: win._schedule_save(),
    )
    adv_exp.add_row(box)
    box, win.fft_size_scale = make_slider_row(
        "FFT size", 256, 4096, 256, float(cfg["fft_size"]),
        lambda v: f"{int(v)}", lambda _v: win._schedule_save(),
    )
    adv_exp.add_row(box)
    box, win.chunk_frames_scale = make_slider_row(
        "Chunk frames", 32, 1024, 32, float(cfg["chunk_frames"]),
        lambda v: f"{int(v)}", lambda _v: win._schedule_save(),
    )
    adv_exp.add_row(box)
    box, win.db_min_scale = make_slider_row(
        "dB min", -100.0, 0.0, 1.0, float(cfg["db_min"]),
        lambda v: f"{v:.1f} dB", lambda _v: win._schedule_save(),
    )
    adv_exp.add_row(box)
    box, win.db_max_scale = make_slider_row(
        "dB max", -100.0, 0.0, 1.0, float(cfg["db_max"]),
        lambda v: f"{v:.1f} dB", lambda _v: win._schedule_save(),
    )
    adv_exp.add_row(box)
    box, win.agc_target_scale = make_slider_row(
        "AGC target", -50.0, 0.0, 0.5, float(cfg["agc_target"]),
        lambda v: f"{v:.1f} dB", lambda _v: win._schedule_save(),
    )
    adv_exp.add_row(box)
    box, win.agc_tau_scale = make_slider_row(
        "AGC tau", 0.1, 60.0, 0.1, float(cfg["agc_tau"]),
        lambda v: f"{v:.1f} s", lambda _v: win._schedule_save(),
    )
    adv_exp.add_row(box)
    box, win.agc_min_db_scale = make_slider_row(
        "AGC min", -60.0, 0.0, 1.0, float(cfg["agc_min_db"]),
        lambda v: f"{v:.1f} dB", lambda _v: win._schedule_save(),
    )
    adv_exp.add_row(box)
    box, win.agc_max_db_scale = make_slider_row(
        "AGC max", 0.0, 50.0, 1.0, float(cfg["agc_max_db"]),
        lambda v: f"{v:.1f} dB", lambda _v: win._schedule_save(),
    )
    adv_exp.add_row(box)

    # ---- Start / Stop ----
    btns = Gtk.Box(orientation=Gtk.Orientation.HORIZONTAL, spacing=12)
    btns.set_halign(Gtk.Align.CENTER)
    root.append(btns)

    win.start_btn = Gtk.Button(label="Start Stream")
    win.start_btn.add_css_class("suggested-action")
    win.start_btn.add_css_class("pill")
    win.start_btn.connect("clicked", lambda _b: win.on_start())
    btns.append(win.start_btn)

    win.stop_btn = Gtk.Button(label="Stop Stream")
    win.stop_btn.add_css_class("pill")
    win.stop_btn.set_sensitive(False)
    win.stop_btn.connect("clicked", lambda _b: win.on_stop())
    btns.append(win.stop_btn)

    # ---- Log ----
    log_group = Adw.PreferencesGroup(title="Log")
    root.append(log_group)
    scrolled = Gtk.ScrolledWindow()
    scrolled.set_policy(Gtk.PolicyType.AUTOMATIC, Gtk.PolicyType.AUTOMATIC)
    scrolled.set_min_content_height(160)
    scrolled.set_vexpand(True)
    win.log_view = Gtk.TextView()
    win.log_view.set_editable(False)
    win.log_view.set_monospace(True)
    win.log_view.set_wrap_mode(Gtk.WrapMode.WORD_CHAR)
    win.log_view.set_left_margin(12)
    win.log_view.set_right_margin(12)
    win.log_view.set_top_margin(8)
    win.log_view.set_bottom_margin(8)
    scrolled.set_child(win.log_view)
    log_group.add(scrolled)

    win.add_tab(tab_view, page, "BNMV", "audio-x-generic-symbolic")
    return page
