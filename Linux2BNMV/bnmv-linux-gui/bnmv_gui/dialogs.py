"""Secondary windows and dialogs: streaming stats, about, license, updates."""

import json
import threading
import urllib.request

import gi

gi.require_version("Gtk", "4.0")
gi.require_version("Adw", "1")
from gi.repository import Gtk, Adw, GLib

from .config import (
    APP_NAME,
    APP_VERSION,
    CHANGELOG_URL,
    DISCORD_URL,
    LICENSE_PAGE_URL,
    LICENSE_RAW_URL,
    REPO_URL,
    UPDATES_API_URL,
)
from .widgets import LinkCard

PERMISSIONS_TEXT = (
    "BNMV Linux uses the following access for its features.\n\n"
    "- Audio capture (PulseAudio / PipeWire): reads the audio monitor source in "
    "real time for the visualizer stream. No audio is recorded to disk.\n\n"
    "- Local network (UDP 8888-8891): listens for BNMV phones, replies to "
    "discovery and latency checks, and streams visualization frames to connected "
    "devices on your Wi-Fi.\n\n"
    "The GUI only starts the streamer when you press Start Stream."
)

CREDITS_TEXT = (
    "I am not the only one who contributed to making this amazing project, "
    "check the github page for full credits! This took years to make!"
)


def open_url(widget, url):
    try:
        launcher = Gtk.UriLauncher.new(url)
        launcher.launch(widget.get_root() or widget, None, None)
    except Exception:
        pass


# --------------------------------------------------------------- streaming stats
def show_stats_window(win):
    if getattr(win, "stats_window", None) is not None:
        win.stats_window.present()
        return

    window = Adw.Window(application=win.get_application())
    window.set_title("Streaming stats")
    window.set_default_size(420, 520)
    window.set_transient_for(win)

    toolbar = Adw.ToolbarView()
    header = Adw.HeaderBar()
    toolbar.add_top_bar(header)
    scrolled = Gtk.ScrolledWindow()
    scrolled.set_policy(Gtk.PolicyType.NEVER, Gtk.PolicyType.AUTOMATIC)
    box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=16)
    box.set_margin_top(16)
    box.set_margin_bottom(16)
    box.set_margin_start(16)
    box.set_margin_end(16)
    scrolled.set_child(box)
    toolbar.set_content(scrolled)
    window.set_content(toolbar)

    title = Gtk.Label(label="Streaming stats", xalign=0)
    title.add_css_class("title-1")
    box.append(title)

    group = Adw.PreferencesGroup()
    box.append(group)
    rows = {}
    for key, label in [
        ("status", "Status"),
        ("session", "Session time"),
        ("devices", "Connected devices"),
        ("frames", "Frames sent (estimated)"),
        ("data", "Data sent (estimated)"),
        ("fps", "Frame rate"),
        ("gain", "Gain"),
        ("source", "Audio source"),
        ("ports", "Listen / send ports"),
    ]:
        row = Adw.ActionRow(title=label, subtitle="-")
        row.set_activatable(False)
        group.add(row)
        rows[key] = row

    def refresh():
        try:
            stats = win.collect_stats()
            for key, row in rows.items():
                if key in stats:
                    row.set_subtitle(stats[key])
        except Exception:
            pass
        return True

    refresh()
    timer_id = GLib.timeout_add(1000, refresh)
    win.stats_window = window
    win._stats_timer = timer_id

    def _on_close(_w):
        win.stats_window = None
        try:
            GLib.source_remove(win._stats_timer)
        except Exception:
            pass
        win._stats_timer = None
        return False

    window.connect("close-request", _on_close)
    window.present()


# ------------------------------------------------------------------- about dialog
def show_about_dialog(win):
    dialog = Adw.Dialog()
    dialog.set_title("App info and updates")
    dialog.set_content_width(480)
    dialog.set_content_height(640)

    toolbar = Adw.ToolbarView()
    header = Adw.HeaderBar()
    toolbar.add_top_bar(header)

    scrolled = Gtk.ScrolledWindow()
    scrolled.set_policy(Gtk.PolicyType.NEVER, Gtk.PolicyType.AUTOMATIC)
    box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=16)
    box.set_margin_top(16)
    box.set_margin_bottom(16)
    box.set_margin_start(16)
    box.set_margin_end(16)
    scrolled.set_child(box)
    toolbar.set_content(scrolled)
    dialog.set_child(toolbar)

    # Intro card
    intro_group = Adw.PreferencesGroup()
    box.append(intro_group)
    intro_row = Adw.ActionRow(
        title=APP_NAME,
        subtitle=f"Version {APP_VERSION}",
    )
    intro_row.set_activatable(False)
    intro_row.add_prefix(Gtk.Image.new_from_icon_name("audio-x-generic-symbolic"))
    intro_group.add(intro_row)
    desc_row = Adw.ActionRow(
        title="Stream this PC's audio to BNMV on your phone over Wi-Fi."
    )
    desc_row.set_activatable(False)
    intro_group.add(desc_row)

    # Links
    repo = LinkCard(
        "text-x-generic-symbolic",
        "GitHub Repository",
        "View source and contributions",
        lambda: open_url(box, REPO_URL),
    )
    box.append(repo)
    changelog = LinkCard(
        "text-x-generic-symbolic",
        "Changelog",
        "Read the latest changes",
        lambda: open_url(box, CHANGELOG_URL),
    )
    box.append(changelog)
    license_card = LinkCard(
        "dialog-information-symbolic",
        "License Agreement",
        "Read the software license",
        lambda: show_license_dialog(win),
    )
    box.append(license_card)

    update_state = {"url": None, "tag": None}
    update_card = LinkCard(
        "view-refresh-symbolic",
        "Software Update",
        "Check for software updates",
        lambda: _on_update_clicked(win, update_state, update_card),
    )
    box.append(update_card)

    discord = LinkCard(
        "network-workgroup-symbolic",
        "Discord Server",
        "Long press if you don't have Discord",
        lambda: open_url(box, DISCORD_URL),
        extra_class="discord-card",
    )
    box.append(discord)

    # Permissions card
    perm_group = Adw.PreferencesGroup(title="Permissions and special access")
    perm_label = Gtk.Label(label=PERMISSIONS_TEXT, xalign=0, wrap=True, selectable=True)
    perm_label.set_margin_top(10)
    perm_label.set_margin_bottom(10)
    perm_label.set_margin_start(12)
    perm_label.set_margin_end(12)
    perm_label.add_css_class("dim-label")
    perm_group.add(perm_label)
    box.append(perm_group)

    # Credits
    credits_head = Gtk.Label(label="Linux app made by NoName0174", xalign=0)
    credits_head.add_css_class("title-4")
    box.append(credits_head)
    credits = Gtk.Label(label=CREDITS_TEXT, xalign=0, wrap=True)
    credits.add_css_class("dim-label")
    box.append(credits)

    dialog.present(win)


def _on_update_clicked(win, state, card):
    if state.get("url"):
        open_url(card, state["url"])
        return
    card.set_subtitle("Checking for updates…")

    def _worker():
        result = {"ok": False, "tag": None, "url": None, "error": None}
        try:
            req = urllib.request.Request(
                UPDATES_API_URL,
                headers={
                    "Accept": "application/vnd.github+json",
                    "User-Agent": "BNMV-Linux-GUI",
                },
            )
            with urllib.request.urlopen(req, timeout=6) as resp:
                data = json.loads(resp.read().decode("utf-8", errors="ignore"))
            tag = str(data.get("tag_name") or "")
            url = str(data.get("html_url") or "")
            result["ok"] = True
            result["tag"] = tag
            result["url"] = url
        except Exception as exc:
            result["error"] = str(exc)

        def _finish():
            if not result["ok"]:
                card.set_subtitle(f"Error: {result['error']}")
                return False
            tag = result["tag"].lstrip("vV")
            if tag and tag != APP_VERSION:
                state["url"] = result["url"]
                state["tag"] = result["tag"]
                card.set_subtitle(f"Update available: {result['tag']}")
            else:
                card.set_subtitle("Latest version installed")
            return False

        GLib.idle_add(_finish)

    threading.Thread(target=_worker, daemon=True).start()


# ----------------------------------------------------------------- license dialog
def show_license_dialog(win):
    dialog = Adw.Dialog()
    dialog.set_title("License")
    dialog.set_content_width(480)
    dialog.set_content_height(560)

    toolbar = Adw.ToolbarView()
    header = Adw.HeaderBar()
    toolbar.add_top_bar(header)

    box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=8)
    box.set_margin_top(12)
    box.set_margin_bottom(12)
    box.set_margin_start(12)
    box.set_margin_end(12)

    scrolled = Gtk.ScrolledWindow()
    scrolled.set_policy(Gtk.PolicyType.NEVER, Gtk.PolicyType.AUTOMATIC)
    scrolled.set_vexpand(True)
    view = Gtk.TextView()
    view.set_editable(False)
    view.set_cursor_visible(False)
    view.set_wrap_mode(Gtk.WrapMode.WORD_CHAR)
    view.set_left_margin(10)
    view.set_right_margin(10)
    view.set_top_margin(10)
    view.set_bottom_margin(10)
    view.get_buffer().set_text("Loading license…")
    scrolled.set_child(view)
    box.append(scrolled)

    link = Gtk.LinkButton(uri=LICENSE_PAGE_URL, label="Open license on GitHub")
    link.set_halign(Gtk.Align.CENTER)
    box.append(link)

    toolbar.set_content(box)
    dialog.set_child(toolbar)

    def _worker():
        text = None
        try:
            req = urllib.request.Request(
                LICENSE_RAW_URL, headers={"User-Agent": "BNMV-Linux-GUI"}
            )
            with urllib.request.urlopen(req, timeout=8) as resp:
                text = resp.read().decode("utf-8", errors="ignore")
        except Exception as exc:
            text = f"Failed to load current license.\n\n{exc}"

        def _finish():
            view.get_buffer().set_text(text)
            return False

        GLib.idle_add(_finish)

    threading.Thread(target=_worker, daemon=True).start()
    dialog.present(win)
