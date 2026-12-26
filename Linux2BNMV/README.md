# Connecting BNMV to Your Linux PC

This guide walks you through streaming your PC's audio to **Better Nothing
Music Visualizer (BNMV)** on your phone. You can use the command-line streamer,
or try the optional desktop GUI if you'd rather use a window.

## What you need

- A Linux PC with PulseAudio or PipeWire, Python 3, NumPy, and the `pactl` and
  `parec` commands. These commands are usually provided by `pulseaudio-utils`
  or `pipewire-pulse`.
- BNMV on your phone. Keep the phone and PC on the same Wi-Fi network. Guest
  networks sometimes block devices from talking to each other.
- On Android 17 or newer, allow BNMV to use **Local Network** if it asks.

Here are some example package commands:

| Distro | Install command |
|---|---|
| Debian / Ubuntu | `sudo apt install pulseaudio-utils python3-numpy` |
| Arch Linux | `sudo pacman -S python python-numpy pipewire-pulse` (or use `pulseaudio` if that's your audio setup) |
| Fedora | `sudo dnf install pulseaudio-utils python3-numpy` |

The launcher tries to install NumPy with `pip3 install --user` if it is missing.
Some distros block that because of [PEP 668](https://peps.python.org/pep-0668/).
If that happens, install NumPy from your package manager, or set up a virtual
environment yourself and keep it active while running the launcher:

```bash
cd bnmv-linux-cli
python3 -m venv .venv
source .venv/bin/activate
python -m pip install numpy
./run-bnmv-stream.sh
```

If `python3 -m venv` is missing on Debian or Ubuntu, install `python3-venv`.

## Step 1: Start the command-line streamer

The two CLI scripts are in `bnmv-linux-cli/` and need to stay together. From
this directory, run:

```bash
cd bnmv-linux-cli
chmod +x run-bnmv-stream.sh
./run-bnmv-stream.sh
```

The streamer uses the monitor for your default audio output. It prints the
capture source and your PC's LAN IP, then waits for BNMV to connect. Once
connected, it keeps sending audio and shows connection status in the terminal.

If you want to use a different audio source or adjust the gain, you can pass
options like these:

```bash
./run-bnmv-stream.sh --source <source-name>
./run-bnmv-stream.sh --gain 3.0
```

For the full list of options, run `python3 bnmv_stream.py --help` from the CLI
directory.

## Optional: Use the desktop GUI

The GTK desktop GUI is in `bnmv-linux-gui/`. It needs GTK4, libadwaita,
PyGObject, and the same audio dependencies. `cava` is optional and adds some of
the live visualizer features.

Install the GTK packages for your distro, then start the GUI like this:

```bash
cd bnmv-linux-gui
./run-gui.sh
```

You can also run `python3 gui.py`. For more on the GUI and its dependencies,
see [the GUI guide](bnmv-linux-gui/README.md).

## Step 2: Connect from BNMV

Open BNMV and choose **Another device or app…** as the audio source. Pick your
PC from the **Connect to Device** list. The streamer uses BNMV's Wi-Fi discovery
to show up there automatically.

If the PC does not appear, check that both devices are on the same network and
that your firewall allows the traffic in Step 3. The host list does not have a
manual IP-entry field. If you're connecting through an automation or another
integration, BNMV also accepts the
`com.better.nothing.music.vizualizer.ACTION_CONNECT_UDP` broadcast with the
PC's IP as `ip` and `8888` as `port`.

## Step 3: Check your firewall

The PC listens for discovery and connection packets on UDP port `8888`, and
latency checks on UDP port `8890`. If your firewall blocks local network
traffic, allow those two incoming ports.

**ufw:**

```bash
sudo ufw allow 8888/udp
sudo ufw allow 8890/udp
```

**firewalld:**

```bash
sudo firewall-cmd --add-port=8888/udp --add-port=8890/udp --permanent
sudo firewall-cmd --reload
```

The audio is sent from the PC to the phone on UDP `8889`. UDP `8891` is used
as a reply destination on the phone, so neither port needs to be opened for
incoming traffic on the PC.

## Troubleshooting

**BNMV can't find the PC**
- Make sure the phone and PC are on the same Wi-Fi, not a guest network that
  blocks devices from seeing each other.
- Check that the firewall allows UDP `8888` and `8890`.
- If the PC's IP changed, start discovery again in BNMV. For an integration,
  update it with the current IP printed by the streamer.

**BNMV connects, but the visualizer does not move**
- Make sure audio is playing through the PC's default output. If you use a
  different output, select its monitor with `--source <source-name>` or choose
  it in the GUI.
- Check that the PC isn't muted and that the selected source is available.

**The audio is too quiet or too loud**
- Automatic gain is on by default. Give it a few seconds to adjust, or change
  the manual gain with `--gain 3.0` (or use the GUI controls).

That's it. Leave the streamer running while you want your phone's visualizer
synced to your PC's audio.
