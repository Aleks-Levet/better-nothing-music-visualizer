"""The Haptics tab: shows the phone's haptic monitor."""

import gi

gi.require_version("Gtk", "4.0")
gi.require_version("Adw", "1")
from gi.repository import Gtk, Adw

from ..widgets import SquigglyMonitor


def build_haptics_tab(win, tab_view):
    page = Adw.NavigationPage(title="Haptics")
    root = win.scrolled_root(page)
    root.append(win.title_label("Haptics"))

    group = Adw.PreferencesGroup()
    root.append(group)
    exp = Adw.ExpanderRow()
    exp.set_title("Haptic Monitor")
    exp.set_subtitle("Live vibration the phone feels from this audio")
    exp.add_prefix(Gtk.Image.new_from_icon_name("utilities-system-monitor-symbolic"))
    exp.set_expanded(True)
    group.add(exp)

    row_box = Gtk.Box(orientation=Gtk.Orientation.HORIZONTAL, spacing=18)
    row_box.set_margin_top(12)
    row_box.set_margin_bottom(12)
    row_box.set_margin_start(14)
    row_box.set_margin_end(14)

    win.haptic_monitor = SquigglyMonitor()
    row_box.append(win.haptic_monitor)

    right = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=8)
    right.set_hexpand(True)
    right.set_valign(Gtk.Align.CENTER)

    win.haptic_amp_label = Gtk.Label(label="Amplitude: 0%", xalign=0)
    win.haptic_amp_label.add_css_class("title-3")
    right.append(win.haptic_amp_label)

    win.haptic_beat_label = Gtk.Label(label="Beat: ", xalign=0)
    right.append(win.haptic_beat_label)

    note = Gtk.Label(
        label=(
            "This mirrors the phone's haptic monitor using the bass energy "
            "of the audio stream."
        ),
        xalign=0,
        wrap=True,
    )
    note.add_css_class("dim-label")
    right.append(note)

    row_box.append(right)
    exp.add_row(row_box)

    win.add_tab(tab_view, page, "Haptics", "preferences-desktop-accessibility-symbolic")
    return page
