#!/usr/bin/env python3
"""Builds the cover GIF: a neon figure walks in, taps the watch, lies down and presses a 20 kg barbell while the real watch screen counts each rep; then two panels of exercises being completed and the real MISSION PASSED screen.

The figures are drawn from the poses in Figure.kt and the names and colors come from Exercises.kt and Theme.kt, so the cover follows the app. The watch screens are real screenshots.

    tools/cover.py --capture 192.168.0.101:PORT   # grabs the real screens from a watch into demo-out/cover/ (optional, once)
    tools/cover.py                                # renders demo-out/cover/cover.gif
    tools/cover.py --out docs/media/cover.gif     # renders straight into the docs

Needs Pillow and ffmpeg. The capture taps Start and +1 on the watch and closes the app before the set ends, so nothing is marked as done.
"""
import argparse
import math
import re
import subprocess
import sys
import time
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "app/src/main/java/app/vicefit"
FONT = ROOT / "app/src/main/res/font/manrope.ttf"
WORK = ROOT / "demo-out/cover"

W, H = 720, 405
SS = 2  # supersampling: drawn at 2x and reduced, for smooth lines
FPS = 8
BG = (0, 0, 0)
WHITE = (241, 241, 243)
GRAY = (163, 163, 173)
DIM = (58, 58, 68)
TILE = (20, 20, 24)
INK = (11, 11, 13)


# ---------------------------------------------------------------- data read from the app sources

def read_poses():
    text = (SRC / "Figure.kt").read_text()
    poses = {}
    for name, a, b, ms in re.findall(r"(\w+)\(\s*Pose\(([^)]*)\),\s*Pose\(([^)]*)\),\s*(\d+),", text):
        def points(s):
            v = [float(x.strip().rstrip("f")) for x in s.split(",") if x.strip()]

            return [(v[i], v[i + 1]) for i in range(0, len(v), 2)]

        poses[name] = (points(a), points(b), int(ms))

    return poses


def read_colors():
    text = (SRC / "Theme.kt").read_text()
    colors = {n: tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for n, h in re.findall(r"val (\w+) = Color\(0xFF([0-9A-F]{6})\)", text)}
    by_category = dict(re.findall(r"Category\.(\w+) -> (\w+)", text.split("fun color(c: Category)")[1].split("}")[0]))

    return {cat: colors[name] for cat, name in by_category.items()}, colors


def read_exercises():
    text = (SRC / "Exercises.kt").read_text()
    found = re.findall(
        r'Exercise\(\s*"(\w+)", Category\.(\w+), Kind\.(\w+), Anim\.(\w+), (true|false), (true|false),\s*listOf\(\s*Stage\(\s*1, t\("[^"]*", "([^"]*)"', text)

    return {i: {"category": c, "kind": k, "anim": a, "dumbbell": d == "true", "name": n} for i, c, k, a, d, _, n in found}


POSES = read_poses()
CATEGORY_COLOR, COLORS = read_colors()
EXERCISES = read_exercises()


# ---------------------------------------------------------------- drawing helpers

def font(size, weight=600):
    f = ImageFont.truetype(str(FONT), int(size * SS))
    try:
        f.set_variation_by_axes([weight])
    except Exception:
        pass

    return f


def mix(color, alpha, base=BG):
    return tuple(round(b + (c - b) * alpha) for c, b in zip(color, base))


def lerp(a, b, t):
    return a + (b - a) * t


def lerp_pose(a, b, t):
    return [(lerp(p[0], q[0], t), lerp(p[1], q[1], t)) for p, q in zip(a, b)]


def ease(t):
    t = max(0.0, min(1.0, t))

    return t * t * (3 - 2 * t)


def back_out(t):
    t = max(0.0, min(1.0, t)) - 1

    return 1 + t * t * (2.7 * t + 1.7)


class Canvas:
    def __init__(self):
        self.im = Image.new("RGB", (W * SS, H * SS), BG)
        self.d = ImageDraw.Draw(self.im)

    def line(self, a, b, color, width):
        w = width * SS
        a = (a[0] * SS, a[1] * SS)
        b = (b[0] * SS, b[1] * SS)
        self.d.line([a, b], fill=color, width=max(1, round(w)))
        for p in (a, b):
            self.d.ellipse([p[0] - w / 2, p[1] - w / 2, p[0] + w / 2, p[1] + w / 2], fill=color)

    def circle(self, c, r, fill=None, outline=None, width=1):
        box = [(c[0] - r) * SS, (c[1] - r) * SS, (c[0] + r) * SS, (c[1] + r) * SS]
        self.d.ellipse(box, fill=fill, outline=outline, width=max(1, round(width * SS)))

    def arc(self, c, r, start, end, color, width):
        box = [(c[0] - r) * SS, (c[1] - r) * SS, (c[0] + r) * SS, (c[1] + r) * SS]
        self.d.arc(box, start, end, fill=color, width=max(1, round(width * SS)))

    def rect(self, box, radius, fill):
        self.d.rounded_rectangle([v * SS for v in box], radius * SS, fill=fill)

    def text(self, xy, s, size, color, weight=600, anchor="la"):
        self.d.text((xy[0] * SS, xy[1] * SS), s, font=font(size, weight), fill=color, anchor=anchor)

    def paste_round(self, src, center, radius):
        d = max(2, round(radius * 2 * SS))
        img = src.resize((d, d), Image.LANCZOS)
        mask = Image.new("L", (d * 2, d * 2), 0)
        ImageDraw.Draw(mask).ellipse([0, 0, d * 2 - 1, d * 2 - 1], fill=255)
        mask = mask.resize((d, d), Image.LANCZOS)
        self.im.paste(img, (round(center[0] * SS - d / 2), round(center[1] * SS - d / 2)), mask)

    def darken(self, amount):
        self.im = Image.blend(self.im, Image.new("RGB", self.im.size, BG), amount)
        self.d = ImageDraw.Draw(self.im)

    def result(self):
        return self.im.resize((W, H), Image.LANCZOS)


BONES = [(1, 2), (2, 3), (3, 4), (2, 5), (5, 6), (1, 7), (7, 8), (1, 9), (9, 10)]
BACK = {(2, 5), (5, 6), (1, 9), (9, 10)}


def figure(cv, pts, x, y, side, color, barbell=False, dumbbell=False, watch=None, floor=True):
    """Same figure as Figure.kt: 11 points in a 100x100 box, back limbs dimmer. [watch] = None, "off" or "on"."""
    def P(i):
        return (x + pts[i][0] / 100 * side, y + pts[i][1] / 100 * side)

    if floor:
        cv.line((x + side * 0.08, y + side * 0.905), (x + side * 0.92, y + side * 0.905), DIM, side * 0.012)
    thick = side * 0.055
    for bone in sorted(BONES, key=lambda b: b not in BACK):
        c = mix(color, 0.45) if bone in BACK else color
        cv.line(P(bone[0]), P(bone[1]), mix(c, 0.16), thick * 2)
    for bone in sorted(BONES, key=lambda b: b not in BACK):
        c = mix(color, 0.45) if bone in BACK else color
        cv.line(P(bone[0]), P(bone[1]), c, thick)
        if bone not in BACK:
            cv.line(P(bone[0]), P(bone[1]), mix(WHITE, 0.35, color), thick * 0.25)
    cv.circle(P(0), side * 0.058, fill=color)
    if dumbbell:
        for hand, elbow, c in ((10, 9, GRAY), (8, 7, WHITE)):
            ang = math.atan2(P(hand)[1] - P(elbow)[1], P(hand)[0] - P(elbow)[0]) + math.pi / 2
            dx, dy = math.cos(ang) * side * 0.06, math.sin(ang) * side * 0.06
            cv.line((P(hand)[0] - dx, P(hand)[1] - dy), (P(hand)[0] + dx, P(hand)[1] + dy), GRAY, side * 0.018)
            cv.circle((P(hand)[0] - dx, P(hand)[1] - dy), side * 0.03, fill=c)
            cv.circle((P(hand)[0] + dx, P(hand)[1] + dy), side * 0.03, fill=c)
    if barbell:
        cv.circle(P(8), side * 0.085, fill=mix(GRAY, 0.35), outline=WHITE, width=side * 0.016)
        cv.circle(P(8), side * 0.022, fill=WHITE)
    wrist = (lerp(P(7)[0], P(8)[0], 0.72), lerp(P(7)[1], P(8)[1], 0.72))
    if watch:
        r = side * 0.036
        cv.rect([wrist[0] - r, wrist[1] - r, wrist[0] + r, wrist[1] + r], r * 0.5, fill=WHITE if watch == "on" else (70, 70, 80))
        if watch == "on":
            cv.rect([wrist[0] - r * 0.55, wrist[1] - r * 0.55, wrist[0] + r * 0.55, wrist[1] + r * 0.55], r * 0.3, fill=(60, 200, 255))

    return wrist


def check(cv, c, r, color):
    cv.circle(c, r, fill=color)
    cv.line((c[0] - r * 0.42, c[1] + r * 0.02), (c[0] - r * 0.1, c[1] + r * 0.34), INK, r * 0.22)
    cv.line((c[0] - r * 0.1, c[1] + r * 0.34), (c[0] + r * 0.45, c[1] - r * 0.3), INK, r * 0.22)


def sound(cv, c, age, color=WHITE):
    """Sound mark: three arcs leaving the watch and fading, for 0.5 s after a rep is counted."""
    if not 0 <= age < 0.5:
        return
    k = age / 0.5
    for i in range(3):
        r = 10 + i * 8 + k * 10
        cv.arc(c, r, -50, 50, mix(color, (1 - k) * (1 - i * 0.22)), 2.2)


# ---------------------------------------------------------------- scene 1: the lifter and the real watch screen

STAND = POSES["CURL"][0]
TAP = [p for p in STAND]
TAP[7], TAP[8], TAP[9], TAP[10] = (56, 41), (64, 35), (59, 44), (62, 37)
PRESS_A, PRESS_B, _ = POSES["FLOOR_PRESS"]
RUN_A, RUN_B, _ = POSES["RUN"]

T_WALK, T_TAP, T_DOWN, T_LIFT = 1.9, 3.3, 4.4, 9.6
REPS = 5
REP = (T_LIFT - T_DOWN) / REPS
FLOOR_Y = 318
SIDE = 230
FIG_X = 40


WALL = (78, 90, 122)
WALL_SHADE = (66, 77, 106)
TRIM = (206, 210, 222)
WOOD = (150, 108, 78)
WOOD_LINE = (122, 86, 62)
SUNLIT = (178, 134, 98)
GLASS = (118, 190, 240)
CURTAIN = (214, 124, 112)
CURTAIN_FOLD = (186, 100, 92)
SOFA = (92, 118, 180)
SOFA_DARK = (70, 92, 148)
CUSHION = (116, 142, 204)
PLANT = (60, 150, 96)
MAT = (40, 150, 150)
LAMP = (238, 232, 216)
SUN = (255, 222, 120)


def box(cv, x0, y0, x1, y1, fill, radius=0):
    cv.d.rounded_rectangle([x0 * SS, y0 * SS, x1 * SS, y1 * SS], radius * SS, fill=fill)


def backdrop(cv):
    """Living room at home on a sunny day, in flat colors (they keep the GIF small): wall, window with the sun, picture, sofa, lamp, plant, wooden floor with a patch of sunlight and a training mat."""
    box(cv, 0, 0, W, FLOOR_Y, WALL)
    box(cv, 0, 0, W, 26, WALL_SHADE)
    # window with the day outside and curtains
    box(cv, 150, 62, 312, 204, TRIM, 4)
    box(cv, 157, 69, 305, 197, GLASS)
    cv.circle((270, 100), 17, fill=SUN)
    for cx, cy, r in ((186, 150, 9), (198, 145, 12), (212, 150, 9)):
        cv.circle((cx, cy), r, fill=(238, 246, 252))
    box(cv, 229, 69, 233, 197, TRIM)
    box(cv, 157, 131, 305, 135, TRIM)
    box(cv, 138, 52, 324, 60, TRIM, 3)
    for x0, x1 in ((140, 172), (290, 322)):
        box(cv, x0, 60, x1, 216, CURTAIN, 6)
        box(cv, x0 + 10, 60, x0 + 14, 214, CURTAIN_FOLD)
    # picture and sofa on the right, floor lamp between them and the window
    box(cv, 500, 84, 600, 150, TRIM, 3)
    box(cv, 506, 90, 594, 144, (198, 120, 96))
    cv.circle((572, 108), 10, fill=(240, 206, 140))
    cv.d.polygon([(506 * SS, 144 * SS), (540 * SS, 112 * SS), (566 * SS, 144 * SS)], fill=(96, 70, 110))
    cv.d.polygon([(545 * SS, 144 * SS), (574 * SS, 122 * SS), (594 * SS, 144 * SS)], fill=(74, 56, 92))
    box(cv, 446, 236, 690, FLOOR_Y - 8, SOFA_DARK, 14)
    box(cv, 458, 214, 678, 280, SOFA, 16)
    box(cv, 436, 250, 472, FLOOR_Y - 8, SOFA, 12)
    box(cv, 664, 250, 700, FLOOR_Y - 8, SOFA, 12)
    box(cv, 466, 268, 566, 296, CUSHION, 8)
    box(cv, 570, 268, 670, 296, CUSHION, 8)
    for x in (452, 684):
        box(cv, x, FLOOR_Y - 8, x + 6, FLOOR_Y, WOOD_LINE)
    box(cv, 379, 150, 383, FLOOR_Y, TRIM)
    box(cv, 364, FLOOR_Y - 5, 398, FLOOR_Y, TRIM, 2)
    cv.d.polygon([(362 * SS, 150 * SS), (400 * SS, 150 * SS), (392 * SS, 112 * SS), (370 * SS, 112 * SS)], fill=LAMP)
    # plant by the wall on the left
    cv.d.polygon([(14 * SS, (FLOOR_Y - 40) * SS), (50 * SS, (FLOOR_Y - 40) * SS), (45 * SS, FLOOR_Y * SS), (19 * SS, FLOOR_Y * SS)], fill=(150, 92, 70))
    for top, lean in ((120, -26), (135, 0), (118, 26), (96, -12), (100, 14)):
        base = (32, FLOOR_Y - 40)
        tip = (32 + lean, FLOOR_Y - 40 - top)
        mid = (32 + lean * 0.35, FLOOR_Y - 40 - top * 0.55)
        cv.line(base, mid, PLANT, 7)
        cv.line(mid, tip, PLANT, 5)
    # baseboard, wooden floor and the mat the lifter lies on
    box(cv, 0, FLOOR_Y - 9, W, FLOOR_Y, TRIM)
    box(cv, 0, FLOOR_Y, W, H, WOOD)
    # sunlight from the window on the floor
    cv.d.polygon([(196 * SS, FLOOR_Y * SS), (330 * SS, FLOOR_Y * SS), (420 * SS, H * SS), (250 * SS, H * SS)], fill=SUNLIT)
    for i, y in enumerate((FLOOR_Y + 26, FLOOR_Y + 56)):
        box(cv, 0, y, W, y + 1.5, WOOD_LINE)
        for x in range(60 + i * 90, W, 180):
            box(cv, x, y - 28 if i else FLOOR_Y, x + 1.5, y, WOOD_LINE)
    box(cv, 44, FLOOR_Y - 3, 300, FLOOR_Y + 5, MAT, 3)


def lifter_count(t):
    if t < T_DOWN:
        return 0, 99.0
    k = (t - T_DOWN) / REP
    done = min(REPS, int(k + 0.55))
    age = (k - (done - 0.45)) * REP if done > 0 else 99.0

    return done, age


def scene_lifter(cv, t, screens):
    barbell_color = CATEGORY_COLOR["BARBELL"]
    y = FLOOR_Y - SIDE * 0.905
    backdrop(cv)

    if t < T_WALK:
        k = t / T_WALK
        phase = 0.5 + 0.5 * math.sin(t * 2 * math.pi / 0.5)
        pts = lerp_pose(RUN_A, RUN_B, phase)
        figure(cv, pts, lerp(-190, FIG_X, ease(k)), y - abs(math.sin(t * 2 * math.pi / 0.25)) * 3, SIDE, barbell_color, watch="off", floor=False)

        return
    if t < T_TAP:
        k = t - T_WALK
        pts = lerp_pose(lerp_pose(RUN_A, RUN_B, 0.5), TAP, ease(k / 0.5))
        on = k > 0.75
        wrist = figure(cv, pts, FIG_X, y, SIDE, barbell_color, watch="on" if on else "off", floor=False)
        # the tap: a ring opens from the watch
        for start in (0.75, 1.0):
            a = (k - start) / 0.35
            if 0 <= a < 1:
                cv.circle(wrist, 8 + a * 22, outline=mix(WHITE, 1 - a), width=2.2)

        return

    count, age = lifter_count(t)
    if t < T_DOWN:
        k = ease((t - T_TAP) / (T_DOWN - T_TAP))
        pts = lerp_pose(TAP, PRESS_A, k)
        wrist = figure(cv, pts, FIG_X, y, SIDE, barbell_color, barbell=k > 0.8, watch="on", floor=False)
        zoom = 0.0
    else:
        k = ((t - T_DOWN) / REP) % 1.0 if t < T_LIFT else 0.0
        up = ease(k / 0.45) if k < 0.45 else 1.0 if k < 0.55 else 1 - ease((k - 0.55) / 0.45)
        pts = lerp_pose(PRESS_A, PRESS_B, up)
        wrist = figure(cv, pts, FIG_X, y, SIDE, barbell_color, barbell=True, watch="on", floor=False)
        zoom = ease((t - T_DOWN) / 0.6)
        sound(cv, wrist, age)
        if 0 <= age < 0.6:
            cv.text((wrist[0] + 34, wrist[1] - 26 - age * 26), "+1", 17, mix(WHITE, 1 - age / 0.6), 800)

    if zoom > 0:
        target, radius = (520, 196), 172
        c = (lerp(wrist[0], target[0], zoom), lerp(wrist[1], target[1], zoom))
        pulse = 1 + 0.035 * max(0.0, 1 - age / 0.25) if age < 0.25 else 1.0
        r = lerp(8, radius, zoom) * pulse
        # zoom cone from the watch on the wrist to the enlarged screen
        ang = math.atan2(c[1] - wrist[1], c[0] - wrist[0])
        for s in (-1, 1):
            edge = (c[0] + math.cos(ang + s * math.pi / 2) * r, c[1] + math.sin(ang + s * math.pi / 2) * r)
            cv.line(wrist, edge, mix(GRAY, 0.35 * zoom), 1.2)
        cv.circle(c, r + 5, fill=(34, 34, 40))
        cv.paste_round(screens[count], c, r)


# ---------------------------------------------------------------- scenes 2 and 3: panels of exercises being completed

PANEL_A = [("squat", 12, "reps"), ("barbell_squat", 8, "reps"), ("jumps", 20, "jumps"), ("curl", 10, "reps"), ("jumping_jack", 30, "s"), ("plank", 27, "s")]
PANEL_B = [("lunge", 10, "reps"), ("barbell_deadlift", 8, "reps"), ("aim", 20, "s"), ("balance", 25, "s"), ("box_breathing", 4, "cycles"), ("crunch", 14, "reps")]
# the tiles finish one after the other, in reading order: each one is highlighted for DONE_EVERY seconds and then gets its Done
FIRST_DONE, DONE_EVERY, PANEL_HOLD = 3.0, 3.0, 1.4
T_PANEL = FIRST_DONE + DONE_EVERY * 5 + PANEL_HOLD


def scene_panel(cv, t, items):
    """Six watch faces, like the real screen: black dial, progress ring on the edge, figure, name and count."""
    cols, rows = 3, 2
    cw, ch = W / cols, H / rows
    radius = 93
    for i, (ex_id, target, unit) in enumerate(items):
        finish = FIRST_DONE + DONE_EVERY * i
        ex = EXERCISES[ex_id]
        color = CATEGORY_COLOR[ex["category"]]
        c = (cw * (i % cols + 0.5), ch * (i // cols + 0.5))
        # the watches pop in one after the other
        appear = ease((t - i * 0.07) / 0.3)
        if appear <= 0:
            continue
        done = t >= finish
        # the one about to finish is lit (glowing bezel in its color); the ones still waiting stay a little dimmer
        active = finish - DONE_EVERY <= t < finish
        waiting = not done and not active
        if active:
            pulse = 0.7 + 0.3 * math.sin((t - finish) * 2 * math.pi / 1.0)
            cv.circle(c, radius + 7, fill=mix(color, 0.30 * pulse))
            cv.circle(c, radius + 3.5, fill=mix(color, pulse))
        else:
            cv.circle(c, radius + 3, fill=mix((40, 40, 48), appear))
        cv.circle(c, radius, fill=(8, 8, 10))
        if waiting:
            # still training, just a little dimmer than the one in the spotlight
            appear *= 0.72
        a, b, ms = POSES[ex["anim"]]
        # one loop of the figure is one rep, and the last rep ends exactly on the Done: every watch starts near the end
        # of its set and counts in step with its own movement (timed exercises count seconds)
        period = ms * 2 / 1000
        phase = 0.5 - 0.5 * math.cos((t - finish) * 2 * math.pi / period) if not done else 0.0
        left = math.ceil((finish - t) / (1.0 if unit == "s" else period) - 1e-6)
        value = target if done else max(0, target - left)
        # ring on the edge with the white tick at the tip, as on the watch
        ring = radius - 4
        cv.arc(c, ring, 0, 360, (23, 23, 27), 4)
        k = value / target
        if k > 0:
            cv.arc(c, ring, -90, -90 + 360 * k, mix(color, 0.85 * appear), 4)
            ang = math.radians(-90 + 360 * k)
            d = (math.cos(ang), math.sin(ang))
            cv.line((c[0] + d[0] * (ring - 5), c[1] + d[1] * (ring - 5)), (c[0] + d[0] * (ring + 1), c[1] + d[1] * (ring + 1)), mix(WHITE, appear), 3)
        cv.text((c[0], c[1] - 76), "Set 2/2", 9.5, mix(GRAY, appear), 500, "ma")
        side = 80
        figure(cv, lerp_pose(a, b, phase), c[0] - side / 2, c[1] - 62, side, mix(color, appear), barbell=ex["category"] == "BARBELL", dumbbell=ex["dumbbell"])
        cv.text((c[0], c[1] + 20), ex["name"], 11.5, mix(color, appear), 700, "ma")
        if done:
            pop = back_out((t - finish) / 0.3)
            check(cv, (c[0] - 26, c[1] + 54), 9.5 * pop, color)
            cv.text((c[0] - 11, c[1] + 54), "Done", 15, WHITE, 800, "lm")
        else:
            cv.text((c[0], c[1] + 54), f"{value} / {target} {unit}", 15, mix(WHITE, appear), 800, "mm")


# ---------------------------------------------------------------- scene 4: the real MISSION PASSED screen

def scene_mission(cv, t, mission):
    scene_panel(cv, T_PANEL, PANEL_B)
    cv.darken(0.78 * ease(t / 0.3))
    k = back_out(t / 0.55)
    r = 196 * k
    pink = COLORS["MenuPink"]
    for i in range(3):
        a = (t - 0.2 - i * 0.25) / 1.1
        if 0 <= a < 1:
            cv.circle((W / 2, H / 2), 196 + a * 150, outline=mix(pink, (1 - a) * 0.6), width=2.5)
    cv.circle((W / 2, H / 2), r + 4, fill=mix(pink, 0.5))
    cv.paste_round(mission, (W / 2, H / 2), r)


# ---------------------------------------------------------------- timeline, capture and encoding

T_MISSION = 3.6
TOTAL = T_LIFT + 0.5 + T_PANEL * 2 + T_MISSION


def frame(t, screens, mission):
    cv = Canvas()
    start_a = T_LIFT + 0.5
    start_b = start_a + T_PANEL
    start_m = start_b + T_PANEL
    if t < start_a:
        scene_lifter(cv, min(t, T_LIFT + 0.49), screens)
    elif t < start_b:
        scene_panel(cv, t - start_a, PANEL_A)
    elif t < start_m:
        scene_panel(cv, t - start_b, PANEL_B)
    else:
        scene_mission(cv, t - start_m, mission)

    return cv.result()


def capture(device):
    """Grabs the real screens from a watch: the floor press count from 0 to 5 (by tapping +1) and MISSION PASSED, in English."""
    def adb(*args, out=None):
        cmd = ["adb", "-s", device, *args]
        if out:
            out.write_bytes(subprocess.run(cmd, check=True, capture_output=True).stdout)
        else:
            subprocess.run(cmd, check=True, capture_output=True)

    def start(screen):
        adb("shell", "am", "force-stop", "app.vicefit")
        adb("shell", "input", "keyevent", "KEYCODE_WAKEUP")
        adb("shell", "am", "start", "-n", "app.vicefit/.MainActivity", "--es", "screen", screen, "--es", "lang", "en")
        time.sleep(4)

    WORK.mkdir(parents=True, exist_ok=True)
    start("exercise/barbell_floor_press")
    # Start sits lower when an injury note is on the screen: scroll, then tap it (480x480 screen)
    adb("shell", "input", "swipe", "240", "360", "240", "180", "400")
    time.sleep(2)
    adb("shell", "input", "tap", "240", "415")
    time.sleep(9.5)
    adb("exec-out", "screencap", "-p", out=WORK / "a0.png")
    for i in range(1, REPS + 1):
        adb("shell", "input", "tap", "372", "405")
        adb("exec-out", "screencap", "-p", out=WORK / f"a{i}.png")
    start("mission")
    time.sleep(1)
    adb("exec-out", "screencap", "-p", out=WORK / "mission.png")
    adb("shell", "am", "force-stop", "app.vicefit")
    print(f"Screens saved in {WORK}. Check that a0..a{REPS} show 0..{REPS}: a moving wrist adds real reps.")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--capture", metavar="DEVICE", help="adb device (ip:port) to grab the real screens from")
    ap.add_argument("--out", default=str(WORK / "cover.gif"))
    ap.add_argument("--colors", type=int, default=64)
    args = ap.parse_args()
    if args.capture:
        capture(args.capture)
    missing = [n for n in [f"a{i}.png" for i in range(REPS + 1)] + ["mission.png"] if not (WORK / n).exists()]
    if missing:
        sys.exit(f"Missing real screens in {WORK}: {missing}. Run with --capture <device> first.")
    screens = [Image.open(WORK / f"a{i}.png").convert("RGB") for i in range(REPS + 1)]
    mission = Image.open(WORK / "mission.png").convert("RGB")

    frames = WORK / "frames"
    frames.mkdir(parents=True, exist_ok=True)
    total = round(TOTAL * FPS)
    for i in range(total):
        frame(i / FPS, screens, mission).save(frames / f"f{i:04d}.png")
        if i % 40 == 0:
            print(f"frame {i}/{total}", flush=True)
    out = Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    flt = f"[0:v]split[a][b];[a]palettegen=max_colors={args.colors}:stats_mode=diff[p];[b][p]paletteuse=dither=none:diff_mode=rectangle"
    subprocess.run(["nice", "-n", "10", "ffmpeg", "-y", "-loglevel", "error", "-framerate", str(FPS), "-start_number", "0", "-i", str(frames / "f%04d.png"),
                    "-frames:v", str(total), "-filter_complex", flt, "-loop", "0", str(out)], check=True)
    print(f"{out}  {out.stat().st_size / 1024:.0f} KB  {TOTAL:.1f} s  {total} frames")


if __name__ == "__main__":
    main()
