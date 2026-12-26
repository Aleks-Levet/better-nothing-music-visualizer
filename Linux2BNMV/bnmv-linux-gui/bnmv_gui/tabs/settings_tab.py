"""The Settings tab: stats, theme/font, Discord and app info."""

import gi

gi.require_version("Gtk", "4.0")
gi.require_version("Adw", "1")
from gi.repository import Gtk, Adw

from ..config import APP_VERSION, DISCORD_URL
from ..dialogs import open_url, show_about_dialog, show_stats_window
from ..widgets import (
    LinkCard,
    make_entry,
    make_labelled_segmented,
    make_slider_row,
)


def build_settings_tab(win, tab_view):
    page = Adw.NavigationPage(title="Settings")
    root = win.scrolled_root(page)
    root.append(win.title_label("Settings"))
    cfg = win.cfg

    # ---- Streaming stats ----
    stats_card = LinkCard(
        "utilities-system-monitor-symbolic",
        "Streaming stats",
        "Session time, connected devices and traffic",
        lambda: show_stats_window(win),
    )
    root.append(stats_card)

    # ---- App theme and font ----
    group = Adw.PreferencesGroup()
    root.append(group)
    theme_exp = Adw.ExpanderRow()
    theme_exp.set_title("App theme and font")
    theme_exp.set_subtitle("Fonts, Material You and beta Nothing theme")
    theme_exp.add_prefix(Gtk.Image.new_from_icon_name("preferences-desktop-theme-symbolic"))
    theme_exp.set_expanded(True)
    group.add(theme_exp)

    win.beta_switch = Adw.SwitchRow(
        title="Beta features",
        subtitle="Enable experimental features like the Nothing theme",
    )
    win.beta_switch.set_active(bool(cfg.get("beta_features", False)))
    win.beta_switch.connect("notify::active", win._on_beta_toggled)
    theme_exp.add_row(win.beta_switch)

    font_box, win.font_seg = make_labelled_segmented(
        "Font",
        [("NDot", "NDot"), ("NType", "NType"), ("Google Sans Flex", "Google Sans Flex")],
        cfg.get("font", "Google Sans Flex"),
        win._on_font_selected,
    )
    theme_exp.add_row(font_box)

    # Google Sans Flex adjustments (shown only when that font is selected)
    win.gsans_box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=2)
    win.gsans_box.set_visible(cfg.get("font", "Google Sans Flex") == "Google Sans Flex")
    gs_title = Gtk.Label(label="Google Sans Flex", xalign=0)
    gs_title.add_css_class("heading")
    gs_title.set_margin_top(10)
    gs_title.set_margin_start(12)
    win.gsans_box.append(gs_title)

    box, win.gsans_weight_scale = make_slider_row(
        "Weight", 100.0, 1000.0, 10.0, float(cfg.get("gsans_weight", 400)),
        lambda v: f"{int(v)}", win._on_gsans_changed,
    )
    win.gsans_box.append(box)
    box, win.gsans_width_scale = make_slider_row(
        "Width", 25.0, 150.0, 5.0, float(cfg.get("gsans_width", 100)),
        lambda v: f"{int(v)}%", win._on_gsans_changed,
    )
    win.gsans_box.append(box)
    box, win.gsans_rounding_scale = make_slider_row(
        "Rounding", 0.0, 100.0, 5.0, float(cfg.get("gsans_rounding", 0)),
        lambda v: f"{int(v)}", win._on_gsans_changed,
    )
    win.gsans_box.append(box)
    box, win.gsans_slant_scale = make_slider_row(
        "Slant", 0.0, 20.0, 1.0, float(cfg.get("gsans_slant", 0)),
        lambda v: f"{int(v)}°", win._on_gsans_changed,
    )
    win.gsans_box.append(box)

    reset_btn = Gtk.Button(label="Reset Google Sans")
    reset_btn.add_css_class("flat")
    reset_btn.set_halign(Gtk.Align.CENTER)
    reset_btn.set_margin_top(4)
    reset_btn.connect("clicked", lambda _b: win._reset_gsans())
    win.gsans_box.append(reset_btn)
    theme_exp.add_row(win.gsans_box)

    theme_box, win.theme_seg = make_labelled_segmented(
        "Theme",
        [
            ("Default", "Default"),
            ("Material You", "Material You"),
            ("Nothing", "Nothing (beta)"),
        ],
        cfg.get("theme", "Default"),
        win._on_theme_selected,
    )
    theme_exp.add_row(theme_box)
    win.theme_seg.set_option_visible("Nothing", bool(cfg.get("beta_features", False)))

    # ---- Discord server advertisement ----
    discord_card = LinkCard(
        "network-workgroup-symbolic",
        "Discord Server",
        "Long press if you don't have Discord",
        lambda: open_url(discord_card, DISCORD_URL),
        extra_class="discord-card",
    )
    root.append(discord_card)

    # ---- App info and updates ----
    about_card = LinkCard(
        "help-about-symbolic",
        "App info and updates",
        f"Version {APP_VERSION} — GitHub, changelog, license and updates",
        lambda: show_about_dialog(win),
    )
    root.append(about_card)

    # ---- Discovery ----
    group4 = Adw.PreferencesGroup()
    root.append(group4)
    disc_exp = Adw.ExpanderRow()
    disc_exp.set_title("Discovery")
    disc_exp.set_subtitle("Name and model shown to the phone")
    disc_exp.add_prefix(Gtk.Image.new_from_icon_name("network-wireless-symbolic"))
    group4.add(disc_exp)

    win.device_name_row = make_entry("Device name", str(cfg["device_name"]))
    win.device_name_row.connect("notify::text", lambda *_: win._schedule_save())
    disc_exp.add_row(win.device_name_row)
    win.model_row = make_entry("Model", str(cfg["model"]))
    win.model_row.connect("notify::text", lambda *_: win._schedule_save())
    disc_exp.add_row(win.model_row)
    win.host_ip_row = make_entry("Host IP", str(cfg["host_ip"]))
    win.host_ip_row.connect("notify::text", lambda *_: win._schedule_save())
    disc_exp.add_row(win.host_ip_row)

    win.add_tab(tab_view, page, "Settings", "emblem-system-symbolic")
    return page
