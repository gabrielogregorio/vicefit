#!/usr/bin/env python3
"""Records the README demo GIFs on a running Wear OS emulator.

Each scenario opens the app on a screen (the "screen" and "lang" extras), drives it with adb taps and swipes
and, for the sensor scenarios, feeds a synthetic movement to the emulator accelerometer through the emulator
console. The screen is captured by the emulator console and turned into a GIF with ffmpeg (round mask, 10 fps, 240 px).

Needs: one emulator running (Wear_OS_Large_Round, 454x454), the app installed, adb and ffmpeg in PATH.
Usage: python3 tools/demo.py [scenario ...]     (no argument = all; output in docs/media/)
"""
import html
import math
import re
import socket
import subprocess
import sys
import threading
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs/media"
TMP = ROOT / "demo-out"
PKG = "app.vicefit"
G = 9.81


def adb(*args, check=True):
    return subprocess.run(["adb", *args], check=check, capture_output=True, text=True).stdout


def log(msg):
    print(f"[{time.strftime('%H:%M:%S')}] {msg}", flush=True)


def open_screen(screen, lang="en"):
    """Fresh app (data cleared) on [screen]. [lang] None = the saved choice (Automatic on a fresh install)."""
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "pm", "clear", PKG)
    extra = ["--es", "lang", lang] if lang else []
    adb("shell", "am", "start", "-n", f"{PKG}/.MainActivity", "--es", "screen", screen, *extra)


def tap(x, y, wait=1.0):
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(wait)


def find(text, tries=6):
    """Center of the first on-screen node whose text contains [text] (Compose exposes it to uiautomator)."""
    for _ in range(tries):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", check=False)
        xml = adb("shell", "cat", "/sdcard/ui.xml", check=False)
        for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
            if text.lower() in html.unescape(m.group(1)).lower():
                x1, y1, x2, y2 = map(int, m.groups()[1:])
                return (x1 + x2) // 2, (y1 + y2) // 2
        time.sleep(0.5)
    raise SystemExit(f"text not found on screen: {text}")


def tap_text(text, wait=1.0):
    x, y = find(text)
    tap(x, y, wait)


def swipe_up(wait=1.0, dist=220):
    adb("shell", "input", "swipe", "227", str(330 + dist // 2), "227", str(330 - dist // 2), "350")
    time.sleep(wait)


def swipe_back(wait=1.2):
    # Wear OS swipe-to-dismiss: left edge to the right
    adb("shell", "input", "swipe", "20", "227", "400", "227", "250")
    time.sleep(wait)


class Console:
    """Emulator console (telnet on 5554): sets the accelerometer like a real wrist would feel it."""

    def __init__(self, port=5554):
        self.s = socket.create_connection(("127.0.0.1", port), timeout=5)
        self._read()
        token = (Path.home() / ".emulator_console_auth_token").read_text().strip()
        self.cmd(f"auth {token}")

    def _read(self):
        time.sleep(0.05)
        self.s.setblocking(False)
        try:
            while self.s.recv(4096):
                pass
        except BlockingIOError:
            pass
        self.s.setblocking(True)

    def cmd(self, line):
        self.s.sendall((line + "\n").encode())

    def accel(self, x, y, z):
        self.cmd(f"sensor set acceleration {x:.3f}:{y:.3f}:{z:.3f}")

    def gyro(self, x, y, z):
        self.cmd(f"sensor set gyroscope {x:.3f}:{y:.3f}:{z:.3f}")

    def drain(self):
        self._read()


class Feeder(threading.Thread):
    """Streams accel(t) to the emulator at ~50 Hz until stopped."""

    def __init__(self, console, fn):
        super().__init__(daemon=True)
        self.c = console
        self.fn = fn
        self.stop = threading.Event()

    def run(self):
        t0 = time.time()
        n = 0
        while not self.stop.is_set():
            t = time.time() - t0
            self.c.accel(*self.fn(t))
            n += 1
            if n % 25 == 0:
                self.c.drain()
            time.sleep(0.02)


class Recorder:
    """Records through the emulator console (host side, 24 fps, every frame) and converts to a round GIF.

    The device's screenrecord only writes frames on change and loses the tail of animations when stopped.
    """

    def __init__(self, name, limit=90):
        self.name = name
        TMP.mkdir(exist_ok=True)
        self.video = TMP / f"{name}.webm"
        self.video.unlink(missing_ok=True)
        adb("emu", "screenrecord", "start", "--time-limit", str(limit), str(self.video))
        time.sleep(0.8)

    def stop(self, fps=10, width=240):
        adb("emu", "screenrecord", "stop", check=False)
        # the emulator finishes writing the file in the background: poll its size until it stops growing
        last = -1
        for _ in range(30):
            time.sleep(1)
            size = self.video.stat().st_size if self.video.exists() else 0
            if size > 0 and size == last:
                break
            last = size
        OUT.mkdir(parents=True, exist_ok=True)
        gif = OUT / f"{self.name}.gif"
        # round watch face: everything outside the circle becomes transparent
        flt = (
            f"fps={fps},scale={width}:{width}:flags=lanczos,format=rgba,"
            f"geq=r='r(X,Y)':g='g(X,Y)':b='b(X,Y)':a='if(lte(hypot(X-W/2,Y-H/2),W/2),255,0)',"
            "split[a][b];[a]palettegen=reserve_transparent=1:max_colors=96[p];[b][p]paletteuse=dither=bayer:bayer_scale=4:alpha_threshold=128"
        )
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(self.video), "-vf", flt, "-loop", "0", str(gif)], check=True)
        log(f"{gif.relative_to(ROOT)} {gif.stat().st_size // 1024} KB")


# ---------------------------------------------------------------- scenarios


def tour():
    """Home → Fitness → strength list → exercise card."""
    open_screen("home")
    time.sleep(2.5)
    r = Recorder("tour")
    time.sleep(1.5)
    tap(90, 290, 1.8)  # Fitness icon (no text on the home icons)
    swipe_up(1.2)
    swipe_up(1.5)
    tap_text("Strength training", 2.0)
    tap_text("Bent-over row", 2.5)
    swipe_up(1.5)
    swipe_up(1.5)
    r.stop()


def squat_sensor(console):
    """Squat counted by the sensor: 8 s countdown, then the wrist goes down and up."""
    open_screen("exercise/squat")
    time.sleep(2.5)
    console.accel(0, G, 0)
    r = Recorder("sensor-squat")
    time.sleep(1.0)
    tap_text("Start", 0.3)
    period = 2.0
    w = 2 * math.pi / period
    t_move = 9.0  # 8 s countdown + margin

    def squat(t):
        if t < t_move:
            return 0.0, G, 0.0
        tm = t - t_move
        # wrist position y = -amp/2 (1 - cos(w t)) => acceleration = -amp/2 w² cos(w t)
        a = -0.6 / 2 * w * w * math.cos(w * tm)

        return 0.0, G + a, 0.0

    f = Feeder(console, squat)
    f.start()
    time.sleep(t_move + period * 9 + 3.5)  # 8 reps close the set and the rest screen shows up
    f.stop.set()
    console.accel(0, G, 0)
    r.stop()


def focus_aim(console):
    """Steady aim: holds still inside the circle, then the arm drops and goes off target."""
    open_screen("exercise/aim")
    time.sleep(2.5)
    console.accel(0, G, 0)
    r = Recorder("focus-aim")
    time.sleep(1.0)
    tap_text("Start", 0.3)

    def aim(t):
        # still until 13 s, then the arm tilts ~15 degrees and comes back at 17 s
        if 13 < t < 17:
            a = math.radians(15)
            return G * math.sin(a), G * math.cos(a), 0.0
        jitter = 0.05 * math.sin(t * 7)
        return jitter, G, 0.0

    f = Feeder(console, aim)
    f.start()
    time.sleep(20)
    f.stop.set()
    console.accel(0, G, 0)
    r.stop()


def languages():
    """Settings: tapping the language row cycles Automatic → Português → English → Español."""
    open_screen("settings", lang=None)
    time.sleep(2.5)
    r = Recorder("languages")
    time.sleep(1.5)
    for label in ["Language", "Idioma", "Language", "Idioma"]:
        tap_text(label, 2.5)
    # screenrecord only writes a frame when the screen changes: a small scroll flushes the last language
    swipe_up(1.5, 80)
    r.stop()


def status():
    open_screen("status")
    time.sleep(2.0)
    r = Recorder("status")
    time.sleep(1.5)
    swipe_up(1.2)
    swipe_up(1.5)
    r.stop()


def launch(screen, lang="en"):
    """Restarts the app on [screen] keeping its data (the recording is already running, so the intro animation is captured)."""
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "am", "start", "-n", f"{PKG}/.MainActivity", "--es", "screen", screen, "--es", "lang", lang)


def mission():
    open_screen("home")
    time.sleep(2.0)
    r = Recorder("mission-passed")
    launch("mission")
    time.sleep(7.0)
    r.stop()


def wasted():
    open_screen("home")
    time.sleep(2.0)
    r = Recorder("wasted")
    launch("wasted")
    time.sleep(3.5)
    r.stop()


SCENARIOS = {
    "tour": tour,
    "sensor-squat": squat_sensor,
    "focus-aim": focus_aim,
    "languages": languages,
    "status": status,
    "mission-passed": mission,
    "wasted": wasted,
}


def main():
    names = sys.argv[1:] or list(SCENARIOS)
    adb("shell", "settings", "put", "system", "screen_off_timeout", "1800000", check=False)
    console = None
    for i, name in enumerate(names, 1):
        log(f"[{i}/{len(names)}] {name}")
        fn = SCENARIOS[name]
        if fn.__code__.co_argcount:
            console = console or Console()
            fn(console)
        else:
            fn()
    log("done")


if __name__ == "__main__":
    main()
