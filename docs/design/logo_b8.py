"""Logo B8: the user's reference (2026-12-12): a green cookbook seen at an angle, pages fanned, red bookmark,
cream fork and spoon. Drawn in 1024-unit coordinates, then fitted into the 108 dp adaptive canvas (safe circle r=33).
"""
import io, sys
import cairosvg
from PIL import Image, ImageDraw, ImageFont

BG = "#1E1F20"
GREEN, GREEN_DARK, GREEN_EDGE = "#4CAF50", "#3E9442", "#2E7D32"
CREAM, PAGE, PAGE_LINE = "#FBF3E0", "#FBF1DD", "#E9C9A0"
RED = "#E53935"

FORK = ('<path d="M0,0 h2.4 v11 h1.4 v-11 h2.4 v11 h1.4 v-11 h2.4 v13 a5.5,5.5 0 0 1 -3.6,5.2 v20.8 a2,2 0 0 1 -4,0 '
        'v-20.8 a5.5,5.5 0 0 1 -3.4,-5.2 Z"/>')
SPOON = '<ellipse cx="0" cy="8.5" rx="6.4" ry="8.5"/><rect x="-2" y="14" width="4" height="27" rx="2"/>'

def book():
    out = []
    # Bookmark first, so it comes out from under the cover.
    out.append(f'<path fill="{RED}" d="M572,836 L638,848 L638,890 L605,868 L572,882 Z"/>')
    # Page block: the top wedge between the boards and the fanned right edge.
    out.append(f'<path fill="{PAGE}" d="M332,272 L686,158 L738,220 L738,752 L694,830 L694,330 L332,292 Z"/>')
    lines = []
    for t in range(7):
        x, ytop, ybot = 692 + 7.5 * t, 162 + 9.5 * t, 830 - 12.5 * t
        lines.append(f'M{336 + t * 1.5},{282 + t * 2.2} L{x},{ytop} L{x},{ybot}')
    out.append(f'<path fill="none" stroke="{PAGE_LINE}" stroke-width="5" stroke-linejoin="round" d="{" ".join(lines)}"/>')
    # Back board and spine, one piece: rounded spine on the left, thin board along the top.
    out.append(f'<path fill="{GREEN}" d="M332,292 L332,778 Q290,778 290,748 L290,274 Q290,236 326,228 '
               f'L682,134 L690,156 L342,268 Z"/>')
    # Front cover, its board edge on the right, and the hinge.
    out.append(f'<path fill="{GREEN}" d="M332,292 L690,330 L690,858 L332,778 Z"/>')
    out.append(f'<path fill="{GREEN_EDGE}" d="M690,330 L699,324 L699,852 L690,858 Z"/>')
    out.append(f'<path fill="{GREEN_DARK}" d="M332,292 L350,294 L350,782 L332,778 Z"/>')
    # Fork and spoon (the same shapes as B7), centred on the cover.
    k = 8.2
    out.append(f'<g fill="{CREAM}"><g transform="translate(405,398) scale({k})">{FORK}</g>'
               f'<g transform="translate(572,400) scale({k})">{SPOON}</g></g>')
    return "".join(out)

def svg(size, k=0.76):
    # 1024-unit drawing → 108 canvas, scaled about the centre so it sits in the safe circle.
    body = f'<g transform="translate(54,54) scale({108 / 1024 * k}) translate(-512,-512)">{book()}</g>'
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 108 108">'
            f'<rect width="108" height="108" fill="{BG}"/>{body}</svg>')

def png(size):
    return Image.open(io.BytesIO(cairosvg.svg2png(bytestring=svg(size).encode()))).convert("RGBA")

open("logo_B8.svg", "w").write(svg(108))
ref = Image.open(sys.argv[1]).convert("RGB") if len(sys.argv) > 1 else None

F = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-SemiBold.otf", 36)
Fs = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 24)
sheet = Image.new("RGB", (1560, 600), (245, 246, 248)); d = ImageDraw.Draw(sheet)
if ref:
    d.text((40, 24), "Your reference", font=F, fill=(30, 30, 30))
    sheet.paste(ref.resize((400, 400), Image.LANCZOS), (40, 90))
d.text((480, 24), "B8 · as the app icon", font=F, fill=(30, 30, 30))
full = png(864)
safe = full.crop((168, 168, 696, 696)).resize((400, 400), Image.LANCZOS)
m = Image.new("L", safe.size, 0); ImageDraw.Draw(m).rounded_rectangle([0, 0, 399, 399], 92, fill=255)
sheet.paste(safe, (480, 90), m)
circ = full.crop((144, 144, 720, 720))
for j, (bg, fg, lab) in enumerate([((40, 42, 44), (230, 230, 230), "Dark home screen"),
                                   ((232, 234, 237), (40, 40, 40), "Light home screen")]):
    x, y = 920, 90 + j * 210
    d.rounded_rectangle([x, y, x + 600, y + 190], 24, fill=bg)
    for size, cx in [(150, x + 100), (96, x + 250), (64, x + 360)]:
        c = circ.resize((size, size), Image.LANCZOS)
        mc = Image.new("L", c.size, 0); ImageDraw.Draw(mc).ellipse([0, 0, size - 1, size - 1], fill=255)
        sheet.paste(c, (cx - size // 2, y + 95 - size // 2), mc)
    d.text((x + 410, y + 80), "Cookbook", font=Fs, fill=fg)
    d.text((x + 410, y + 110), lab, font=ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 18), fill=(140, 140, 140))
sheet.save("logo-b8.png")
print(sheet.size)
