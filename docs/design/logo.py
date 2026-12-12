"""Three launcher-icon options for Cookbook Recipes, drawn as 108x108 adaptive-icon SVGs (safe zone r=33)."""
import io
import cairosvg
from PIL import Image, ImageDraw, ImageFont

BG = "#1E1F20"
SH = 'fill="#000000" fill-opacity="0.2"'

def shadow(el):  # Mycopi-style drop shadow: the same shape, offset and dark.
    return f'<g transform="translate(1.2,1.6)" {SH}>{el}</g>'

# A: an open cookbook with steam rising from its pages and a red ribbon.
A_book = ('<path d="M54,44 C46,39 35,38 25,40 L25,74 C35,72 46,73 54,78 Z"/>'
          '<path d="M54,44 C62,39 73,38 83,40 L83,74 C73,72 62,73 54,78 Z"/>')
A = f'''
{shadow(A_book)}
<path fill="#FFF3D6" d="M54,44 C46,39 35,38 25,40 L25,74 C35,72 46,73 54,78 Z"/>
<path fill="#F5E2B8" d="M54,44 C62,39 73,38 83,40 L83,74 C73,72 62,73 54,78 Z"/>
<path fill="#E2CB98" d="M53,44 L55,44 L55,78 L53,78 Z"/>
<path fill="#E53935" d="M63,41.5 L69,40.6 L69,84 L66,80.5 L63,84 Z"/>
<g fill="none" stroke="#FF9800" stroke-width="3.6" stroke-linecap="round">
  <path d="M41,34 c-3,-3 3,-6 0,-10"/>
  <path d="M54,32 c-3,-3 3,-6 0,-10"/>
  <path d="M67,34 c-3,-3 3,-6 0,-10"/>
</g>
<g fill="#D9C291"><rect x="31" y="50" width="16" height="2.4" rx="1.2"/><rect x="31" y="56" width="16" height="2.4" rx="1.2"/>
<rect x="31" y="62" width="11" height="2.4" rx="1.2"/></g>
'''

# B: a tomato-red cookbook cover with a cream fork and spoon and an amber bookmark.
B_cover = '<rect x="28" y="22" width="52" height="64" rx="6"/>'
B = f'''
{shadow(B_cover)}
<path fill="#FFC107" d="M66,78 L74,78 L74,92 L70,88.5 L66,92 Z"/>
<rect fill="#E53935" x="28" y="22" width="52" height="64" rx="6"/>
<path fill="#B71C1C" d="M34,22 L38,22 L38,86 L34,86 Z"/>
<g fill="#FFF3D6">
  <path d="M50,34 h2.4 v11 h1.4 v-11 h2.4 v11 h1.4 v-11 h2.4 v13 a5.5,5.5 0 0 1 -3.6,5.2 v20.8 a2,2 0 0 1 -4,0 v-20.8 a5.5,5.5 0 0 1 -3.4,-5.2 Z"/>
  <path d="M68,33 a5.5,8.5 0 0 1 0,17 v24 a2,2 0 0 1 -4,0 v-24 a5.5,8.5 0 0 1 4,-17 Z" transform="translate(2,0)"/>
</g>
'''

# C: a bold C over Mycopi-like food plates (tomato circle, leaf, amber yolk).
C_plate = '<circle cx="54" cy="56" r="27"/>'
C = f'''
<g transform="translate(1.2,1.6)" {SH}><path d="M60,22 C76,26 86,40 84,55 C70,52 60,40 60,22 Z"/></g>
<path fill="#43A047" d="M60,22 C76,26 86,40 84,55 C70,52 60,40 60,22 Z"/>
{shadow(C_plate)}
<circle fill="#E53935" cx="54" cy="56" r="27"/>
<circle fill="#FFC107" cx="70" cy="74" r="10"/>
<path fill="#FFFFFF" d="M66.5,45.5 A15,15 0 1,0 66.5,66.5 L60.8,61.2 A7.4,7.4 0 1,1 60.8,50.8 Z"/>
'''

def svg(body, size, mono=False):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 108 108">'
            f'<rect width="108" height="108" fill="{BG}"/>{body}</svg>')

def png(body, size):
    return Image.open(io.BytesIO(cairosvg.svg2png(bytestring=svg(body, size).encode()))).convert("RGBA")

def fit(body, k):  # scale about the centre so everything sits inside the 66 dp safe circle
    return f'<g transform="translate(54,54) scale({k}) translate(-54,-54)">{body}</g>'
opts = [("A · Open cookbook", fit(A, .86)), ("B · Cookbook cover", fit(B, .74)), ("C · Monogram", fit(C, .86))]
for name, body in opts:
    open(f"logo_{name[0]}.svg", "w").write(svg(body, 108))

# Sheet: each option as the app's icon (rounded square crop of the 66dp safe zone, like apps.json),
# as a circle launcher icon, and small on a home screen row.
F = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-SemiBold.otf", 40)
Fs = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 26)
cell = 560
sheet = Image.new("RGB", (cell * 3 + 40, 760), (245, 246, 248))
d = ImageDraw.Draw(sheet)
for i, (name, body) in enumerate(opts):
    x = 40 + i * cell
    d.text((x, 30), name, font=F, fill=(30, 30, 30))
    full = png(body, 108 * 4)                       # 432 px, the full 108 dp canvas
    safe = full.crop((int(21 * 4), int(21 * 4), int(87 * 4), int(87 * 4))).resize((320, 320), Image.LANCZOS)
    m = Image.new("L", safe.size, 0); ImageDraw.Draw(m).rounded_rectangle([0, 0, 319, 319], 72, fill=255)
    sheet.paste(safe, (x, 100), m)
    circ = full.crop((int(18 * 4), int(18 * 4), int(90 * 4), int(90 * 4))).resize((150, 150), Image.LANCZOS)
    m = Image.new("L", circ.size, 0); ImageDraw.Draw(m).ellipse([0, 0, 149, 149], fill=255)
    sheet.paste(circ, (x + 340, 100), m)
    d.text((x + 340, 262), "Launcher", font=Fs, fill=(90, 90, 90))
    small = circ.resize((96, 96), Image.LANCZOS); ms = m.resize((96, 96), Image.LANCZOS)
    d.rounded_rectangle([x, 450, x + 480, 700], 28, fill=(40, 42, 44))
    sheet.paste(small, (x + 192, 490), ms)
    d.text((x + 240, 610), "Cookbook Recipes", font=Fs, fill=(230, 230, 230), anchor="ma")
    d.text((x + 240, 650), "on a home screen", font=Fs, fill=(150, 150, 150), anchor="ma")
sheet.save("logo-options.png")
print(sheet.size)
