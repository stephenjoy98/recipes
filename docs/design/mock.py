import io, math, random
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import cairosvg

K = 2  # px per dp
W, H = 412, 892
BG = (18, 18, 18); ON = (227, 227, 227); VAR = (196, 199, 197); OUTV = (68, 71, 70)
C_LOW = (26, 26, 26); C = (30, 31, 32); C_HI = (40, 42, 44); C_HIST = (51, 53, 55)
PRI = (227, 227, 227); ONPRI = (27, 27, 27); SEC_C = (71, 71, 71)
FONT = "/usr/share/fonts/opentype/inter/Inter-Regular.otf"
FONT_M = "/usr/share/fonts/opentype/inter/Inter-Medium.otf"
FONT_SB = "/usr/share/fonts/opentype/inter/Inter-SemiBold.otf"
ICONS = "package/outlined/"
_fc = {}
def f(size, w="r"):
    key = (size, w)
    if key not in _fc:
        _fc[key] = ImageFont.truetype({"r": FONT, "m": FONT_M, "b": FONT_SB}[w], int(size * K))
    return _fc[key]

_ic = {}
def icon(img, name, x, y, size=24, color=VAR):
    key = (name, size, color)
    if key not in _ic:
        svg = open(ICONS + name + ".svg").read().replace("<svg", f'<svg fill="rgb{color}"', 1)
        png = cairosvg.svg2png(bytestring=svg.encode(), output_width=size * K, output_height=size * K)
        _ic[key] = Image.open(io.BytesIO(png)).convert("RGBA")
    img.alpha_composite(_ic[key], (int(x * K), int(y * K)))

def R(d, x, y, w, h, r, fill, outline=None):
    d.rounded_rectangle([x * K, y * K, (x + w) * K, (y + h) * K], r * K, fill=fill,
                        outline=outline, width=K if outline else 0)

def T(d, x, y, s, size=16, color=ON, w="r", anchor="la"):
    d.text((x * K, y * K), s, font=f(size, w), fill=color, anchor=anchor)

def tw(s, size, w="r"):
    return f(size, w).getlength(s) / K

def wrap(d, x, y, s, width, size=16, color=ON, w="r", lh=1.45):
    words, line, yy = s.split(), "", y
    for wd in words:
        t = (line + " " + wd).strip()
        if tw(t, size, w) > width and line:
            T(d, x, yy, line, size, color, w); yy += size * lh; line = wd
        else:
            line = t
    if line:
        T(d, x, yy, line, size, color, w); yy += size * lh
    return yy

def food(w, h, seed, r=0):
    """A stand-in 'photo': a plate of something on a warm table."""
    rnd = random.Random(seed)
    pal = [[(120, 70, 40), (200, 110, 50), (90, 140, 60)], [(60, 40, 30), (180, 60, 40), (230, 190, 90)],
           [(90, 60, 45), (230, 210, 170), (200, 80, 60)], [(50, 60, 70), (220, 150, 60), (120, 160, 80)],
           [(110, 80, 60), (240, 230, 210), (160, 60, 80)], [(70, 50, 40), (200, 160, 90), (90, 120, 50)]][seed % 6]
    im = Image.new("RGB", (w * K, h * K), pal[0])
    d = ImageDraw.Draw(im)
    for _ in range(40):
        c = tuple(min(255, max(0, v + rnd.randint(-25, 25))) for v in pal[0])
        x, y = rnd.randint(0, w * K), rnd.randint(0, h * K)
        d.ellipse([x - 60, y - 60, x + 60, y + 60], fill=c)
    cx, cy, pr = w * K * rnd.uniform(.42, .58), h * K * rnd.uniform(.45, .6), min(w, h) * K * .42
    d.ellipse([cx - pr, cy - pr, cx + pr, cy + pr], fill=(236, 233, 226))
    d.ellipse([cx - pr * .78, cy - pr * .78, cx + pr * .78, cy + pr * .78], fill=(225, 221, 212))
    for _ in range(26):
        a, rr = rnd.uniform(0, 6.3), rnd.uniform(0, pr * .6)
        x, y, s = cx + math.cos(a) * rr, cy + math.sin(a) * rr, rnd.uniform(.12, .26) * pr
        d.ellipse([x - s, y - s * .8, x + s, y + s * .8], fill=rnd.choice(pal[1:]))
    im = im.filter(ImageFilter.GaussianBlur(3))
    if r:
        m = Image.new("L", im.size, 0)
        ImageDraw.Draw(m).rounded_rectangle([0, 0, im.size[0] - 1, im.size[1] - 1], r * K, fill=255)
        im.putalpha(m)
    return im.convert("RGBA")

def screen():
    img = Image.new("RGBA", (W * K, H * K), BG + (255,))
    d = ImageDraw.Draw(img)
    T(d, 24, 14, "12:30", 14, VAR)
    icon(img, "wifi", 340, 12, 16, VAR); icon(img, "signal_cellular_alt", 358, 12, 16, VAR)
    icon(img, "battery_full", 376, 12, 16, VAR)
    R(d, W / 2 - 54, H - 12, 108, 4, 2, VAR)
    return img, d

def chip(d, x, y, label, sel=False, img=None, ic=None):
    w = tw(label, 14, "m") + 32 + (22 if ic else 0)
    R(d, x, y, w, 32, 8, SEC_C if sel else None, None if sel else OUTV)
    tx = x + 16
    if ic:
        icon(img, ic, x + 10, y + 7, 18, ON); tx += 22
    T(d, tx, y + 16, label, 14, ON, "m", "lm")
    return x + w + 8

# ---------- 1. Library ----------
def library():
    img, d = screen()
    T(d, 24, 92, "Recipes", 32, ON)
    # profile button (like heat-map's): your Google picture once signed in; opens Backup, Settings, About
    d.ellipse([360 * K, 50 * K, 392 * K, 82 * K], fill=(26, 115, 232))
    T(d, 376, 66, "S", 16, (255, 255, 255), "m", "mm")
    R(d, 16, 148, 380, 56, 28, C_HI)
    icon(img, "search", 32, 164, 24, VAR)
    T(d, 68, 176, "Search recipes, ingredients, authors", 16, VAR, anchor="lm")
    x = 16
    for i, (lab, ic) in enumerate([("All · 24", None), ("Favourites", "favorite"), ("Dinner", None),
                                    ("Baking", None), ("Vegetarian", None)]):
        x = chip(d, x, 218, lab, i == 0, img, ic)
    cards = [("Weeknight chicken tikka masala", "Nagi Maehashi", "recipetineats.com", "link"),
             ("Grandma's banana bread", "Mum", "Screenshot", "image"),
             ("Miso-glazed salmon", "Bon Appétit", "bonappetit.com", "link"),
             ("Shakshuka", "Ottolenghi · Simple", "PDF · 2 pages", "picture_as_pdf"),
             ("Lemon ricotta pancakes", "Smitten Kitchen", "smittenkitchen.com", "link"),
             ("Thai green curry", "You", "Typed in", "edit")]
    cw, ch = 184, 236
    for i, (t, a, s, ic) in enumerate(cards):
        cx, cy = 16 + (i % 2) * (cw + 12), 266 + (i // 2) * (ch + 12)
        if cy > H: break
        R(d, cx, cy, cw, ch, 16, C)
        img.alpha_composite(food(cw, 138, i + 3, 16), (cx * K, cy * K))
        d.rectangle([cx * K, (cy + 122) * K, (cx + cw) * K, (cy + 138) * K], fill=C)
        yy = wrap(d, cx + 12, cy + 132, t, cw - 24, 16, ON, "m", 1.3)
        T(d, cx + 12, cy + 188, a, 14, VAR)
        icon(img, ic, cx + 12, cy + 208, 16, VAR)
        T(d, cx + 32, cy + 216, s, 13, VAR, anchor="lm")
    # restore image corners-only-top: redraw image then mask bottom corners by card colour
    R(d, 252, H - 104, 144, 56, 16, PRI)
    icon(img, "add", 268, H - 88, 24, ONPRI)
    T(d, 300, H - 76, "Add recipe", 16, ONPRI, "m", "lm")
    return img

# ---------- 2. Add sheet ----------
def add_sheet():
    img = library()
    ov = Image.new("RGBA", img.size, (0, 0, 0, 140)); img.alpha_composite(ov)
    d = ImageDraw.Draw(img)
    top = 412
    d.rounded_rectangle([0, top * K, W * K, H * K + 40], 28 * K, fill=C_LOW)
    R(d, W / 2 - 16, top + 12, 32, 4, 2, OUTV)
    T(d, 24, top + 40, "Add a recipe", 22, ON)
    rows = [("link", "Paste a link", "Reads the recipe from the page"),
            ("photo_library", "Photos or screenshots", "Reads the text in them; keeps the pictures"),
            ("photo_camera", "Take a photo", "Of a cookbook page or a recipe card"),
            ("picture_as_pdf", "PDF", "Reads every page; keeps the PDF"),
            ("edit_note", "Type it in", "Start with a blank recipe")]
    y = top + 84
    for ic, t, s in rows:
        icon(img, ic, 24, y + 14, 24, VAR)
        T(d, 68, y + 10, t, 17, ON)
        T(d, 68, y + 34, s, 14, VAR)
        y += 68
    d.line([24 * K, (y + 6) * K, (W - 24) * K, (y + 6) * K], fill=OUTV, width=K)
    icon(img, "ios_share", 24, y + 22, 20, VAR)
    wrap(d, 56, y + 22, "Or share a link, screenshot or PDF to Cookbook Recipes from any app", 330, 14, VAR)
    return img

# ---------- 3. Review import ----------
def review():
    img, d = screen()
    icon(img, "close", 16, 54, 24, ON)
    T(d, 56, 66, "New recipe", 22, ON, anchor="lm")
    R(d, 316, 46, 80, 40, 20, PRI); T(d, 356, 66, "Save", 15, ONPRI, "m", "mm")
    # status banner
    R(d, 16, 100, 380, 56, 16, C_HI)
    icon(img, "auto_awesome", 30, 116, 22, ON)
    T(d, 64, 116, "Found a recipe on the page", 15, ON, "m")
    T(d, 64, 136, "Check it, then tap Save", 13, VAR)
    # pictures strip
    T(d, 16, 176, "Pictures", 14, VAR, "m")
    for i in range(3):
        x = 16 + i * 104
        img.alpha_composite(food(96, 96, 3 + i * 2, 12), (x * K, 196 * K))
        if i == 0:
            R(d, x + 6, 202, 46, 22, 11, (0, 0, 0)); T(d, x + 29, 213, "Cover", 11, ON, "m", "mm")
    R(d, 328, 196, 68, 96, 12, None, OUTV); icon(img, "add_photo_alternate", 350, 232, 24, VAR)
    def field(y, label, value, ic=None, h=56):
        R(d, 16, y, 380, h, 4, None, (142, 145, 143))
        d.rectangle([28 * K, (y - 8) * K, (32 + tw(label, 12)) * K + 8, (y + 2) * K], fill=BG)
        T(d, 32, y - 8, label, 12, VAR)
        tx = 32
        if ic:
            icon(img, ic, 30, y + h / 2 - 11, 22, VAR); tx = 62
        T(d, tx, y + h / 2, value, 16, ON, anchor="lm")
    field(316, "Title", "Weeknight chicken tikka masala")
    field(388, "Author", "Nagi Maehashi", "person")
    d2 = 460
    R(d, 16, d2, 184, 56, 4, None, (142, 145, 143)); d.rectangle([28 * K, (d2 - 8) * K, 80 * K, (d2 + 2) * K], fill=BG)
    T(d, 32, d2 - 8, "Published", 12, VAR); icon(img, "event", 30, d2 + 17, 22, VAR); T(d, 62, d2 + 28, "3 Mar 2024", 16, ON, anchor="lm")
    R(d, 212, d2, 184, 56, 4, None, (142, 145, 143)); d.rectangle([224 * K, (d2 - 8) * K, 270 * K, (d2 + 2) * K], fill=BG)
    T(d, 228, d2 - 8, "Serves", 12, VAR); icon(img, "restaurant", 226, d2 + 17, 22, VAR); T(d, 258, d2 + 28, "4", 16, ON, anchor="lm")
    field(532, "Source", "recipetineats.com/chicken-tikka…", "link")
    T(d, 16, 610, "Ingredients · 14", 16, ON, "m")
    T(d, 396, 610, "Edit", 14, PRI, "m", "ra")
    y = 640
    for ing in ["800 g chicken thighs, cut into pieces", "1 cup plain yoghurt", "2 tbsp garam masala",
                "1 tbsp grated ginger", "4 garlic cloves, minced"]:
        d.ellipse([22 * K, (y + 7) * K, 28 * K, (y + 13) * K], fill=VAR)
        T(d, 40, y, ing, 15, ON); y += 28
    T(d, 40, y, "+ 9 more", 14, VAR); y += 36
    T(d, 16, y, "Steps · 6", 16, ON, "m"); T(d, 396, y, "Edit", 14, PRI, "m", "ra")
    y += 30
    R(d, 16, y, 26, 26, 13, SEC_C); T(d, 29, y + 13, "1", 13, ON, "m", "mm")
    T(d, 54, y + 4, "Mix the chicken with the yoghurt and spices", 15)
    return img

# ---------- 4. Recipe page ----------
def recipe():
    img, d = screen()
    img.alpha_composite(food(W, 300, 3), (0, 0))
    grad = Image.new("RGBA", (W * K, 300 * K))
    gd = ImageDraw.Draw(grad)
    for yy in range(300 * K):
        a = int(max(0, (yy / (300 * K) - .55) / .45) * 255)
        gd.line([0, yy, W * K, yy], fill=BG + (a,))
    for yy in range(90 * K):
        gd.line([0, yy, W * K, yy], fill=(0, 0, 0, int(90 * (1 - yy / (90 * K)))))
    img.alpha_composite(grad)
    d = ImageDraw.Draw(img)
    T(d, 24, 14, "12:30", 14, ON)
    for i, n in enumerate(["arrow_back", None, "favorite", "share", "more_vert"]):
        if not n: continue
        x = 12 if i == 0 else W - 52 - (4 - i) * 46
        d.ellipse([x * K, 44 * K, (x + 40) * K, 84 * K], fill=(0, 0, 0, 110))
        icon(img, n, x + 8, 52, 24, ON)
    y = wrap(d, 20, 262, "Weeknight chicken tikka masala", 372, 28, ON, "r", 1.25)
    T(d, 20, y + 6, "Nagi Maehashi · 3 Mar 2024", 15, VAR)
    icon(img, "link", 20, y + 34, 18, PRI); T(d, 44, y + 43, "recipetineats.com", 15, PRI, "m", "lm")
    icon(img, "open_in_new", 176, y + 35, 16, PRI)
    y += 72
    x = 20
    for lab, ic in [("Serves 4", "restaurant"), ("45 min", "schedule"), ("Dinner", "sell")]:
        x = chip(d, x, y, lab, False, img, ic)
    y += 52
    R(d, 16, y, 380, 48, 24, C_HI)
    R(d, 20, y + 4, 186, 40, 20, SEC_C); T(d, 113, y + 24, "Ingredients", 15, ON, "m", "mm")
    T(d, 300, y + 24, "Steps", 15, VAR, "m", "mm")
    y += 64
    R(d, 16, y, 380, 40, 20, C)
    icon(img, "remove", 28, y + 8, 24, ON); T(d, 206, y + 20, "4 servings", 15, ON, "m", "mm"); icon(img, "add", 360, y + 8, 24, ON)
    y += 56
    for i, ing in enumerate(["800 g chicken thighs, cut into pieces", "1 cup plain yoghurt",
                             "2 tbsp garam masala", "1 tbsp grated ginger", "4 garlic cloves, minced",
                             "400 g crushed tomatoes", "1 cup cream"]):
        if y > H - 120: break
        if i < 2:
            R(d, 20, y, 20, 20, 3, PRI); icon(img, "check", 21, y + 1, 18, ONPRI)
            T(d, 56, y + 10, ing, 16, VAR, anchor="lm")
            d.line([56 * K, (y + 10) * K, (56 + tw(ing, 16)) * K, (y + 10) * K], fill=VAR, width=K)
        else:
            R(d, 20, y, 20, 20, 3, None, VAR); T(d, 56, y + 10, ing, 16, ON, anchor="lm")
        y += 40
    # original card
    R(d, 16, H - 112, 380, 72, 16, C)
    icon(img, "description", 32, H - 88, 24, VAR)
    T(d, 68, H - 94, "Original", 16, ON); T(d, 68, H - 72, "The page as it was saved, 11 Dec 2026", 13, VAR)
    icon(img, "chevron_right", 364, H - 88, 24, VAR)
    return img


# ---------- 5. Backup ----------
def toggle(d, x, y, on):
    R(d, x, y, 52, 32, 16, PRI if on else None, None if on else (142, 145, 143))
    if on:
        d.ellipse([(x + 24) * K, (y + 4) * K, (x + 48) * K, (y + 28) * K], fill=ONPRI)
    else:
        d.ellipse([(x + 8) * K, (y + 8) * K, (x + 24) * K, (y + 24) * K], fill=(142, 145, 143))

def backup():
    img, d = screen()
    icon(img, "arrow_back", 16, 54, 24, ON)
    T(d, 24, 104, "Backup", 32, ON)
    wrap(d, 20, 158, "Backing up to you@gmail.com. Only you can see your backup.", 372, 15, VAR)
    y = 212
    R(d, 16, y, 380, 334, 20, C)
    T(d, 36, y + 20, "Backup", 18, ON, "m")
    T(d, 36, y + 46, "Last backup: 12 Dec 2026, 09:14 · 24 recipes", 13, VAR)
    R(d, 36, y + 74, 140, 40, 20, PRI); T(d, 106, y + 94, "Back up now", 15, ONPRI, "m", "mm")
    R(d, 186, y + 74, 104, 40, 20, None, (142, 145, 143)); T(d, 238, y + 94, "Restore…", 15, ON, "m", "mm")
    d.line([36 * K, (y + 134) * K, 376 * K, (y + 134) * K], fill=OUTV, width=K)
    rows = [("Back up automatically", "Once a day when online", True),
            ("Back up pictures and originals", "Photos, screenshots and PDFs too", True),
            ("Only on Wi-Fi", "Pictures wait for Wi-Fi", False)]
    yy = y + 148
    for t, sub, on in rows:
        T(d, 36, yy, t, 16, ON); T(d, 36, yy + 24, sub, 13, VAR)
        toggle(d, 324, yy + 6, on); yy += 60
    # storage
    y = 562
    R(d, 16, y, 380, 300, 20, C)
    T(d, 36, y + 20, "Storage", 18, ON, "m")
    T(d, 36, y + 52, "On this phone", 14, ON, "m")
    bx, bw = 36, 340
    parts = [(.10, (66, 133, 244)), (.22, (255, 179, 0)), (.08, (216, 27, 96)), (.60, (95, 99, 104))]
    for frac, col in parts:
        w = bw * frac
        d.rectangle([bx * K, (y + 78) * K, (bx + w) * K, (y + 88) * K], fill=col); bx += w + 2
    keys = [((66, 133, 244), "Recipes", "2 MB"), ((255, 179, 0), "Pictures", "41 MB"), ((216, 27, 96), "Originals (PDFs, pages)", "15 MB")]
    yy = y + 102
    for col, t, v in keys:
        d.ellipse([36 * K, (yy + 4) * K, 46 * K, (yy + 14) * K], fill=col)
        T(d, 56, yy, t, 14, ON); T(d, 376, yy, v, 14, VAR, anchor="ra"); yy += 24
    T(d, 36, yy + 8, "In your backup", 14, ON, "m")
    R(d, 36, yy + 36, 340, 10, 5, C_HIST); R(d, 36, yy + 36, 20, 10, 5, (66, 133, 244))
    T(d, 36, yy + 58, "About 52 MB of the free 1 GB", 14, VAR)
    return img

shots = [("Recipes", library()), ("Add a recipe", add_sheet()), ("After sharing a link", review()),
         ("A recipe", recipe()), ("Backup (from the profile button)", backup())]
pad, lab = 40, 90
out = Image.new("RGB", (len(shots) * (W * K + pad) + pad, H * K + lab + pad), (245, 246, 248))
od = ImageDraw.Draw(out)
for i, (t, im) in enumerate(shots):
    x = pad + i * (W * K + pad)
    od.text((x, 30), t, font=ImageFont.truetype(FONT_SB, 40 if len(t) < 24 else 34), fill=(30, 30, 30))
    out.paste(im.convert("RGB"), (x, lab))
out = out.resize((2800, out.height * 2800 // out.width), Image.LANCZOS)
out.save("cookbook-recipes-1.0-mockup.png")
print(out.size)
