"""Usage from repo root: python3 tools/generate_icon.py app/src/main/res /tmp/icon-preview

Generates the VIDURYS launcher icon as Android VectorDrawables + an SVG preview.

Usage: python3 gen.py <res_dir> <preview_dir>
"""
import os
import sys

RES, PREV = sys.argv[1], sys.argv[2]

NIGHT = "#0B0B12"
LIME = "#C6FF00"
CYAN = "#00E5FF"
YELLOW = "#FFD23F"
SEAT = "#24173F"
SEAT_MID = "#33225A"
SWEAT = "#E6FCFF"


def circle(cx, cy, r):
    return f"M{cx - r},{cy} a{r},{r} 0 1,0 {2 * r},0 a{r},{r} 0 1,0 {-2 * r},0 Z"


def ellipse(cx, cy, rx, ry):
    return f"M{cx - rx},{cy} a{rx},{ry} 0 1,0 {2 * rx},0 a{rx},{ry} 0 1,0 {-2 * rx},0 Z"


def rrect(x, y, w, h, r):
    return (f"M{x + r},{y} h{w - 2 * r} a{r},{r} 0 0,1 {r},{r} v{h - 2 * r} "
            f"a{r},{r} 0 0,1 {-r},{r} h{-(w - 2 * r)} a{r},{r} 0 0,1 {-r},{-r} "
            f"v{-(h - 2 * r)} a{r},{r} 0 0,1 {r},{-r} Z")


# (path, fill, stroke, strokeWidth)
def fill(d, c):
    return (d, c, None, 0)


def line(d, c, w=1.6):
    return (d, None, c, w)


def cool_kid(cx, color, smirk_dir):
    """Kid by the window: big, relaxed, sunglasses, smirk."""
    s = smirk_dir
    return [
        fill(circle(cx, 52, 10), color),
        fill(rrect(cx - 9, 48, 8, 5, 2.2), NIGHT),          # left lens
        fill(rrect(cx + 1, 48, 8, 5, 2.2), NIGHT),          # right lens
        line(f"M{cx - 1},49.5 L{cx + 1},49.5", NIGHT, 1.4),  # bridge
        line(f"M{cx - 4 * s},57 Q{cx},{60} {cx + 5 * s},55.5", NIGHT, 1.7),  # smirk
    ]


FOREGROUND = [
    # seat backs (middle one squeezed and narrower)
    fill(rrect(20, 34, 24, 50, 6), SEAT),
    fill(rrect(64, 34, 24, 50, 6), SEAT),
    fill(rrect(45, 38, 18, 46, 5), SEAT_MID),
    # bench
    fill(rrect(18, 78, 72, 10, 5), NIGHT),
    # middle kid's skinny squeezed body
    fill(ellipse(54, 73, 6, 8), YELLOW),
    # window kids' wide bodies + elbows poking into the middle
    fill(ellipse(31, 73, 13, 9), LIME),
    fill(ellipse(77, 73, 13, 9), CYAN),
    fill("M41,66 L51,69.5 L42,74 Z", LIME),
    fill("M67,66 L57,69.5 L66,74 Z", CYAN),
    # window kids
    *cool_kid(32, LIME, 1),
    *cool_kid(76, CYAN, -1),
    # middle kid: squished head, >< eyes, open mouth, sweat
    fill(ellipse(54, 55, 6.5, 9.5), YELLOW),
    line("M50.2,50.8 L52.8,52.6 L50.2,54.4", NIGHT, 1.5),
    line("M57.8,50.8 L55.2,52.6 L57.8,54.4", NIGHT, 1.5),
    fill(ellipse(54, 59.8, 2.1, 2.7), NIGHT),
    fill("M62.5,41.5 q2.4,3.4 0,5.2 q-2.4,-1.8 0,-5.2 Z", SWEAT),
    fill("M45.6,45 q2,2.8 0,4.3 q-2,-1.5 0,-4.3 Z", SWEAT),
    # squeeze marks
    line("M44.5,42 L47,44.5", "#FFFFFF", 1.3),
    line("M63.5,42 L61,44.5", "#FFFFFF", 1.3),
]

# Monochrome (themed icons): silhouettes only; glasses/eyes cut out with evenOdd
MONO = [
    (circle(32, 52, 10) + rrect(23, 48, 8, 5, 2.2) + rrect(33, 48, 8, 5, 2.2), "#FFFFFF", None, 0, True),
    (circle(76, 52, 10) + rrect(67, 48, 8, 5, 2.2) + rrect(77, 48, 8, 5, 2.2), "#FFFFFF", None, 0, True),
    (ellipse(54, 55, 6.5, 9.5) + ellipse(54, 59.8, 2.1, 2.7), "#FFFFFF", None, 0, True),
    (ellipse(31, 74, 13, 8) + ellipse(77, 74, 13, 8) + ellipse(54, 74, 6, 8), "#FFFFFF", None, 0, False),
    ("M62.5,41.5 q2.4,3.4 0,5.2 q-2.4,-1.8 0,-5.2 Z", "#FFFFFF", None, 0, False),
]

# 24dp status-bar icon: three heads (squished middle one) on a bench
NOTIF = [
    (circle(5.5, 10, 3.3) + circle(18.5, 10, 3.3) + ellipse(12, 10.5, 2.2, 3.2) + rrect(1.5, 15.5, 21, 5, 2.5), "#FFFFFF", None, 0, False),
    ("M15.6,4 q1.1,1.6 0,2.5 q-1.1,-0.9 0,-2.5 Z", "#FFFFFF", None, 0, False),
]


def vd_path(d, fill_c, stroke, sw, even_odd=False):
    attrs = [f'android:pathData="{d}"']
    if fill_c:
        attrs.append(f'android:fillColor="{fill_c}"')
    if stroke:
        attrs += [f'android:strokeColor="{stroke}"', f'android:strokeWidth="{sw}"',
                  'android:strokeLineCap="round"', 'android:strokeLineJoin="round"']
    if even_odd:
        attrs.append('android:fillType="evenOdd"')
    return "    <path\n        " + "\n        ".join(attrs) + " />\n"


def vector(paths, size=108, comment=""):
    body = "".join(vd_path(*(p if len(p) == 5 else (*p, False))) for p in paths)
    return (f'<?xml version="1.0" encoding="utf-8"?>\n<!-- {comment} -->\n'
            f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{size}dp"\n    android:height="{size}dp"\n'
            f'    android:viewportWidth="{size}"\n    android:viewportHeight="{size}">\n{body}</vector>\n')


BACKGROUND = '''<?xml version="1.0" encoding="utf-8"?>
<!-- VIDURYS ikonos fonas: neoninis gradientas (app'o HotPink → Grape → Cyan) -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="0"
                android:endX="108"
                android:endY="108">
                <item android:offset="0" android:color="#FFFF2E93" />
                <item android:offset="0.55" android:color="#FF8B5CF6" />
                <item android:offset="1" android:color="#FF00B8D4" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
'''

ADAPTIVE = '''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
'''


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        f.write(text)


write(f"{RES}/drawable/ic_launcher_background.xml", BACKGROUND)
write(f"{RES}/drawable/ic_launcher_foreground.xml",
      vector(FOREGROUND, comment="Galinė sėdynė: du kieti vaikai prie langų ir suspaustas vargšelis viduryje"))
write(f"{RES}/drawable/ic_launcher_monochrome.xml", vector(MONO, comment="Android 13+ themed icon"))
write(f"{RES}/drawable/ic_notification.xml", vector(NOTIF, size=24, comment="Notifikacijų ikona (vienspalvė)"))
write(f"{RES}/mipmap-anydpi-v26/ic_launcher.xml", ADAPTIVE)
write(f"{RES}/mipmap-anydpi-v26/ic_launcher_round.xml", ADAPTIVE)


# ---------------- SVG preview ----------------
def svg_paths(paths):
    out = []
    for p in paths:
        d, f, st, sw = p[:4]
        eo = len(p) == 5 and p[4]
        attrs = f'd="{d}" fill="{f or "none"}"'
        if st:
            attrs += f' stroke="{st}" stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round"'
        if eo:
            attrs += ' fill-rule="evenodd"'
        out.append(f"<path {attrs}/>")
    return "".join(out)


def icon_svg(mask, fg=FOREGROUND, bg=True, size=216):
    clip = {"circle": '<circle cx="54" cy="54" r="36"/>',
            "squircle": '<rect x="18" y="18" width="72" height="72" rx="22"/>',
            "square": '<rect x="18" y="18" width="72" height="72" rx="8"/>'}[mask]
    grad = ('<defs><linearGradient id="g{mask}" x1="0" y1="0" x2="1" y2="1">'
            '<stop offset="0" stop-color="#FF2E93"/><stop offset="0.55" stop-color="#8B5CF6"/>'
            f'<stop offset="1" stop-color="#00B8D4"/></linearGradient><clipPath id="m{mask}">{clip}</clipPath></defs>')
    back = '<rect width="108" height="108" fill="url(#g{mask})"/>' if bg else '<rect width="108" height="108" fill="#3A3A4A"/>'
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="18 18 72 72">'
            f'{grad}<g clip-path="url(#m{mask})">{back}{svg_paths(fg)}</g></svg>')


os.makedirs(PREV, exist_ok=True)
html = ('<html><body style="margin:0;background:#1b1b24;display:flex;gap:28px;padding:28px;align-items:center;'
        'font-family:sans-serif;color:#ccc">'
        + "".join(f'<div style="text-align:center">{icon_svg(m)}<div>{m}</div></div>' for m in ["circle", "squircle", "square"])
        + f'<div style="text-align:center">{icon_svg("circle", MONO, bg=False)}<div>themed</div></div>'
        + f'<div style="text-align:center"><div style="background:#333;padding:10px;border-radius:8px">'
          f'<svg width="72" height="72" viewBox="0 0 24 24">{svg_paths(NOTIF)}</svg></div><div>notif.</div></div>'
        + "</body></html>")
with open(f"{PREV}/preview.html", "w") as f:
    f.write(html)
print("ok")
