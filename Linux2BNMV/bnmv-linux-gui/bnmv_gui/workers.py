"""Background worker threads for the streamer and cava."""

import os
import subprocess
import sys
import threading

from .config import SCRIPT


class StreamerWorker(threading.Thread):
    """Run bnmv_stream.py in a subprocess and emit log lines via a callback."""

    def __init__(self, args, on_log, on_finished):
        super().__init__(daemon=True)
        self.args = args
        self.on_log = on_log
        self.on_finished = on_finished
        self.proc = None

    def run(self):
        cmd = [sys.executable, SCRIPT, *self.args]
        try:
            self.proc = subprocess.Popen(
                cmd,
                stdout=subprocess.PIPE,
                stderr=subprocess.STDOUT,
                text=True,
                bufsize=1,
            )
        except OSError as exc:
            self.on_log(f"Could not start streamer: {exc}")
            self.on_finished(1)
            return
        if self.proc.stdout:
            for line in self.proc.stdout:
                self.on_log(line.rstrip())
        self.proc.wait()
        self.on_finished(self.proc.returncode)

    def stop(self):
        if self.proc and self.proc.poll() is None:
            self.proc.terminate()
            try:
                self.proc.wait(timeout=5)
            except Exception:
                self.proc.kill()


class CavaWorker(threading.Thread):
    """Run cava in raw output mode and feed bar values to a callback."""

    def __init__(self, on_bars, bars=48, framerate=60):
        super().__init__(daemon=True)
        self.on_bars = on_bars
        self.bars = bars
        self.framerate = framerate
        self.proc = None
        self._stop = threading.Event()

    def run(self):
        cfg_path = f"/tmp/bnmv-cava-{os.getpid()}.conf"
        try:
            with open(cfg_path, "w") as f:
                f.write(
                    "[general]\n"
                    f"framerate = {int(self.framerate)}\n"
                    f"bars = {int(self.bars)}\n\n"
                    "[input]\n"
                    "method = pulse\n"
                    "source = auto\n\n"
                    "[output]\n"
                    "method = raw\n"
                    "raw_target = /dev/stdout\n"
                    "data_format = ascii\n"
                    "ascii_max_range = 100\n"
                )
            self.proc = subprocess.Popen(
                ["cava", "-p", cfg_path],
                stdout=subprocess.PIPE,
                stderr=subprocess.DEVNULL,
                text=True,
                bufsize=1,
            )
        except OSError:
            return
        if self.proc.stdout:
            for line in self.proc.stdout:
                if self._stop.is_set():
                    break
                line = line.strip()
                if not line:
                    continue
                try:
                    vals = [int(x) for x in line.split(";") if x.strip() != ""]
                    if vals:
                        self.on_bars(vals)
                except ValueError:
                    pass
        self.proc.wait()

    def stop(self):
        self._stop.set()
        if self.proc and self.proc.poll() is None:
            self.proc.terminate()
            try:
                self.proc.wait(timeout=3)
            except Exception:
                self.proc.kill()
