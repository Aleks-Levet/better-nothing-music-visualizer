# BNMV Linux - Desktop GUI

GTK4 + libadwaita desktop companion for the BNMV Linux audio streamer
(`bnmv_stream.py`). It wraps the streamer in a window with bottom tabs, like
the Android app.

The app code is in the `bnmv_gui/` package. `gui.py` is a small launcher.

## Requirements

- Python 3
- `python3-gi`, `gir1.2-gtk-4.0`, `gir1.2-adw-1` (GTK4 + libadwaita)
- `pulseaudio-utils` (provides `pactl` and `parec`)
- `numpy` (used by `bnmv_stream.py`)
- **Optional: `cava`** - drives the live visualizer bars, the window overlay
  and the haptics monitor

On Debian or Ubuntu, install the required packages with:

```bash
sudo apt update
sudo apt install python3-gi gir1.2-gtk-4.0 gir1.2-adw-1 pulseaudio-utils python3-numpy
```

Install `cava` separately if you want the optional live visualizer features:

```bash
sudo apt install cava
```

The launcher uses `python3` from your `PATH`. If you use a virtual environment,
make sure its Python can access the system PyGObject and GTK typelibs; otherwise
run the GUI with your distribution's system Python.

## Run

```bash
python3 gui.py
```

or:

```bash
./run-gui.sh
```

The streamer script can also run alone with `./run-bnmv-stream.sh`.

## Tabs

Tabs sit in a bottom bar, like the Android app. They cannot be closed.

- **BNMV** - audio capture and streaming. Choose the source (auto-detected
  PulseAudio monitor by default), then adjust the same audio settings as the
  Android app: gain, FPS, autogain, samplerate, FFT size, chunk frames, dB
  range and AGC values. Start and stop the stream here. Streamer output
  appears in the log.
- **Haptics** - a haptic monitor with a moving line. It follows the bass
  energy from cava, because the phone does not send haptic data back to the PC.
- **Overlays** - a visualizer overlay drawn over the edges of this window.
  You can turn it on, show the top edge and/or bottom edge, and set height,
  opacity, sensitivity and bar count. A separate visualizer window can also be
  opened here.
- **Settings** - streaming stats, theme and font, discovery fields (device
  name, model, host IP), Discord server card, and app info (GitHub,
  changelog, license, update check).

## Theme and fonts

By default the app follows your system theme (for example, matugen colors).
In Settings you can pick:

- **Default** - system theme
- **Material You** - system accent colors
- **Nothing (beta)** - black background, Nothing Red accent. It only shows
  when **Beta features** is on in Settings.

Font options are the bundled NDot, NType and Google Sans Flex fonts (in
`fonts/`). Google Sans Flex has sliders for weight, width, rounding and slant.

## Stream statistics

The Settings tab shows live stream stats: session time, frame rate, data
sent, and connected devices found in the streamer log.

## Settings file

Settings are saved to `~/.config/bnmv-linux-gui/config.json`.

## App info and updates

App name, version and links are constants at the top of `bnmv_gui/config.py`.
The dialogs are in `bnmv_gui/dialogs.py`.

## Project layout

```
gui.py                  launcher
bnmv_gui/
  app.py                main window, tabs, stream and overlay logic
  config.py             constants and saved settings
  theme.py              fonts and CSS (Default / Material You / Nothing)
  widgets.py            sliders, segmented controls, link cards, visualizer
  workers.py            streamer and cava background threads
  overlay.py            visualizer overlay on the app window edges
  dialogs.py            stats, about, license and update check
  tabs/
    audio_tab.py        BNMV tab
    haptics_tab.py      Haptics tab
    overlays_tab.py     Overlays tab
    settings_tab.py     Settings tab
fonts/                  bundled fonts
bnmv_stream.py          audio streamer script
```

## AppImage (future)

AppImage packaging is planned. For now, run the app directly with Python.
