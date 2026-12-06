#!/usr/bin/env python3
"""Builds the SpareBirds logo set ("Clock perch") into docs/brand/.

    pip install fonttools pillow
    python3 docs/brand/build-brand.py           # SVGs, the Android vector, plus PNGs if Chrome is installed

Every SVG is pure paths: the wordmark is outlined from the bundled Alfa Slab One,
so no file depends on a font being installed. The mark is described once as path
primitives and written both as SVG and as an Android vector drawable.
"""
import math, os, shutil, subprocess, tempfile
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
FONTS = os.path.join(ROOT, "android", "app", "src", "main", "res", "font")
SLAB = os.path.join(FONTS, "alfaslabone_regular.ttf")
HIND_BOLD = os.path.join(FONTS, "hind_bold.ttf")
HIND_SEMI = os.path.join(FONTS, "hind_semibold.ttf")

# Brand colours (design/tokens.json)
BOARD, INK, BOARD2 = "#16348A", "#0D2265", "#2A4AA6"
YEL, MUST, TEXT = "#FFC62B", "#E9A800", "#11172A"
WHITE, SOFT = "#FFFFFF", "#DCE3F7"


# ---------------------------------------------------------------- glyph outlines
def outline(text, font, size, tracking=0.0):
    f = TTFont(font)
    s = size / f["head"].unitsPerEm
    cmap, gs, hmtx = f.getBestCmap(), f.getGlyphSet(), f["hmtx"]
    kern = {}
    if "kern" in f:
        for t in f["kern"].kernTables:
            kern.update(getattr(t, "kernTable", {}))
    pen = SVGPathPen(gs, ntos=lambda v: ("%.2f" % v).rstrip("0").rstrip("."))
    names = [cmap[ord(c)] for c in text]
    x = 0.0
    for i, g in enumerate(names):
        gs[g].draw(TransformPen(pen, (s, 0, 0, -s, x, 0)))
        adv = hmtx[g][0] + (kern.get((g, names[i + 1]), 0) if i + 1 < len(names) else 0)
        x += adv * s + (tracking * size if i + 1 < len(names) else 0)
    os2 = f["OS/2"]
    return {"d": pen.getCommands(), "width": x,
            "cap": os2.sCapHeight * s, "descent": -f["hhea"].descent * s}


def text_path(text, font, size, x, y, fill, tracking=0.0):
    o = outline(text, font, size, tracking)
    return f'<path transform="translate({x:.2f} {y:.2f})" d="{o["d"]}" fill="{fill}"/>', o


def n(v):
    return ("%.2f" % v).rstrip("0").rstrip(".")


def circle(cx, cy, r):
    return f"M{n(cx - r)} {n(cy)}a{n(r)} {n(r)} 0 1 0 {n(2 * r)} 0a{n(r)} {n(r)} 0 1 0 {n(-2 * r)} 0Z"


def polar(cx, cy, r, hour):
    a = math.radians(hour * 30 - 90)
    return cx + r * math.cos(a), cy + r * math.sin(a)


def wedge(cx, cy, r, h1, h2):
    x1, y1 = polar(cx, cy, r, h1)
    x2, y2 = polar(cx, cy, r, h2)
    large = 1 if ((h2 - h1) % 12) * 30 > 180 else 0
    return f"M{n(cx)} {n(cy)}L{n(x1)} {n(y1)}A{n(r)} {n(r)} 0 {large} 1 {n(x2)} {n(y2)}Z"


# ---------------------------------------------------------------- the mark as primitives
# A primitive is ("fill", d, colour) or ("stroke", d, colour, width) or ("group", tx, ty, s, [primitives]).
def bird(fill, eye, accent):
    return [
        ("fill", "M9 19L-6 13L2 30Z", fill),                       # tail
        ("fill", circle(19, 22, 13.5), fill),                      # body
        ("fill", circle(31, 11.5, 8.5), fill),                     # head
        ("fill", "M38.5 8L47 12.5L38.5 16Z", fill),                # beak
        ("stroke", "M9.5 21Q17 31 28 24", accent, 3),              # wing
        ("fill", circle(33, 10.5, 2.2), eye),                      # eye
        ("stroke", "M16 35V39M23 35V39", eye, 2.6),                # legs
    ]


def clock(cx=64, cy=80, r=34, ring_w=8, slot_r=25, ticks=True, ring=YEL, shadow=INK,
          slot=BOARD2, hands=YEL, hub=INK, bird_fill=YEL, eye=INK, accent=MUST, bird_s=0.82):
    """A bird perched on a clock; the 10-to-2 wedge is the slot."""
    top = cy - r - ring_w / 2
    hx1, hy1 = polar(cx, cy, slot_r * 0.76, 10)
    hx2, hy2 = polar(cx, cy, slot_r * 0.88, 2)
    p = []
    if shadow:
        p.append(("stroke", circle(cx + 3, cy + 3, r), shadow, ring_w))
    p += [("stroke", circle(cx, cy, r), ring, ring_w),
          ("fill", wedge(cx, cy, slot_r, 10, 2), slot)]
    if ticks:
        for h in (3, 6, 9):
            tx, ty = polar(cx, cy, slot_r - 1, h)
            p.append(("fill", circle(tx, ty, 2.2), ring))
    p += [("stroke", f"M{n(cx)} {n(cy)}L{n(hx1)} {n(hy1)}M{n(cx)} {n(cy)}L{n(hx2)} {n(hy2)}", hands, 5),
          ("fill", circle(cx, cy, 5), hub),
          # feet land on the top of the ring
          ("group", cx - 19 * bird_s, top - 39 * bird_s, bird_s, bird(bird_fill, eye, accent))]
    return p


def on_dark():
    """Primary colourway: yellow clock and bird, for signboard blue and darker."""
    return clock()


def on_light():
    """Blue clock and bird with a yellow painted shadow, like the wordmark on light."""
    return clock(ring=BOARD, shadow=YEL, slot=YEL, hands=BOARD, hub=BOARD,
                 bird_fill=BOARD, eye=YEL, accent=BOARD2)


def on_yellow():
    return clock(ring=BOARD, shadow=None, slot=MUST, hands=BOARD, hub=YEL,
                 bird_fill=BOARD, eye=YEL, accent=BOARD2)


def favicon_prims():
    """Simplified for 16–48 px: thicker ring, bigger bird, no ticks or shadow."""
    return clock(cx=64, cy=80, r=33, ring_w=10, slot_r=24, ticks=False, shadow=None, bird_s=0.95)


# Visible content of the default mark on the 128 grid (crop box for lockups/avatar)
MBOX = (24, 10, 84, 113)  # x, y, w, h


# ---------------------------------------------------------------- writers
def to_svg(prims):
    out = []
    for p in prims:
        if p[0] == "fill":
            out.append(f'<path d="{p[1]}" fill="{p[2]}"/>')
        elif p[0] == "stroke":
            out.append(f'<path d="{p[1]}" fill="none" stroke="{p[2]}" stroke-width="{p[3]}" stroke-linecap="round"/>')
        else:
            _, tx, ty, s, kids = p
            out.append(f'<g transform="translate({n(tx)} {n(ty)}) scale({n(s)})">{to_svg(kids)}</g>')
    return "".join(out)


def to_vector(prims, indent="        "):
    out = []
    for p in prims:
        if p[0] == "fill":
            out.append(f'{indent}<path android:fillColor="{p[2]}" android:pathData="{p[1]}" />')
        elif p[0] == "stroke":
            out.append(f'{indent}<path android:strokeColor="{p[2]}" android:strokeWidth="{p[3]}" '
                       f'android:strokeLineCap="round" android:pathData="{p[1]}" />')
        else:
            _, tx, ty, s, kids = p
            out.append(f'{indent}<group android:translateX="{n(tx)}" android:translateY="{n(ty)}" '
                       f'android:scaleX="{n(s)}" android:scaleY="{n(s)}">')
            out.append(to_vector(kids, indent + "    "))
            out.append(f"{indent}</group>")
    return "\n".join(out)


def mono(color, mid):
    """One colour. Hub, eye, wing and hands are knocked out (transparent)."""
    solid, holes = [], []
    def walk(prims, into_holes=False, tf=""):
        for p in prims:
            if p[0] == "group":
                _, tx, ty, s, kids = p
                walk(kids, into_holes, tf + f"translate({n(tx)} {n(ty)}) scale({n(s)}) ")
                continue
            kind, d, colour = p[0], p[1], p[2]
            # knock out: hub and eye (ink fills), the wing (mustard stroke) and the clock hands
            hole = ((kind == "fill" and colour == INK) or (kind == "stroke" and colour == MUST)
                    or (kind == "stroke" and d.startswith("M64 80")))
            el = (f'<path d="{d}" fill="none" stroke="{{c}}" stroke-width="{p[3]}" stroke-linecap="round"/>'
                  if kind == "stroke" else f'<path d="{d}" fill="{{c}}"/>')
            if tf:
                el = f'<g transform="{tf.strip()}">{el}</g>'
            (holes if hole else solid).append(el)
    walk(clock(shadow=None))
    body = "".join(solid)
    return (f'<defs><mask id="{mid}" maskUnits="userSpaceOnUse" x="0" y="0" width="128" height="128">'
            f'{body.replace("{c}", "#fff")}{"".join(holes).replace("{c}", "#000")}</mask></defs>'
            f'<rect width="128" height="128" fill="{color}" mask="url(#{mid})"/>')


# ---------------------------------------------------------------- wordmark + lockups
WM = outline("SpareBirds", SLAB, 100, 0.01)
SHADOW_OFF = 4.5


def wordmark_body(fill, shadow):
    top = WM["cap"] + 4
    return (f'<g transform="translate(1 {top:.2f})">'
            f'<path transform="translate({SHADOW_OFF} {SHADOW_OFF})" d="{WM["d"]}" fill="{shadow}"/>'
            f'<path d="{WM["d"]}" fill="{fill}"/></g>')


WM_W = WM["width"] + SHADOW_OFF + 2
WM_H = WM["cap"] + WM["descent"] * 0.75 + SHADOW_OFF + 8


def horizontal(mark_svg, fill, shadow, gap=24):
    mx, my, mw, mh = MBOX
    s = 2.1 * WM["cap"] / mh                  # mark ≈ 2.1 × cap height
    W, H = mw * s + gap + WM_W, max(mh * s, WM_H)
    oy = (H - mh * s) / 2
    wy = oy + mh * s - (WM["cap"] + 4) - 10   # baseline near the clock's lower edge
    body = (f'<g transform="translate({-mx * s:.2f} {oy - my * s:.2f}) scale({s:.4f})">{mark_svg}</g>'
            f'<g transform="translate({mw * s + gap:.2f} {wy:.2f})">{wordmark_body(fill, shadow)}</g>')
    return W, max(H, wy + WM_H), body


def svg(w, h, body, title="SpareBirds"):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w:.2f} {h:.2f}" width="{w:.0f}" height="{h:.0f}" '
            f'role="img" aria-label="{title}"><title>{title}</title>{body}</svg>\n')


# ---------------------------------------------------------------- social images
def og_image():
    W, H = 1200, 630
    hw, hh, hbody = horizontal(to_svg(on_dark()), YEL, INK)
    s = 132 / hh
    tag, _ = text_path("Your spare hours, booked.", HIND_BOLD, 64, 72, 360, WHITE)
    sub, _ = text_path("Weekend and time-slot work in Delhi NCR, and online.", HIND_SEMI, 30, 72, 414, SOFT)
    bx, by, bh = 72, 470, 96
    board_txt, o = text_path("SAT 10 AM – 2 PM", SLAB, 44, bx + 28, by + 64, YEL, 0.01)
    bw = o["width"] + 56 + SHADOW_OFF
    meta, _ = text_path("₹600 · Wedding crew · Saket", HIND_SEMI, 30, bx + bw + 28, by + 60, SOFT)
    body = (f'<rect width="{W}" height="{H}" fill="{BOARD}"/>'
            f'<circle cx="1110" cy="40" r="260" fill="{BOARD2}" opacity=".45"/>'
            f'<g transform="translate(72 60) scale({s:.4f})">{hbody}</g>'
            f'{tag}{sub}'
            f'<rect x="{bx + 4}" y="{by + 4}" width="{bw:.1f}" height="{bh}" rx="12" fill="{INK}"/>'
            f'<rect x="{bx}" y="{by}" width="{bw:.1f}" height="{bh}" rx="12" fill="{BOARD2}"/>'
            f'<g transform="translate(2.5 2.5)">{board_txt.replace(YEL, INK)}</g>{board_txt}{meta}')
    return W, H, body


def avatar():
    S = 800
    mx, my, mw, mh = MBOX
    s = 520 / mh
    return S, S, (f'<rect width="{S}" height="{S}" fill="{BOARD}"/>'
                  f'<g transform="translate({(S - mw * s) / 2 - mx * s:.2f} {(S - mh * s) / 2 - my * s:.2f}) scale({s:.4f})">'
                  f'{to_svg(on_dark())}</g>')


def android_foreground():
    """Adaptive-icon foreground (108 dp); content kept inside the 66 dp safe circle. Background = @color/board."""
    mx, my, mw, mh = MBOX
    s = 0.58
    tx, ty = 54 - (mx + mw / 2) * s, 54 - (my + mh / 2) * s
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<!-- SpareBirds "Clock perch": a bird perched on a clock; the 10-to-2 wedge is the slot.\n'
            '     Generated by docs/brand/build-brand.py. Sits on @color/board (signboard blue). -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp" android:height="108dp"\n'
            '    android:viewportWidth="108" android:viewportHeight="108">\n'
            f'    <group android:translateX="{n(tx)}" android:translateY="{n(ty)}" android:scaleX="{s}" android:scaleY="{s}">\n'
            f'{to_vector(on_dark())}\n'
            '    </group>\n'
            '</vector>\n')


# ---------------------------------------------------------------- build
def main():
    def tile(c, rx=0):
        corner = f' rx="{rx}"' if rx else ""
        return f'<rect width="128" height="128"{corner} fill="{c}"/>'
    files = {
        # Marks
        "logo-mark.svg": (128, 128, to_svg(on_light())),
        "logo-mark-on-dark.svg": (128, 128, to_svg(on_dark())),
        "logo-mark-mono-ink.svg": (128, 128, mono(TEXT, "mi")),
        "logo-mark-mono-white.svg": (128, 128, mono(WHITE, "mw")),
        # Wordmarks
        "logo-wordmark.svg": (WM_W, WM_H, wordmark_body(BOARD, YEL)),
        "logo-wordmark-on-dark.svg": (WM_W, WM_H, wordmark_body(YEL, INK)),
        # Icons
        "app-icon.svg": (128, 128, tile(BOARD) + to_svg(on_dark())),
        "app-icon-rounded.svg": (128, 128, tile(BOARD, 28) + to_svg(on_dark())),
        "app-icon-yellow.svg": (128, 128, tile(YEL) + to_svg(on_yellow())),
        "favicon.svg": (128, 128, tile(BOARD, 26) + to_svg(favicon_prims())),
    }
    for name, fn in [("logo-horizontal.svg", lambda: horizontal(to_svg(on_light()), BOARD, YEL)),
                     ("logo-horizontal-on-dark.svg", lambda: horizontal(to_svg(on_dark()), YEL, INK)),
                     ("og-image.svg", og_image), ("social-avatar.svg", avatar)]:
        files[name] = fn()

    for old in ("app-icon-dark.svg",):   # retired with the move from "Bird on the board"
        if os.path.exists(os.path.join(HERE, old)):
            os.remove(os.path.join(HERE, old))
    for name, (w, h, body) in files.items():
        with open(os.path.join(HERE, name), "w") as f:
            f.write(svg(w, h, body))
    with open(os.path.join(HERE, "ic_launcher_foreground.xml"), "w") as f:
        f.write(android_foreground())
    print(f"wrote {len(files)} SVGs and ic_launcher_foreground.xml to {os.path.relpath(HERE, ROOT)}/")

    chrome = shutil.which("google-chrome") or shutil.which("chromium") or shutil.which("chromium-browser")
    if not chrome:
        print("Chrome not found: skipped PNG export")
        return
    try:
        from PIL import Image
    except ImportError:
        print("Pillow not found (pip install pillow): skipped PNG export")
        return
    pngs = [("app-icon.svg", "app-icon-1024.png", 1024, 1024, False),
            ("app-icon-rounded.svg", "app-icon-rounded-512.png", 512, 512, True),
            ("favicon.svg", "favicon-32.png", 32, 32, True),
            ("app-icon.svg", "apple-touch-icon-180.png", 180, 180, False),
            ("logo-mark.svg", "logo-mark-512.png", 512, 512, True),
            ("logo-horizontal.svg", "logo-horizontal-1200.png", 1200, None, True),
            ("logo-horizontal-on-dark.svg", "logo-horizontal-on-dark-1200.png", 1200, None, True),
            ("social-avatar.svg", "social-avatar-800.png", 800, 800, False),
            ("og-image.svg", "og-image-1200x630.png", 1200, 630, False)]
    out = os.path.join(HERE, "png")
    os.makedirs(out, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        for src, dst, w, h, transparent in pngs:
            sw, sh = files[src][0], files[src][1]
            h = h or round(w * sh / sw)
            # Chrome has a minimum window size and its viewport is a little shorter than the
            # window, so render tiny sizes at 1024+ in a roomy window, then crop and downscale.
            k = max(1, math.ceil(1024 / w))
            rw, rh = w * k, h * k
            page, shot = os.path.join(tmp, "p.html"), os.path.join(tmp, "shot.png")
            with open(page, "w") as f:
                f.write(f'<html><body style="margin:0;background:transparent">'
                        f'<img src="file://{os.path.join(HERE, src)}" width="{rw}" height="{rh}" style="display:block"></body></html>')
            cmd = [chrome, "--headless=new", "--disable-gpu", "--no-sandbox", "--hide-scrollbars",
                   f"--window-size={rw + 40},{rh + 240}", f"--screenshot={shot}", f"file://{page}"]
            if transparent:
                cmd.insert(5, "--default-background-color=00000000")
            subprocess.run(cmd, check=True, capture_output=True, timeout=60)
            im = Image.open(shot).crop((0, 0, rw, rh))
            if k > 1:
                im = im.resize((w, h), Image.LANCZOS)
            if not transparent:
                im = im.convert("RGB")
            im.save(os.path.join(out, dst), optimize=True)
    print(f"wrote {len(pngs)} PNGs to {os.path.relpath(out, ROOT)}/")


if __name__ == "__main__":
    main()
