"""
Generates Pastaboard's adaptive launcher icon (a little keyboard) as Android vector drawables.

  res/drawable/ic_launcher_foreground.xml   colored keyboard (theme colors, see values*/ic_colors.xml)
  res/drawable/ic_launcher_monochrome.xml   single-color version for Android 13 themed icons
  res/mipmap-anydpi-v26/ic_launcher.xml     adaptive icon (+ monochrome layer, ignored before 13)

Usage: python tools/build_icon.py app/src/main/res
"""
import os
import sys

res = sys.argv[1]


def rrect(x, y, w, h, r):
    """Rounded rectangle as SVG-style path data."""
    r = min(r, w / 2, h / 2)
    return (f"M{x + r:.2f},{y:.2f}h{w - 2 * r:.2f}a{r:.2f},{r:.2f} 0 0 1 {r:.2f},{r:.2f}"
            f"v{h - 2 * r:.2f}a{r:.2f},{r:.2f} 0 0 1 {-r:.2f},{r:.2f}"
            f"h{-(w - 2 * r):.2f}a{r:.2f},{r:.2f} 0 0 1 {-r:.2f},{-r:.2f}"
            f"v{-(h - 2 * r):.2f}a{r:.2f},{r:.2f} 0 0 1 {r:.2f},{-r:.2f}z")


# 108dp canvas; everything stays inside the 66dp safe zone (21..87).
board = (25, 34, 58, 42, 10)  # x, y, w, h, corner
pad, gap = 4.5, 2.0
inner_x, inner_y = board[0] + pad, board[1] + pad
inner_w, inner_h = board[2] - 2 * pad, board[3] - 2 * pad
rows = 4
key_h = (inner_h - gap * (rows - 1)) / rows
cols = 6
key_w = (inner_w - gap * (cols - 1)) / cols
radius = 2.2

keys, accent = [], []
for row in range(3):
    count = 5 if row == 1 else cols
    offset = (key_w + gap) / 2 if row == 1 else 0
    y = inner_y + row * (key_h + gap)
    for c in range(count):
        keys.append(rrect(inner_x + offset + c * (key_w + gap), y, key_w, key_h, radius))
# Bottom row: one key, a long space bar, and an accent "enter" pill.
y = inner_y + 3 * (key_h + gap)
keys.append(rrect(inner_x, y, key_w, key_h, radius))
space_x = inner_x + key_w + gap
space_w = 4 * key_w + 3 * gap
keys.append(rrect(space_x, y, space_w, key_h, key_h / 2))
accent.append(rrect(space_x + space_w + gap, y, key_w, key_h, key_h / 2))

board_path = rrect(*board)
header = ('<?xml version="1.0" encoding="utf-8"?>\n'
          '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
          '    android:width="108dp" android:height="108dp"\n'
          '    android:viewportWidth="108" android:viewportHeight="108">\n')

foreground = (header
              + f'  <path android:fillColor="@color/ic_board" android:pathData="{board_path}" />\n'
              + f'  <path android:fillColor="@color/ic_key" android:pathData="{"".join(keys)}" />\n'
              + f'  <path android:fillColor="@color/ic_accent" android:pathData="{"".join(accent)}" />\n'
              + '</vector>\n')
# Monochrome: the board with the keys cut out (even-odd), so the launcher can tint it.
monochrome = (header
              + f'  <path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" '
                f'android:pathData="{board_path}{"".join(keys)}{"".join(accent)}" />\n'
              + '</vector>\n')
adaptive = ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
            '    <background android:drawable="@color/ic_background" />\n'
            '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
            '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n'
            '</adaptive-icon>\n')

os.makedirs(f"{res}/drawable", exist_ok=True)
os.makedirs(f"{res}/mipmap-anydpi-v26", exist_ok=True)
open(f"{res}/drawable/ic_launcher_foreground.xml", "w").write(foreground)
open(f"{res}/drawable/ic_launcher_monochrome.xml", "w").write(monochrome)
open(f"{res}/mipmap-anydpi-v26/ic_launcher.xml", "w").write(adaptive)
print("icon written")
