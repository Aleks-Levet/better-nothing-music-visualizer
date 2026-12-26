#!/usr/bin/env bash
cd "$(dirname "$0")" || exit 1

if ! python3 -c 'import gi; gi.require_version("Gtk", "4.0"); gi.require_version("Adw", "1"); from gi.repository import Gtk, Adw' >/dev/null 2>&1; then
	echo "GTK 4 / libadwaita Python bindings are not available to $(command -v python3)." >&2
	echo "On Debian or Ubuntu, install them with:" >&2
	echo "  sudo apt install python3-gi gir1.2-gtk-4.0 gir1.2-adw-1" >&2
	echo "If using a virtual environment, run with a Python that can access these system packages." >&2
	exit 1
fi

exec python3 gui.py "$@"