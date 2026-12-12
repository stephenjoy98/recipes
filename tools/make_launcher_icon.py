"""Makes the launcher icon from the logo image (docs/design/logo-source.jpg, the user's own artwork).

    python3 -I tools/make_launcher_icon.py docs/design/logo-source.jpg app/src/main/res docs/design

The logo is a book on a flat #1C1C1C background. The background is keyed out to transparency, the book is scaled
into the adaptive icon's 66 dp safe circle (108 dp canvas), and written as:
  res/mipmap-*/ic_launcher_foreground.png   the book in colour
  res/mipmap-*/ic_launcher_monochrome.png   one-colour book for themed icons, parts in different strengths
  res/mipmap-anydpi-v26/ic_launcher.xml, res/values/ic_launcher_background.xml
  <docs>/icon-256.png                       full-bleed safe-zone square for stephenjoy98/apps (apps.json)
  <docs>/icon-preview.png                   how it looks as a launcher icon
"""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

src, res, docs = sys.argv[1], sys.argv[2], sys.argv[3]
BG = np.array([28, 28, 28], float)  # #1C1C1C, the logo's background
SCALE = 0.76                        # the book's farthest corner lands just inside the safe circle
UTENSILS = (380, 380, 650, 780)     # box (in the 1024 px source) holding only cover and fork/spoon

img = np.asarray(Image.open(src).convert("RGB").resize((1024, 1024), Image.LANCZOS)).astype(float)

# Alpha from the distance to the background colour, with a soft ramp for anti-aliased edges; then
# un-blend the edge colours from the background so no dark fringe is left.
dist = np.sqrt(((img - BG) ** 2).sum(-1))
alpha = np.clip((dist - 6) / 18, 0, 1)
safe_a = np.maximum(alpha, 1e-3)[..., None]
rgb = np.clip((img - BG * (1 - alpha[..., None])) / safe_a, 0, 255)
book = Image.fromarray(np.dstack([rgb, alpha * 255]).astype(np.uint8), "RGBA")

# Monochrome (themed icons): the launcher tints one colour by alpha, so each part gets its own strength to keep
# the logo's detail: cover, spine and ribbon solid; the dark green hinge and board edge, the pages and the lines
# between pages each lighter; the fork and spoon cut out.
r, g, b = img[..., 0], img[..., 1], img[..., 2]
lum = img.mean(-1)
sat = img.max(-1) - img.min(-1)
green = (g > r + 40) & (g > b + 40)
dark_green = green & (g < 158)
cream = (lum > 200) & (sat < 60)
tan = (r > 170) & (sat >= 45) & (sat < 120) & (b < r - 40) & ~green
x0, y0, x1, y1 = UTENSILS
utensil = np.zeros_like(cream)
utensil[y0:y1, x0:x1] = cream[y0:y1, x0:x1]
level = np.ones((1024, 1024))
level[cream] = 0.38          # pages
level[tan] = 0.72            # lines between pages, page top
level[dark_green] = 0.42     # hinge line and board edge
level[utensil] = 0.0         # fork and spoon
level_img = Image.fromarray((level * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(1.2))
mono_a = alpha * np.asarray(level_img).astype(float) / 255
mono = Image.fromarray(np.dstack([np.full((1024, 1024, 3), 255.0), mono_a * 255]).astype(np.uint8), "RGBA")

def canvas(layer, px):
    """The 108 dp canvas at px pixels, with the 1024 px logo scaled to SCALE of it, centred."""
    out = Image.new("RGBA", (px, px), (0, 0, 0, 0))
    s = round(px * SCALE)
    out.alpha_composite(layer.resize((s, s), Image.LANCZOS), ((px - s) // 2, (px - s) // 2))
    return out

for density, px in [("mdpi", 108), ("hdpi", 162), ("xhdpi", 216), ("xxhdpi", 324), ("xxxhdpi", 432)]:
    d = f"{res}/mipmap-{density}"
    os.makedirs(d, exist_ok=True)
    canvas(book, px).save(f"{d}/ic_launcher_foreground.png", optimize=True)
    canvas(mono, px).save(f"{d}/ic_launcher_monochrome.png", optimize=True)

os.makedirs(f"{res}/mipmap-anydpi-v26", exist_ok=True)
with open(f"{res}/mipmap-anydpi-v26/ic_launcher.xml", "w") as f:
    f.write('''<?xml version="1.0" encoding="utf-8"?>
<!-- Cookbook Recipes' launcher icon, made by tools/make_launcher_icon.py from docs/design/logo-source.jpg. -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
    <monochrome android:drawable="@mipmap/ic_launcher_monochrome" />
</adaptive-icon>
''')
os.makedirs(f"{res}/values", exist_ok=True)
with open(f"{res}/values/ic_launcher_background.xml", "w") as f:
    f.write('''<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">#FF1C1C1C</color>
</resources>
''')

# apps.json icon: the 66 dp safe zone as a full-bleed 256 px square on the background colour.
full = Image.new("RGBA", (1080, 1080), (28, 28, 28, 255))
full.alpha_composite(canvas(book, 1080))
full.crop((210, 210, 870, 870)).resize((256, 256), Image.LANCZOS).convert("RGB").save(f"{docs}/icon-256.png", optimize=True)

# Preview: circle and rounded-square launcher masks, a home screen, and the themed (monochrome) icon.
def masked(layer_full, size, shape):
    c = layer_full.crop((180, 180, 900, 900)).resize((size, size), Image.LANCZOS)  # the 72 dp visible area
    m = Image.new("L", (size, size), 0)
    dr = ImageDraw.Draw(m)
    if shape == "circle":
        dr.ellipse([0, 0, size - 1, size - 1], fill=255)
    else:
        dr.rounded_rectangle([0, 0, size - 1, size - 1], size // 4, fill=255)
    return c, m

themed = Image.new("RGBA", (1080, 1080), (215, 227, 205, 255))  # a Material You "themed icons" pale green
tint = canvas(mono, 1080)
tint_rgb = Image.new("RGBA", tint.size, (40, 70, 35, 255))
tint_rgb.putalpha(tint.getchannel("A"))
themed.alpha_composite(tint_rgb)

themed_dark = Image.new("RGBA", (1080, 1080), (30, 42, 28, 255))  # themed icons with the dark theme
tint_light = Image.new("RGBA", tint.size, (200, 225, 190, 255))
tint_light.putalpha(tint.getchannel("A"))
themed_dark.alpha_composite(tint_light)

prev = Image.new("RGB", (1370, 330), (245, 246, 248))
x = 30
for layer, shape in [(full, "circle"), (full, "square"), (themed, "circle"), (themed_dark, "circle")]:
    c, m = masked(layer, 240, shape)
    prev.paste(c, (x, 45), m)
    x += 270
home = Image.new("RGB", (240, 240), (40, 42, 44))
for i, size in enumerate([96, 64]):
    c, m = masked(full, size, "circle")
    home.paste(c, ((240 - size) // 2, 20 + i * 120), m)
prev.paste(home, (x, 45))
prev.save(f"{docs}/icon-preview.png", optimize=True)
print("done")
