"""Shared widgets for the BNMV Linux GUI."""

import math

import cairo
import gi

gi.require_version("Gtk", "4.0")
gi.require_version("Adw", "1")
from gi.repository import Adw, Gtk, Gdk


def make_entry(title, value=""):
    row = Adw.EntryRow(title=title)
    row.set_text(value)
    return row


def make_slider_row(title, minv, maxv, step, value, fmt, on_changed=None):
    """A labeled slider row to place inside an expander card.

    The change callback is only called on user changes, not while building.
    """
    box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=6)
    box.set_margin_top(8)
    box.set_margin_bottom(8)
    box.set_margin_start(12)
    box.set_margin_end(12)

    top = Gtk.Box(orientation=Gtk.Orientation.HORIZONTAL, spacing=8)
    name = Gtk.Label(label=title, xalign=0)
    name.set_hexpand(True)
    value_label = Gtk.Label(xalign=1)
    value_label.set_label(fmt(value))
    top.append(name)
    top.append(value_label)
    box.append(top)

    scale = Gtk.Scale.new_with_range(Gtk.Orientation.HORIZONTAL, minv, maxv, step)
    scale.set_value(value)
    scale.set_draw_value(False)
    scale.set_hexpand(True)

    def _on_change(s):
        value_label.set_label(fmt(s.get_value()))
        if on_changed is not None:
            on_changed(s.get_value())

    scale.connect("value-changed", _on_change)
    box.append(scale)
    return box, scale


def make_labelled_segmented(label_text, options, selected, on_selected=None):
    """A label above a SegmentedControl, usable inside an expander row."""
    box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=6)
    box.set_margin_top(8)
    box.set_margin_bottom(8)
    box.set_margin_start(12)
    box.set_margin_end(12)
    label = Gtk.Label(label=label_text, xalign=0)
    label.add_css_class("heading")
    box.append(label)
    seg = SegmentedControl(options, selected, on_selected)
    box.append(seg)
    return box, seg


class SegmentedControl(Gtk.Box):
    """A row of mutually exclusive toggle buttons (Material-style split button)."""

    def __init__(self, options, selected, on_selected=None):
        super().__init__(orientation=Gtk.Orientation.HORIZONTAL, spacing=0)
        self.add_css_class("linked")
        self.buttons = {}
        self.on_selected = on_selected
        self._updating = False
        for value, label in options:
            btn = Gtk.ToggleButton(label=label)
            btn.set_hexpand(True)
            btn.connect("toggled", self._on_toggled, value)
            self.append(btn)
            self.buttons[value] = btn
        self.set_selected(selected)

    def _on_toggled(self, btn, value):
        if self._updating:
            return
        if btn.get_active():
            self._updating = True
            for v, b in self.buttons.items():
                if v != value and b.get_active():
                    b.set_active(False)
            self._updating = False
            if self.on_selected is not None:
                self.on_selected(value)
        else:
            # Do not allow all options to be unselected.
            if not any(b.get_active() for b in self.buttons.values()):
                self._updating = True
                btn.set_active(True)
                self._updating = False

    def set_selected(self, value):
        self._updating = True
        for v, b in self.buttons.items():
            b.set_active(v == value)
        self._updating = False

    def get_selected(self):
        for v, b in self.buttons.items():
            if b.get_active():
                return v
        return None

    def set_option_visible(self, value, visible):
        btn = self.buttons.get(value)
        if btn is not None:
            btn.set_visible(visible)
            btn.set_sensitive(visible)


class LinkCard(Gtk.Button):
    """A big clickable card, like Android's LinkCard."""

    def __init__(self, icon_name, title, subtitle, on_click, extra_class=None):
        super().__init__()
        self.add_css_class("link-card")
        if extra_class:
            self.add_css_class(extra_class)
        box = Gtk.Box(orientation=Gtk.Orientation.HORIZONTAL, spacing=12)
        box.set_margin_top(12)
        box.set_margin_bottom(12)
        box.set_margin_start(14)
        box.set_margin_end(14)
        self.set_child(box)

        icon = Gtk.Image.new_from_icon_name(icon_name)
        icon.set_pixel_size(24)
        box.append(icon)

        texts = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=2)
        texts.set_hexpand(True)
        t = Gtk.Label(label=title, xalign=0)
        t.add_css_class("heading")
        s = Gtk.Label(label=subtitle, xalign=0)
        s.add_css_class("link-card-subtitle")
        s.set_wrap(True)
        texts.append(t)
        texts.append(s)
        box.append(texts)

        arrow = Gtk.Image.new_from_icon_name("go-next-symbolic")
        box.append(arrow)
        self.title_label = t
        self.subtitle_label = s
        self.connect("clicked", lambda *_: on_click())

    def set_subtitle(self, text):
        self.subtitle_label.set_label(text)


def theme_color(widget, name="accent_color"):
    """Read a named theme color from the widget's style context."""
    try:
        ok, rgba = widget.get_style_context().lookup_color(name)
        if ok:
            return rgba
    except Exception:
        pass
    try:
        return widget.get_color()
    except Exception:
        c = Gdk.RGBA()
        c.parse("#ffffff")
        return c


class CavaVisualizer(Gtk.DrawingArea):
    """A bar visualizer drawn with Cairo, fed by cava raw values.

    Colors follow the system (matugen) theme via the accent color.
    """

    def __init__(self, height=120, transparent=False, flip=False):
        super().__init__()
        self.set_content_width(480)
        self.set_content_height(height)
        self.set_hexpand(True)
        self.set_vexpand(True)
        self.bars = []
        self.transparent = transparent
        self.flip = flip
        self.sensitivity = 1.0
        self.set_draw_func(self._draw)

    def set_bars(self, bars):
        self.bars = bars
        self.queue_draw()

    def _draw(self, area, cr, width, height):
        accent = theme_color(self, "accent_color")
        if not self.transparent:
            cr.set_source_rgba(0.0, 0.0, 0.0, 0.22)
            cr.rectangle(0, 0, width, height)
            cr.fill()

        if not self.bars:
            return

        n = len(self.bars)
        if n == 0:
            return
        bar_w = width / n
        gap = max(1.0, min(3.0, bar_w * 0.2))
        cr.set_source_rgba(accent.red, accent.green, accent.blue, accent.alpha)
        for i, v in enumerate(self.bars):
            val = max(0.0, min(1.0, (v / 100.0) * self.sensitivity))
            h = val * height
            x = i * bar_w
            if self.flip:
                y = 0.0
            else:
                y = height - h
            cr.rectangle(x + gap / 2, y, max(1.0, bar_w - gap), h)
        cr.fill()


class SquigglyMonitor(Gtk.DrawingArea):
    """Animated squiggly line, like Android's Haptic Monitor drawing."""

    def __init__(self):
        super().__init__()
        self.set_content_width(90)
        self.set_content_height(160)
        self.amplitude = 0.0
        self.beat = False
        self.phase = 0.0
        self.set_draw_func(self._draw)
        self.add_tick_callback(self._tick)

    def set_amplitude(self, amp):
        self.amplitude = max(0.0, min(1.0, amp))

    def set_beat(self, beat):
        self.beat = bool(beat)

    def _tick(self, widget, frame_clock):
        self.phase = (self.phase + 0.22) % (2.0 * math.pi)
        self.queue_draw()
        return True

    def _draw(self, area, cr, width, height):
        amp = self.amplitude
        if self.beat:
            cr.set_source_rgb(1.0, 1.0, 1.0)
        else:
            c = theme_color(self, "accent_color")
            cr.set_source_rgba(c.red, c.green, c.blue, c.alpha)

        line_h = height * (1.0 - amp * 0.25)
        y_offset = (height - line_h) / 2.0
        points = 45
        max_w = width * 0.8
        cur_w = max_w * amp
        cr.set_line_width(4.0 + amp * 4.0)
        cr.set_line_cap(cairo.LINE_CAP_ROUND)
        cr.set_line_join(cairo.LINE_JOIN_ROUND)
        for i in range(points + 1):
            progress = i / points
            y = y_offset + progress * line_h
            x = width / 2.0 + math.sin(progress * 4.0 * math.pi + self.phase) * cur_w / 2.0
            if i == 0:
                cr.move_to(x, y)
            else:
                cr.line_to(x, y)
        cr.stroke()
