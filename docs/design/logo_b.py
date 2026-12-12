"""Variations on logo B (a cookbook cover) for Cookbook Recipes. 108 dp adaptive canvas, safe circle r=33."""
import io
import cairosvg
from PIL import Image, ImageDraw, ImageFont

BG = "#1E1F20"
CREAM = "#FFF3D6"
SH = 'fill="#000000" fill-opacity="0.22"'

def shadow(el):
    return f'<g transform="translate(1.2,1.6)" {SH}>{el}</g>'

def cover(color, spine, ribbon="#FFC107", ribbon_x=66, pages=False):
    """A book standing upright: optional page edges on the right, a ribbon out of the bottom, a darker spine."""
    out = shadow('<rect x="28" y="22" width="52" height="64" rx="6"/>')
    out += f'<path fill="{ribbon}" d="M{ribbon_x},78 h8 v14 l-4,-3.5 l-4,3.5 Z"/>'
    if pages:
        out += f'<rect fill="{CREAM}" x="30" y="25" width="52" height="60" rx="5"/>'
        out += '<g fill="#E2CB98"><rect x="76" y="30" width="5" height="1.2"/><rect x="76" y="40" width="5" height="1.2"/>' \
               '<rect x="76" y="50" width="5" height="1.2"/><rect x="76" y="60" width="5" height="1.2"/><rect x="76" y="70" width="5" height="1.2"/></g>'
    out += f'<rect fill="{color}" x="28" y="22" width="{48 if pages else 52}" height="64" rx="6"/>'
    out += f'<path fill="{spine}" d="M34,22 h4 v64 h-4 Z"/>'
    return out

FORK = ('<path d="M0,0 h2.4 v11 h1.4 v-11 h2.4 v11 h1.4 v-11 h2.4 v13 a5.5,5.5 0 0 1 -3.6,5.2 v20.8 a2,2 0 0 1 -4,0 '
        'v-20.8 a5.5,5.5 0 0 1 -3.4,-5.2 Z"/>')
SPOON = '<path d="M5.5,0 a5.5,8.5 0 0 1 0,17 v24 a2,2 0 0 1 -4,0 v-24 a5.5,8.5 0 0 1 4,-17 Z" transform="translate(-1.5,0)"/>'
WHISK = ('<g fill="none" stroke-width="2.2" stroke-linecap="round">'
         '<path d="M-2,26 C-16,14 -14,-2 0,-2 C14,-2 16,14 2,26"/><path d="M-1.5,26 C-8,14 -7,0 0,0 C7,0 8,14 1.5,26"/>'
         '<path d="M0,0 V26"/></g><rect x="-3" y="25" width="6" height="18" rx="3"/>')
HAT = ('<path d="M-12,8 a7,7 0 0 1 6,-11 a8,8 0 0 1 12,0 a7,7 0 0 1 6,11 v8 h-24 Z"/>'
       '<rect x="-12" y="18" width="24" height="5" rx="1.5"/>')
POT = ('<path d="M-14,8 h28 v12 a6,6 0 0 1 -6,6 h-16 a6,6 0 0 1 -6,-6 Z"/><rect x="-17" y="6" width="34" height="4" rx="2"/>'
       '<rect x="-4" y="1" width="8" height="4" rx="2"/>')
STEAM = ('<g fill="none" stroke-width="2.6" stroke-linecap="round"><path d="M-7,-4 c-2.5,-2.5 2.5,-5 0,-8"/>'
         '<path d="M0,-6 c-2.5,-2.5 2.5,-5 0,-8"/><path d="M7,-4 c-2.5,-2.5 2.5,-5 0,-8"/></g>')

def at(x, y, el, fill=CREAM, k=1, stroke=False):
    paint = f'stroke="{fill}"' if stroke else f'fill="{fill}"'
    return f'<g transform="translate({x},{y}) scale({k})" {paint}>{el}</g>'

opts = []
# 1. Original B, kept for comparison.
opts.append(("B · Original", cover("#E53935", "#B71C1C") + at(50, 34, FORK) + at(66, 33, SPOON)))
# 2. Cream label on the cover with the fork and spoon, page edges showing.
opts.append(("B2 · Label & pages", cover("#E53935", "#B71C1C", pages=True)
             + f'<rect fill="{CREAM}" x="42" y="31" width="28" height="46" rx="4"/>'
             + at(46.5, 37, FORK, "#E53935", .85) + at(60.5, 36, SPOON, "#E53935", .85)))
# 3. Teal cover, whisk.
opts.append(("B3 · Teal, whisk", cover("#00897B", "#00695C", ribbon="#FF7043") + at(57, 32, WHISK, CREAM, stroke=True) + at(57, 32, '<rect x="-3" y="25" width="6" height="18" rx="3"/>', CREAM)))
# 4. Amber cover, chef's hat.
opts.append(("B4 · Amber, chef's hat", cover("#FFB300", "#E08E00", ribbon="#E53935")
             + at(57, 44, HAT, "#FFFFFF", 1.25)
             + '<g fill="#7A4A00"><rect x="45" y="72" width="24" height="2.6" rx="1.3"/><rect x="49" y="77" width="16" height="2.6" rx="1.3"/></g>'))
# 5. Green cover, steaming pot.
opts.append(("B5 · Green, pot", cover("#43A047", "#2E7D32", ribbon="#FFC107")
             + at(57, 52, POT, CREAM, 1.05) + at(57, 46, STEAM, "#FFC107", 1.05, stroke=True)))
# 6. Two books stacked: red cookbook in front of a teal one.
back = shadow('<rect x="36" y="18" width="44" height="58" rx="5"/>') + \
       '<rect fill="#00897B" x="36" y="18" width="44" height="58" rx="5"/><path fill="#00695C" d="M41,18 h3.5 v58 h-3.5 Z"/>'
front = ('<g transform="translate(-6,10) scale(.86) translate(9,6)">' + cover("#E53935", "#B71C1C")
         + at(50, 34, FORK) + at(66, 33, SPOON) + '</g>')
opts.append(("B6 · Two cookbooks", back + front))

# 7. B5's green cover with B's cream fork and spoon and a red ribbon (user, 2026-12-12).
opts.append(("B7 · Green, fork & spoon", cover("#43A047", "#2E7D32", ribbon="#E53935") + at(46, 34, FORK) + at(62.5, 33, SPOON)))

def fit(body, k):
    return f'<g transform="translate(54,54) scale({k}) translate(-54,-54)">{body}</g>'

def svg(body, size):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 108 108">'
            f'<rect width="108" height="108" fill="{BG}"/>{body}</svg>')

def png(body, size):
    return Image.open(io.BytesIO(cairosvg.svg2png(bytestring=svg(body, size).encode()))).convert("RGBA")

F = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-SemiBold.otf", 36)
Fs = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 22)
cw, chh = 560, 470
sheet = Image.new("RGB", (cw * 3 + 40, chh * 3 + 30), (245, 246, 248))
d = ImageDraw.Draw(sheet)
for i, (name, body) in enumerate(opts):
    body = fit(body, .74)
    open(f"logo_{name.split(' ')[0]}.svg", "w").write(svg(body, 108))
    x, y = 40 + (i % 3) * cw, 20 + (i // 3) * chh
    d.text((x, y), name, font=F, fill=(30, 30, 30))
    full = png(body, 432)
    safe = full.crop((84, 84, 348, 348)).resize((280, 280), Image.LANCZOS)
    m = Image.new("L", safe.size, 0); ImageDraw.Draw(m).rounded_rectangle([0, 0, 279, 279], 64, fill=255)
    sheet.paste(safe, (x, y + 60), m)
    circ = full.crop((72, 72, 360, 360)).resize((130, 130), Image.LANCZOS)
    mc = Image.new("L", circ.size, 0); ImageDraw.Draw(mc).ellipse([0, 0, 129, 129], fill=255)
    sheet.paste(circ, (x + 300, y + 60), mc)
    d.text((x + 300, y + 198), "Launcher", font=Fs, fill=(90, 90, 90))
    small = circ.resize((64, 64), Image.LANCZOS)
    d.rounded_rectangle([x + 300, y + 240, x + 480, y + 340], 18, fill=(40, 42, 44))
    sheet.paste(small, (x + 358, y + 252), mc.resize((64, 64), Image.LANCZOS))
    d.text((x + 390, y + 320), "Cookbook Rec…", font=ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 16),
           fill=(230, 230, 230), anchor="mm")
sheet.save("logo-b-variations.png")
print(sheet.size)

# B7 on its own, larger, with the light and dark home screens.
body = fit(opts[-1][1], .74)
full = png(body, 864)
one = Image.new("RGB", (1400, 560), (245, 246, 248)); d = ImageDraw.Draw(one)
d.text((40, 24), "B7 · Green cookbook, fork & spoon, red ribbon", font=F, fill=(30, 30, 30))
safe = full.crop((168, 168, 696, 696)).resize((400, 400), Image.LANCZOS)
m = Image.new("L", safe.size, 0); ImageDraw.Draw(m).rounded_rectangle([0, 0, 399, 399], 92, fill=255)
one.paste(safe, (40, 100), m)
circ = full.crop((144, 144, 720, 720))
for j, (bg, fg, lab) in enumerate([((40, 42, 44), (230, 230, 230), "Dark home screen"), ((232, 234, 237), (40, 40, 40), "Light home screen")]):
    x = 480 + j * 450
    d.rounded_rectangle([x, 100, x + 420, 500], 28, fill=bg)
    for k, size in enumerate([180, 96]):
        c = circ.resize((size, size), Image.LANCZOS)
        mc = Image.new("L", c.size, 0); ImageDraw.Draw(mc).ellipse([0, 0, size - 1, size - 1], fill=255)
        cx = x + (120 if k == 0 else 320)
        one.paste(c, (cx - size // 2, 230 - size // 2), mc)
    d.text((x + 210, 380), "Cookbook Recipes", font=ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 30), fill=fg, anchor="mm")
    d.text((x + 210, 440), lab, font=Fs, fill=(140, 140, 140), anchor="mm")
one.save("logo-b7.png")

# Before | after for the centring change.
import cairosvg as _c
def _load(path, size):
    return Image.open(io.BytesIO(_c.svg2png(url=path, output_width=size, output_height=size))).convert("RGBA")
ba = Image.new("RGB", (1000, 560), (245, 246, 248)); d = ImageDraw.Draw(ba)
for j, (lab, path) in enumerate([("Before", "logo_B7_before.svg"), ("After", "logo_B7.svg")]):
    x = 40 + j * 480
    d.text((x, 24), lab, font=F, fill=(30, 30, 30))
    full = _load(path, 864)
    safe = full.crop((168, 168, 696, 696)).resize((300, 300), Image.LANCZOS)
    m = Image.new("L", safe.size, 0); ImageDraw.Draw(m).rounded_rectangle([0, 0, 299, 299], 70, fill=255)
    ba.paste(safe, (x, 90), m)
    c = full.crop((144, 144, 720, 720)).resize((120, 120), Image.LANCZOS)
    mc = Image.new("L", c.size, 0); ImageDraw.Draw(mc).ellipse([0, 0, 119, 119], fill=255)
    d.rounded_rectangle([x, 410, x + 420, 530], 24, fill=(40, 42, 44))
    ba.paste(c, (x + 30, 410), mc)
    ba.paste(c.resize((72, 72), Image.LANCZOS), (x + 190, 434), mc.resize((72, 72), Image.LANCZOS))
    d.text((x + 280, 470), "home screen", font=Fs, fill=(200, 200, 200), anchor="lm")
ba.save("logo-b7-centred.png")
