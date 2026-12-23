#!/usr/bin/env python3
"""
bnmv_stream.py

Streams this PC's currently-playing audio to Better Nothing Music Visualizer
(BNMV) on a phone, using BNMV's "External Audio Data (UDP)" protocol.

Flow (per BNMV's docs):
  1. BNMV discovers this PC through multicast, Wi-Fi broadcast, or a subnet
     scan. An ACTION_CONNECT_UDP intent with the PC IP and listen port can
     also be used for a manual connection.
  2. BNMV then sends a UDP handshake packet containing the literal bytes
     "BNMV_DISCOVER" to that ip:port.
  3. This script is what's listening on that port. When it sees a
     handshake, it adds the sender's IP to its set of connected devices and
     streams FFT frames to it on UDP port 8889, ~60 times/sec.

Any number of devices can be connected at once -- each one that sends a
handshake gets added to the target list and receives the same audio-reactive
stream. Since BNMV only sends the handshake once, at connection time (not
periodically), devices are never automatically dropped -- once connected,
a device stays in the target list until this script is restarted.

Audio is captured continuously via PulseAudio's `parec`, reading raw mono
float32 samples from the default sink's monitor (i.e. "what's playing"),
regardless of whether a handshake has arrived yet -- so streaming can start
the instant a phone connects.

Only external dependency: numpy. Audio capture uses the `parec` binary
(part of pulseaudio-utils / pipewire-pulse), not a Python audio library.
"""

import argparse
import os
import socket
import struct
import subprocess
import sys
import threading
import time

import numpy as np

DISCOVER_MAGIC = b"BNMV_DISCOVER"
DISCOVERY_GROUP = "224.0.0.167"
NUM_BINS = 512
PACKET_BYTES = 768  # (512 / 2) * 3
LOW_FREQ = 30.0
HIGH_FREQ = 16000.0
PROTOCOL_VERSION = "6.0.made.by.aleks.levet"
HOST_REPLY_PORT = 8891
PING_PORT = 8890


def _enable_terminal_colors() -> bool:
    if not sys.stdout.isatty() or "NO_COLOR" in os.environ or os.environ.get("TERM") == "dumb":
        return False
    if os.name != "nt":
        return True
    try:
        import ctypes

        kernel32 = ctypes.windll.kernel32
        handle = kernel32.GetStdHandle(-11)
        mode = ctypes.c_uint()
        return bool(
            kernel32.GetConsoleMode(handle, ctypes.byref(mode))
            and kernel32.SetConsoleMode(handle, mode.value | 0x0004)
        )
    except (AttributeError, OSError):
        return False


_USE_COLORS = _enable_terminal_colors()


def _paint(text: str, code: str) -> str:
    return f"\033[{code}m{text}\033[0m" if _USE_COLORS else text


def _status(kind: str, message: str, *, error: bool = False) -> None:
    labels = {"info": ("INFO", "36"), "success": (" OK ", "32"), "warning": ("WARN", "33"), "error": ("ERR ", "31")}
    label, color = labels[kind]
    stream = sys.stderr if error else sys.stdout
    print(f"{_paint(f'[{label}]', color)} {message}", file=stream, flush=True)


def _print_panel(title: str, rows: list[tuple[str, str]]) -> None:
    width = max(42, max(len(f"{label:<14} {value}") for label, value in rows))
    print(_paint("+" + "-" * (width + 2) + "+", "36"))
    print(f"{_paint('|', '36')} {_paint(title.center(width), '1;36')} {_paint('|', '36')}")
    print(_paint("+" + "-" * (width + 2) + "+", "36"))
    for label, value in rows:
        line = f"{label:<14} {value}"
        print(f"{_paint('|', '36')} {line:<{width}} {_paint('|', '36')}")
    print(_paint("+" + "-" * (width + 2) + "+", "36"))


def get_local_ip() -> str:
    """Best-effort local LAN IP, used only for the optional BNMV_HOST reply."""
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(("1.1.1.1", 80))
        ip = s.getsockname()[0]
    except OSError:
        ip = "127.0.0.1"
    finally:
        s.close()
    return ip


def join_discovery_multicast(sock: socket.socket) -> None:
    """Join BNMV's discovery group so the streamer is visible in app discovery."""
    try:
        membership = socket.inet_aton(DISCOVERY_GROUP) + socket.inet_aton("0.0.0.0")
        sock.setsockopt(socket.IPPROTO_IP, socket.IP_ADD_MEMBERSHIP, membership)
        sock.setsockopt(socket.IPPROTO_IP, socket.IP_MULTICAST_TTL, 1)
    except OSError as exc:
        _status("warning", f"Could not join discovery multicast group: {exc}", error=True)


def build_bin_mapping(fft_size: int, samplerate: int) -> np.ndarray:
    """
    Precompute, for each of the 512 log-spaced output bins, the index into
    the rfft output array whose frequency is closest to that bin's center
    frequency:
        fCenter(i) = 30 * (16000/30) ^ ((i + 0.5) / 512)
    """
    i = np.arange(NUM_BINS)
    f_center = LOW_FREQ * (HIGH_FREQ / LOW_FREQ) ** ((i + 0.5) / NUM_BINS)

    rfft_freqs = np.fft.rfftfreq(fft_size, d=1.0 / samplerate)

    # nearest-neighbor lookup for each target frequency
    idx = np.searchsorted(rfft_freqs, f_center)
    idx = np.clip(idx, 1, len(rfft_freqs) - 1)
    left = rfft_freqs[idx - 1]
    right = rfft_freqs[idx]
    choose_left = (f_center - left) < (right - f_center)
    idx = np.where(choose_left, idx - 1, idx)
    return idx.astype(np.int64)


def pack_frame(vals: np.ndarray) -> bytes:
    """
    Pack 512 12-bit magnitudes (0-4095) into a 768-byte buffer per BNMV spec:
      Byte0 = v1 & 0xFF
      Byte1 = ((v1>>8)&0x0F) | ((v2<<4)&0xF0)
      Byte2 = (v2>>4)&0xFF
    """
    v = vals.astype(np.uint16)
    v1 = v[0::2]
    v2 = v[1::2]

    out = np.empty(PACKET_BYTES, dtype=np.uint8)
    out[0::3] = (v1 & 0xFF).astype(np.uint8)
    out[1::3] = (((v1 >> 8) & 0x0F) | ((v2 << 4) & 0xF0)).astype(np.uint8)
    out[2::3] = ((v2 >> 4) & 0xFF).astype(np.uint8)
    return out.tobytes()


class AudioCapture:
    """Continuously captures mono float32 samples from a PulseAudio source
    (typically a sink monitor, i.e. "what's playing") via `parec`, keeping a
    rolling window of the most recent `fft_size` samples."""

    def __init__(self, source: str, samplerate: int, fft_size: int, chunk_frames: int = 256):
        self.source = source
        self.samplerate = samplerate
        self.fft_size = fft_size
        self.chunk_frames = chunk_frames
        self.ring = np.zeros(fft_size, dtype=np.float32)
        self.lock = threading.Lock()
        self.proc = None
        self._stop = threading.Event()

    def start(self):
        cmd = [
            "parec",
            f"--device={self.source}",
            "--format=float32le",
            f"--rate={self.samplerate}",
            "--channels=1",
            "--latency-msec=20",
            "--raw",
        ]
        try:
            self.proc = subprocess.Popen(cmd, stdout=subprocess.PIPE, bufsize=0)
        except FileNotFoundError:
            _status("error", "'parec' not found. Install pulseaudio-utils (or pipewire-pulse).", error=True)
            sys.exit(1)

        t = threading.Thread(target=self._read_loop, daemon=True)
        t.start()

    def _read_loop(self):
        bytes_per_chunk = self.chunk_frames * 4  # float32 = 4 bytes
        buf = b""
        stdout = self.proc.stdout
        while not self._stop.is_set():
            data = stdout.read(bytes_per_chunk - len(buf))
            if not data:
                if self.proc.poll() is not None:
                    _status("warning", "'parec' exited unexpectedly.", error=True)
                    time.sleep(0.5)
                continue
            buf += data
            if len(buf) < bytes_per_chunk:
                continue
            samples = np.frombuffer(buf, dtype=np.float32)
            buf = b""
            n = len(samples)
            with self.lock:
                if n >= self.fft_size:
                    self.ring[:] = samples[-self.fft_size:]
                else:
                    self.ring = np.roll(self.ring, -n)
                    self.ring[-n:] = samples

    def snapshot(self) -> np.ndarray:
        with self.lock:
            return self.ring.copy()

    def stop(self):
        self._stop.set()
        if self.proc:
            self.proc.terminate()


class BNMVStreamer:
    def __init__(self, args):
        self.args = args
        self.capture = AudioCapture(args.source, args.samplerate, args.fft_size, args.chunk_frames)
        self.bin_idx = build_bin_mapping(args.fft_size, args.samplerate)
        self.window = np.hanning(args.fft_size).astype(np.float32)
        i = np.arange(NUM_BINS)
        f_low = 30.0 * (16000.0 / 30.0) ** (i / NUM_BINS)
        f_high = 30.0 * (16000.0 / 30.0) ** ((i + 1) / NUM_BINS)
        self.log_bin_centers = ((f_low + f_high) / 2.0).astype(np.float32)
        self.running_max = np.array([0.01, 0.01, 0.01], dtype=np.float64)
        self.band_gain = np.array([1.0, 1.0, 1.0], dtype=np.float64)

        self.send_sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.send_sock.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
        self.listen_sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.listen_sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        self.listen_sock.bind(("0.0.0.0", args.listen_port))
        join_discovery_multicast(self.listen_sock)

        self.ping_sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.ping_sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        self.ping_sock.bind(("0.0.0.0", PING_PORT))

        self.host_ip = args.host_ip or get_local_ip()

        # Connected devices: a set of IPs that have sent a handshake.
        # Unlimited devices can be connected at once. BNMV only sends the
        # handshake once at connection time, so there's no "last seen" to
        # expire on -- devices stay connected until this script restarts.
        self.targets = set()
        self.target_last_seen = {}
        self.targets_lock = threading.Lock()
        self.client_timeout = 7.0
        self._stop = threading.Event()

    # ---- connected-device tracking --------------------------------------------
    def add_target(self, ip: str) -> bool:
        """Add or refresh `ip` in the connected-device set. Returns True if it's a
        newly seen device (not already connected)."""
        now = time.time()
        with self.targets_lock:
            is_new = ip not in self.targets
            self.targets.add(ip)
            self.target_last_seen[ip] = now
        return is_new

    # ---- discovery listener -------------------------------------------------
    def listen_loop(self):
        _status("info", f"Waiting for BNMV connection on UDP port {self.args.listen_port}...")
        while not self._stop.is_set():
            try:
                data, addr = self.listen_sock.recvfrom(2048)
            except OSError:
                break
            if data.startswith(DISCOVER_MAGIC):
                is_new = self.add_target(addr[0])
                if is_new:
                    with self.targets_lock:
                        count = len(self.targets)
                    _status("success", f"Connected to {addr[0]} - streaming to UDP {self.args.send_port} ({count} device(s))")
                else:
                    with self.targets_lock:
                        self.target_last_seen[addr[0]] = time.time()
                # Optional LAN host-discovery reply. Harmless (and ignorable
                # by BNMV) even for the explicit ACTION_CONNECT_UDP flow,
                # which doesn't require it.
                self.send_host_reply(addr[0], addr[1])

    def send_host_reply(self, ip: str, source_port: int):
        msg = (
            f"BNMV_HOST;{self.args.device_name};{self.args.model};"
            f"{self.host_ip};{self.args.send_port};{PROTOCOL_VERSION}"
        )
        payload = msg.encode("utf-8")
        try:
            self.send_sock.sendto(payload, (ip, HOST_REPLY_PORT))
            if source_port not in (HOST_REPLY_PORT,):
                self.send_sock.sendto(payload, (ip, source_port))
            self.send_sock.sendto(payload, (DISCOVERY_GROUP, HOST_REPLY_PORT))
            self.send_sock.sendto(payload, ("255.255.255.255", HOST_REPLY_PORT))
        except OSError as exc:
            _status("warning", f"Host discovery reply failed: {exc}", error=True)

    # ---- latency ping/pong ----------------------------------------------------
    def ping_loop(self):
        _status("info", f"Latency checks listening on UDP port {PING_PORT}.")
        while not self._stop.is_set():
            try:
                data, addr = self.ping_sock.recvfrom(1024)
            except OSError:
                break
            try:
                text = data.decode("utf-8", errors="ignore")
            except Exception:
                continue
            if text.startswith("BNMV_PING;"):
                ip = addr[0]
                with self.targets_lock:
                    if ip in self.targets:
                        self.target_last_seen[ip] = time.time()
                timestamp = text.split(";", 1)[1]
                reply = f"BNMV_PONG;{timestamp}"
                try:
                    # Reply to the exact source ip AND source port of the probe.
                    self.ping_sock.sendto(reply.encode("utf-8"), addr)
                except OSError:
                    pass

    def cleanup_loop(self):
        while not self._stop.is_set():
            time.sleep(2.0)
            now = time.time()
            with self.targets_lock:
                timed_out = [
                    ip for ip, last_seen in self.target_last_seen.items()
                    if now - last_seen > self.client_timeout
                ]
                if timed_out:
                    for ip in timed_out:
                        self.targets.discard(ip)
                        del self.target_last_seen[ip]
                        _status("warning", f"Device {ip} disconnected (timeout).")

    # ---- Android-compatible three-band auto-gain ---------------------------
    def update_autogain(self, mags: np.ndarray, freqs: np.ndarray) -> np.ndarray:
        if not self.args.autogain:
            self.band_gain[:] = 1.0
            return self.band_gain

        band_max = np.zeros(3, dtype=np.float64)
        band_max[0] = np.max(mags[(freqs < 250.0)]) if np.any(freqs < 250.0) else 0.0
        mids = (freqs >= 250.0) & (freqs < 4000.0)
        band_max[1] = np.max(mags[mids]) if np.any(mids) else 0.0
        highs = (freqs >= 4000.0) & (freqs <= 16000.0)
        band_max[2] = np.max(mags[highs]) if np.any(highs) else 0.0

        decay = np.where(band_max > self.running_max, 0.7, 0.998)
        self.running_max = np.maximum(self.running_max * decay, band_max)
        effective_max = np.maximum(self.running_max, 0.001)
        desired_gain = np.clip(0.6 / effective_max, 0.7, 1.4)

        # Match Android's INTERNAL/ROOT gain smoothing: 0.15 attack and
        # 0.02 decay, with an additional 0.1 multiplier for internal sources.
        smoothing = np.where(desired_gain < self.band_gain, 0.15 * 0.1, 0.02 * 0.1)
        self.band_gain = (
            self.band_gain * (1.0 - smoothing)
            + desired_gain * smoothing
        )
        return self.band_gain

    # ---- FFT -> packet computation -------------------------------------------
    def compute_frame_bytes(self) -> bytes:
        samples = self.capture.snapshot()
        freqs = np.fft.rfftfreq(self.args.fft_size, d=1.0 / self.args.samplerate)
        mags = np.abs(np.fft.rfft(samples * self.window)) / (self.args.fft_size / 2.0)
        mags *= 1.0 + (freqs / 10000.0) * 4.0

        band_gain = self.update_autogain(mags, freqs)

        log_f = np.log10(np.maximum(1.0, self.log_bin_centers))
        p0 = np.log10(86.6)
        p1 = np.log10(1000.0)
        p2 = np.log10(8000.0)
        gains = np.empty(NUM_BINS, dtype=np.float64)
        low = log_f <= p0
        gains[low] = band_gain[0]
        bass_to_mid = (log_f > p0) & (log_f < p1)
        t = (log_f[bass_to_mid] - p0) / (p1 - p0)
        gains[bass_to_mid] = band_gain[0] * (1.0 - t) + band_gain[1] * t
        mid_to_high = (log_f >= p1) & (log_f < p2)
        t = (log_f[mid_to_high] - p1) / (p2 - p1)
        gains[mid_to_high] = band_gain[1] * (1.0 - t) + band_gain[2] * t
        gains[log_f >= p2] = band_gain[2]

        hz_per_bin = self.args.samplerate / self.args.fft_size
        continuous_bins = np.clip(
            self.log_bin_centers / hz_per_bin, 0.0, len(mags) - 1.0
        )
        b0 = np.floor(continuous_bins).astype(np.int64)
        b1 = np.minimum(b0 + 1, len(mags) - 1)
        t = continuous_bins - b0
        log_mags = mags[b0] * (1.0 - t) + mags[b1] * t

        vals = np.round(
            np.clip(log_mags * 4095.0 * gains * self.args.gain, 0.0, 4095.0)
        ).astype(np.uint16)
        return pack_frame(vals)

    # ---- 60fps sender ---------------------------------------------------------
    def send_loop(self):
        period = 1.0 / self.args.fps
        next_t = time.monotonic()
        while not self._stop.is_set():
            with self.targets_lock:
                ips = list(self.targets)
            if ips:
                # Compute the frame once, fan it out to every connected device.
                packet = self.compute_frame_bytes()
                for ip in ips:
                    try:
                        self.send_sock.sendto(packet, (ip, self.args.send_port))
                    except OSError:
                        pass
            next_t += period
            sleep_for = next_t - time.monotonic()
            if sleep_for > 0:
                time.sleep(sleep_for)
            else:
                next_t = time.monotonic()

    def run(self):
        self.capture.start()
        # give parec a moment to spin up
        time.sleep(0.3)
        _print_panel("BNMV  |  LINUX AUDIO STREAMER", [
            ("Capture source", self.args.source),
            ("This PC's IP", self.host_ip),
            ("Listen / send", f"UDP {self.args.listen_port} / {self.args.send_port}"),
            ("Discovery", "Automatic, or connect using the IP and listen port above"),
        ])

        listener = threading.Thread(target=self.listen_loop, daemon=True)
        listener.start()

        pinger = threading.Thread(target=self.ping_loop, daemon=True)
        pinger.start()

        cleaner = threading.Thread(target=self.cleanup_loop, daemon=True)
        cleaner.start()

        try:
            self.send_loop()
        except KeyboardInterrupt:
            pass
        finally:
            self._stop.set()
            self.capture.stop()
            self.listen_sock.close()
            self.ping_sock.close()


def main():
    p = argparse.ArgumentParser(description="Stream this PC's audio to BNMV over UDP.")
    p.add_argument("--source", required=True,
                    help="PulseAudio source to record from (e.g. a sink .monitor name)")
    p.add_argument("--listen-port", type=int, default=8888,
                    help="UDP port to listen for the BNMV_DISCOVER handshake on (default 8888)")
    p.add_argument("--send-port", type=int, default=8889,
                    help="UDP port on the phone to send audio frames to (default 8889, per spec)")
    p.add_argument("--samplerate", type=int, default=48000)
    p.add_argument("--fft-size", type=int, default=2048)
    p.add_argument("--chunk-frames", type=int, default=256,
                    help="Samples read from parec per read() call; smaller = lower latency")
    p.add_argument("--fps", type=float, default=60.0)
    p.add_argument("--gain", type=float, default=4.0,
                    help="Manual linear gain, applied on top of auto-gain (or alone if --no-autogain)")
    p.add_argument("--no-autogain", dest="autogain", action="store_false",
                    help="Disable auto-gain; use only the fixed --gain value")
    p.set_defaults(autogain=True)
    p.add_argument("--agc-target-db", type=float, default=-8.0,
                    help="Target headroom (dB) auto-gain tries to keep the signal's peak bin at")
    p.add_argument("--agc-tau", type=float, default=4.0,
                    help="Auto-gain adaptation time constant in seconds (higher = gentler/slower)")
    p.add_argument("--agc-min-db", type=float, default=-50.0,
                    help="Lower clamp on the auto-gain correction, in dB")
    p.add_argument("--agc-max-db", type=float, default=20.0,
                    help="Upper clamp on the auto-gain correction, in dB")
    p.add_argument("--db-min", type=float, default=-40.0,
                    help="dB value mapped to output 0")
    p.add_argument("--db-max", type=float, default=0.0,
                    help="dB value mapped to output 4095")
    p.add_argument("--device-name", default=socket.gethostname(),
                    help="Name reported in the optional BNMV_HOST discovery reply")
    p.add_argument("--model", default="Linux PC",
                    help="Model string reported in the optional BNMV_HOST discovery reply")
    p.add_argument("--host-ip", default=None,
                    help="Override the IP reported in the BNMV_HOST reply (auto-detected by default)")
    args = p.parse_args()

    streamer = BNMVStreamer(args)
    streamer.run()


if __name__ == "__main__":
    main()
