"""The Overlays tab: visualizer overlay on the app window edges."""

import gi

gi.require_version("Gtk", "4.0")
gi.require_version("Adw", "1")
from gi.repository import Gtk, Adw

from ..widgets import make_slider_row


def build_overlays_tab(win, tab_view):
    page = Adw.NavigationPage(title="Overlays")
    root = win.scrolled_root(page)
    root.append(win.title_label("Overlays"))

    cfg = win.cfg

    group = Adw.PreferencesGroup()
    root.append(group)

    sw = Adw.SwitchRow()
    sw.set_title("Overlay")
    sw.set_subtitle("Visualizer bars over the edges of this window")
    win.overlay_switch = sw
    sw.set_active(bool(cfg.get("overlay_enabled", False)))
    sw.connect("notify::active", lambda s, _p: win._on_overlay_toggle(s))
    group.add(sw)

    top_exp = Adw.ExpanderRow()
    top_exp.set_title("Top edge")
    top_exp.add_prefix(Gtk.Image.new_from_icon_name("go-up-symbolic"))
    win.overlay_top_switch = Gtk.Switch(valign=Gtk.Align.CENTER)
    win.overlay_top_switch.set_active(bool(cfg.get("overlay_top_enabled", True)))
    win.overlay_top_switch.connect(
        "notify::active",
        lambda s, _p: win._on_overlay_setting("overlay_top_enabled", bool(s.get_active())),
    )
    top_exp.add_suffix(win.overlay_top_switch)
    group.add(top_exp)

    bottom_exp = Adw.ExpanderRow()
    bottom_exp.set_title("Bottom edge")
    bottom_exp.add_prefix(Gtk.Image.new_from_icon_name("go-down-symbolic"))
    win.overlay_bottom_switch = Gtk.Switch(valign=Gtk.Align.CENTER)
    win.overlay_bottom_switch.set_active(bool(cfg.get("overlay_bottom_enabled", True)))
    win.overlay_bottom_switch.connect(
        "notify::active",
        lambda s, _p: win._on_overlay_setting("overlay_bottom_enabled", bool(s.get_active())),
    )
    bottom_exp.add_suffix(win.overlay_bottom_switch)
    group.add(bottom_exp)

    box, win.overlay_height_scale = make_slider_row(
        "Height", 8.0, 160.0, 4.0, float(cfg.get("overlay_height", 48)),
        lambda v: f"{int(v)} px",
        lambda v: win._on_overlay_setting("overlay_height", int(v)),
    )
    group.add(box)

    box, win.overlay_opacity_scale = make_slider_row(
        "Opacity", 10.0, 100.0, 5.0, float(cfg.get("overlay_opacity", 80)),
        lambda v: f"{int(v)}%",
        lambda v: win._on_overlay_setting("overlay_opacity", int(v)),
    )
    group.add(box)

    box, win.overlay_sensitivity_scale = make_slider_row(
        "Sensitivity", 0.5, 2.0, 0.1, float(cfg.get("overlay_sensitivity", 1.0)),
        lambda v: f"{v:.1f}",
        lambda v: win._on_overlay_setting("overlay_sensitivity", round(v, 2)),
    )
    group.add(box)

    # Cava bars slider (shared with the visualizer preview)
    box, win.vis_bars_scale = make_slider_row(
        "Bars", 8.0, 96.0, 8.0, float(cfg.get("vis_bars", 48)),
        lambda v: f"{int(v)}",
        lambda _v: win._on_vis_bars_changed(),
    )
    group.add(box)

    # Separate visualizer window
    group2 = Adw.PreferencesGroup()
    root.append(group2)
    open_row = Adw.ActionRow(
        title="Open visualizer window",
        subtitle="Show the bars in a separate window",
    )
    open_row.set_activatable(True)
    open_row.add_suffix(Gtk.Image.new_from_icon_name("adw-external-link-symbolic"))
    open_row.connect("activated", lambda _r: win._open_visualizer_window())
    group2.add(open_row)

    win.overlays_page = win.add_tab(tab_view, page, "Overlays", "video-display-symbolic")
    return page
