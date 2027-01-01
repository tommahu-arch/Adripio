#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Adripio and Adripio Ink icon proposals in the Dematerialis style: 1024 px, rounded square 28..996 with a 14 px
outline, flat muted fills with dark outlines. Writes art/icons/*.svg, *.png and a contact sheet (needs rsvg-convert
and ImageMagick). Run from the repository root."""
import os
import subprocess

LINE, BG = "#081218", "#424f52"
PALE, GREY, SLATE = "#e8f0f2", "#c6ced0", "#7a8c90"
GREEN, MINT, TEAL = "#6aa882", "#9cc8b0", "#4f7c72"
GOLD, RED, ORANGE, BLUE, SKY = "#dfc187", "#d96363", "#eaa974", "#5d85ab", "#8fd3ee"

def rect(x, y, w, h, r, fill, sw=14, extra=""):
    return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="{fill}" stroke="{LINE}" stroke-width="{sw}" {extra}/>'

def path(d, fill, sw=14, extra=""):
    return f'<path d="{d}" fill="{fill}" stroke="{LINE}" stroke-width="{sw}" stroke-linejoin="round" {extra}/>'

def dot(x, y, r, fill, sw=12):
    return f'<circle cx="{x}" cy="{y}" r="{r}" fill="{fill}" stroke="{LINE}" stroke-width="{sw}"/>'

def tube(d, width, fill):  # an outlined thick line
    a = f'fill="none" stroke-linecap="round" stroke-linejoin="round"'
    return f'<path d="{d}" {a} stroke="{LINE}" stroke-width="{width + 24}"/><path d="{d}" {a} stroke="{fill}" stroke-width="{width}"/>'

def keys(x, y, cols, rows, w, h, gx, gy, fill):
    return "".join(rect(x + c * (w + gx), y + r * (h + gy), w, h, 18, fill, 12) for r in range(rows) for c in range(cols))

def pen(cx, cy, angle, body=GOLD, scale=1.0):  # tip at (cx, cy), pointing down before rotation
    return (f'<g transform="translate({cx} {cy}) rotate({angle}) scale({scale})">'
            + rect(-58, -560, 116, 60, 26, SLATE) + rect(-58, -506, 116, 360, 8, body)
            + rect(-16, -470, 32, 170, 16, GREY, 12) + path("M-58,-146 H58 L12,-26 H-12 Z", PALE)
            + path("M-14,-34 L0,0 L14,-34 Z", LINE) + '</g>')

def nib(extra=""):
    return (path("M512,880 L300,520 Q300,420 380,330 L644,330 Q724,420 724,520 Z", PALE)
            + path("M512,880 V590", "none") + dot(512, 545, 48, BG) + rect(362, 200, 300, 130, 30, GOLD) + extra)

drag = "".join(dot(x, y, 22, PALE) for x in (452, 512, 572) for y in (170, 232))

def keyboard(y):
    return (rect(120, y, 784, 500, 56, SLATE)
            + keys(164, y + 48, 5, 2, 120, 108, 24, 24, PALE)
            + rect(164, y + 348, 120, 104, 18, GOLD, 12) + rect(308, y + 348, 408, 104, 18, GREEN, 12)
            + rect(740, y + 348, 120, 104, 18, BLUE, 12))

letter_a = tube("M397,634 L512,322 L627,634 M443,527 H581", 60, "#568E69")
script_a = tube("M640,440 C560,330 350,420 350,590 C350,750 560,720 636,480 C600,640 590,750 720,660", 52, BLUE)
drop = "M512,120 C640,300 820,450 820,620 A308,300 0 0 1 204,620 C204,450 384,300 512,120 Z"

ICONS = {
    # 1: keycap
    "adripio-1-keycap": rect(168, 168, 688, 700, 110, SLATE) + rect(232, 196, 560, 564, 80, PALE) + letter_a,
    "ink-1-keycap": rect(168, 168, 688, 700, 110, SLATE) + rect(232, 196, 560, 564, 80, PALE) + script_a + pen(704, 672, 40, GOLD, 0.7),
    # 2: floating keyboard / handwriting pad
    "adripio-2-floating": drag + keyboard(300),
    "ink-2-pad": rect(120, 250, 784, 600, 56, SLATE) + rect(168, 298, 688, 504, 32, PALE)
        + tube("M240,660 C300,500 370,470 380,560 C390,660 300,700 420,640 C500,600 520,520 560,560 C590,600 540,680 640,640", 34, BLUE)
        + pen(620, 645, 40, GOLD, 0.8),
    # 3: drop (a "drip" of ink)
    "adripio-3-drop": path(drop, GREEN) + keys(338, 500, 3, 2, 96, 86, 30, 26, PALE) + rect(338, 732, 348, 76, 18, PALE, 12),
    "ink-3-nib": nib() + path("M790,640 C830,700 870,740 870,795 A80,80 0 0 1 710,795 C710,740 750,700 790,640 Z", BLUE),
    # 4: bars / notebook
    "adripio-4-bars": rect(132, 190, 760, 120, 36, PALE) + "".join(dot(x, 250, 22, TEAL) for x in (360, 512, 664))
        + rect(132, 338, 760, 120, 36, GREEN) + "".join(rect(x, 370, 56, 56, 14, PALE, 10) for x in (196, 340, 484, 628, 772))
        + rect(132, 486, 760, 348, 48, SLATE) + keys(180, 530, 5, 2, 114, 92, 23.5, 26, PALE) + rect(318, 752, 388, 50, 16, PALE, 12),
    "ink-4-notebook": path("M196,28 H300 V996 H196 C110,996 28,914 28,828 V196 C28,110 110,28 196,28 Z", ORANGE)
        + "".join(tube(f"M262,{y} H340", 30, SKY) + dot(354, y, 30, LINE) for y in range(190, 900, 130))
        + tube("M430,760 C500,640 560,660 540,720 C520,790 640,760 690,700", 34, PALE)
        + pen(680, 705, 36, SLATE, 0.78),
}

for name, body in ICONS.items():
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 1024 1024">'
           f'{rect(35, 35, 954, 954, 150, BG, 0)}{body}{rect(35, 35, 954, 954, 150, "none")}</svg>')
    open(f"art/icons/{name}.svg", "w").write(svg)
    subprocess.run(["rsvg-convert", f"art/icons/{name}.svg", "-o", f"art/icons/{name}.png"], check=True)

def sheet(out, size, names):
    subprocess.run(["magick", "montage", "-pointsize", str(max(12, size // 14)), "-fill", "#111111",
                    *sum((["-label", n, f"art/icons/{n}.png"] for n in names), []),
                    "-geometry", f"{size}x{size}+14+14", "-tile", "4x", "-background", "#8a9092", out], check=True)

order = [n for p in ("adripio", "ink") for n in ICONS if n.startswith(p)]
sheet("art/icons/sheet.png", 300, order)
sheet("art/icons/sheet-small.png", 64, order)  # launcher size

# The chosen pair (1, keycap) as plain launcher PNGs: no adaptive icon, so that the frame shows as drawn.
def export(name, out, px):
    subprocess.run(["rsvg-convert", "-w", str(px), "-h", str(px), f"art/icons/{name}.svg", "-o", out], check=True)

for module, name in (("app", "adripio-1-keycap"), ("inkcompanion", "ink-1-keycap")):
    for density, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
        folder = f"{module}/src/main/res/mipmap-{density}"
        os.makedirs(folder, exist_ok=True)
        for file in ("ic_launcher", "ic_launcher_round"):
            export(name, f"{folder}/{file}.png", px)
export("adripio-1-keycap", "fastlane/metadata/android/en-US/images/icon.png", 512)
