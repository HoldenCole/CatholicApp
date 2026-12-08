#!/usr/bin/env python3
"""Introibo store screenshots — App Store and Google Play from one table.

Drop fresh in-app captures into raw/ (portrait, status bar cropped away),
keep the file names listed in SHOTS, run this script, and upload what
appears in output/. See README.md in this folder.

    python3 "introibo App Store style/make_screenshots.py"
    python3 "introibo App Store style/make_screenshots.py" --only apple --sizes 6.9 --shots 1,2,3
"""
import argparse, os, sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageEnhance

ROOT = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(ROOT)
RAW, ART, FONTS, OUT_DIR = f"{ROOT}/raw", f"{ROOT}/art", f"{ROOT}/fonts", f"{ROOT}/output"

PAGE = (247, 241, 229)
MAROON = (104, 18, 26)
INK = (64, 50, 46)
GOLD = (196, 158, 92)
CREAM = (250, 245, 234)
CARD = (253, 250, 244)
FRAME = (24, 21, 21)
FRAME_EDGE = (70, 62, 60)

APPLE = {"6.9": (1320, 2868), "6.3": (1206, 2622), "6.5": (1284, 2778), "ipad13": (2048, 2732)}
PLAY = {"phone": (1080, 1920), "tablet-7in": (1200, 2134), "tablet-10in": (1620, 2880)}
TRUST = "AD-FREE  ·  OFFLINE  ·  NO ACCOUNT  ·  NO SUBSCRIPTION"
ROMAN = ["I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"]

# raw · painting · latin word · headline (explicit break) · subhead · callout crop (fractions of
# the capture), side, height on the visible phone · trust line
SHOTS = [
    ("02-missal.png",    "raphael",  "MISSA",     "Pray the Mass\nof the Ages.",
     "The complete 1962 Missal, every Proper woven into the Ordinary, the Latin beside your own language.",
     (0.03, 0.335, 0.97, 0.49, "left", 0.42), True),
    ("01-today.png",     "angelico", "HODIE",     "Live the\nLiturgical Year.",
     "Today's feast, the Mass propers, the day's penance, and your own rule of prayer, every morning.",
     (0.06, 0.53, 0.94, 0.705, "right", 0.50), False),
    ("06-office.png",    "gentile",  "OFFICIUM",  "Pray the\nDivine Office.",
     "Every hour of the Roman or the Monastic Breviary at its proper time, with the psalms, hymns, and lessons of the day.",
     (0.12, 0.475, 0.44, 0.585, "left", 0.47), False),
    ("03-prayers.png",   "raphael",  "ORATIO",    "Keep a Rule\nof Prayer.",
     "Morning, midday, and evening, built from the traditional prayers of the Church.",
     (0.04, 0.065, 0.96, 0.23, "right", 0.30), False),
    ("07-rosary.png",    "gentile",  "ROSARIUM",  "Pray the Rosary,\nBead by Bead.",
     "Every mystery and every prayer, in Latin and your own language, with your place always kept.",
     (0.04, 0.225, 0.96, 0.345, "right", 0.72), False),
    ("08-stations.png",  "raphael",  "VIA CRUCIS", "Walk the Way\nof the Cross.",
     "Every station with Tiepolo's engravings, a meditation, and the Stabat Mater.",
     (0.04, 0.63, 0.96, 0.70, "right", 0.56), False),
    ("09-bilingual.png", "angelico", "LATINE",    "In Latin and\nYour Language.",
     "The Church's own words beside a faithful translation in English, Spanish, or French, on every page.",
     (0.04, 0.39, 0.96, 0.47, "left", 0.46), False),
    ("04-latin.png",     "gentile",  "SCHOLA",    "Learn the Latin\nof the Mass.",
     "Pronunciation, grammar, and the prayers you hear every Sunday, word by word.",
     (0.04, 0.265, 0.96, 0.425, "right", 0.36), False),
    ("05-library.png",   "raphael",  "LIBER",     "Go Deeper\ninto the Faith.",
     "The history of the Mass, a glossary, articles, and every Proper, searchable.",
     (0.02, 0.475, 0.98, 0.625, "left", 0.42), False),
    ("10-settings.png",  "angelico", "RITUS",     "Make It Yours.",
     "Your Missal, your Breviary, your discipline of penance, your language.",
     (0.06, 0.41, 0.94, 0.52, "right", 0.55), True),
]
PAINTINGS = {"raphael": "raphael-disputation.jpg", "angelico": "fra-angelico-annunciation.jpg", "gentile": "gentile-coronation.jpg"}


# ── fonts & text ─────────────────────────────────────────────────────────────
def serif(size, weight=700, italic=False):
    f = ImageFont.truetype(f"{FONTS}/PlayfairDisplay{'-Italic' if italic else ''}[wght].ttf", max(8, int(size)))
    f.set_variation_by_axes([weight])
    return f


def sans(size, weight="Medium"):
    return ImageFont.truetype(f"{FONTS}/Inter-{weight}.otf", max(8, int(size)))


def garamond(size, italic=False):
    return ImageFont.truetype(f"{REPO}/android/app/src/main/res/font/eb_garamond_{'italic' if italic else 'regular'}.ttf", max(8, int(size)))


def wrap(draw, text, font, maxw):
    out, cur = [], ""
    for wd in text.split():
        t = (cur + " " + wd).strip()
        if draw.textlength(t, font=font) <= maxw:
            cur = t
        else:
            if cur:
                out.append(cur)
            cur = wd
    if cur:
        out.append(cur)
    return out


def balanced(draw, text, font, maxw):
    lines = wrap(draw, text, font, maxw)
    if len(lines) >= 2:
        for target in range(int(maxw * 0.55), int(maxw), max(8, int(maxw * 0.03))):
            alt = wrap(draw, text, font, target)
            if len(alt) == len(lines):
                widths = [draw.textlength(l, font=font) for l in alt]
                if max(widths) - min(widths) < maxw * 0.30:
                    return alt
    return lines


def text_block(draw, lines, font, x, y, fill, leading, align="center", cx=None):
    asc, desc = font.getmetrics()
    for ln in lines:
        w = draw.textlength(ln, font=font)
        xx = (cx - w / 2) if align == "center" else x
        draw.text((xx, y), ln, font=font, fill=fill)
        y += int((asc + desc) * leading)
    return y


def tracked(draw, text, font, x, y, fill, tracking, align="center"):
    widths = [draw.textlength(ch, font=font) for ch in text]
    total = sum(widths) + tracking * (len(text) - 1)
    xx = x - total / 2 if align == "center" else x
    for ch, w in zip(text, widths):
        draw.text((xx, y), ch, font=font, fill=fill)
        xx += w + tracking
    asc, desc = font.getmetrics()
    return y + asc + desc


# ── painting backgrounds ─────────────────────────────────────────────────────
def painting(W, H, key, blur=0.038, color=0.85, bright=1.10, bias=3):
    art = Image.open(f"{ART}/{PAINTINGS[key]}").convert("RGB")
    sc = max(W / art.size[0], H / art.size[1])
    art = art.resize((int(art.size[0] * sc) + 1, int(art.size[1] * sc) + 1), Image.LANCZOS)
    x = (art.size[0] - W) // 2
    y = min((art.size[1] - H) // bias, art.size[1] - H)
    art = art.crop((x, y, x + W, y + H)).filter(ImageFilter.GaussianBlur(W * blur))
    art = ImageEnhance.Color(art).enhance(color)
    return ImageEnhance.Brightness(art).enhance(bright)


def vgradient(W, H, stops):
    """stops: list of (t, alpha) → an L mask interpolated down the canvas."""
    m = Image.new("L", (1, H)); px = m.load()
    for yy in range(H):
        t = yy / H
        a = stops[-1][1]
        for (t0, a0), (t1, a1) in zip(stops, stops[1:]):
            if t0 <= t <= t1:
                a = a0 + (a1 - a0) * (t - t0) / max(1e-6, t1 - t0); break
        if t < stops[0][0]: a = stops[0][1]
        px[0, yy] = int(a)
    return m.resize((W, H))


# ── the device ───────────────────────────────────────────────────────────────
def edge_color(img, rows, bottom=False):
    strip = img.crop((0, img.size[1] - rows, img.size[0], img.size[1])) if bottom else img.crop((0, 0, img.size[0], rows))
    return strip.resize((1, 1), Image.BOX).getpixel((0, 0))[:3]


def prepare(shot):
    """Trim the capture's edge, paint its rounded corners in the app's colours, add a status bar."""
    w, h = shot.size
    t = max(2, int(w * 0.006))
    shot = shot.crop((t, t, w - t, h - t)); w, h = shot.size
    rows = max(2, int(h * 0.01))
    top, bottom = edge_color(shot, rows), edge_color(shot, rows, bottom=True)
    corners = Image.new("L", (w, h), 255)
    ImageDraw.Draw(corners).rounded_rectangle([0, 0, w - 1, h - 1], radius=int(w * 0.07), fill=0)
    fill = Image.new("RGB", (w, h), bottom); ImageDraw.Draw(fill).rectangle([0, 0, w, h // 2], fill=top)
    shot = Image.composite(fill, shot, corners)
    band = int(w * 0.125)
    out = Image.new("RGB", (w, h + band), bottom)
    d = ImageDraw.Draw(out); d.rectangle([0, 0, w, band], fill=top); out.paste(shot, (0, band))
    lum = 0.299 * top[0] + 0.587 * top[1] + 0.114 * top[2]
    ink = (250, 246, 238) if lum < 110 else (28, 24, 22)
    f = sans(w * 0.046, "SemiBold")
    d.text((int(w * 0.095), int(band * 0.50) - f.getmetrics()[0] // 2 - int(w * 0.004)), "9:41", font=f, fill=ink)
    cy = int(band * 0.50) - int(w * 0.004)
    bx = int(w * 0.705); bw = max(2, int(w * 0.011)); gap = int(w * 0.006)
    for i, hh in enumerate([0.012, 0.018, 0.024, 0.030]):
        x = bx + i * (bw + gap); hb = int(w * hh)
        d.rounded_rectangle([x, cy + int(w * 0.015) - hb, x + bw, cy + int(w * 0.015)], radius=1, fill=ink)
    wx = int(w * 0.795)
    for r in [0.030, 0.021, 0.012]:
        rr = int(w * r)
        d.arc([wx - rr, cy - rr + int(w * 0.012), wx + rr, cy + rr + int(w * 0.012)], 225, 315, fill=ink, width=max(2, int(w * 0.0065)))
    d.ellipse([wx - int(w * 0.004), cy + int(w * 0.008), wx + int(w * 0.004), cy + int(w * 0.016)], fill=ink)
    bx = int(w * 0.845); bW, bH = int(w * 0.058), int(w * 0.028)
    d.rounded_rectangle([bx, cy - bH // 2, bx + bW, cy + bH // 2], radius=int(bH * 0.3), outline=ink, width=max(2, int(w * 0.004)))
    d.rounded_rectangle([bx + int(bH * 0.18), cy - bH // 2 + int(bH * 0.18), bx + bW - int(bH * 0.18), cy + bH // 2 - int(bH * 0.18)], radius=int(bH * 0.18), fill=ink)
    d.rectangle([bx + bW + 2, cy - int(bH * 0.18), bx + bW + 2 + max(2, int(w * 0.005)), cy + int(bH * 0.18)], fill=ink)
    return out, band


def device(shot, frame_w):
    bezel = int(frame_w * 0.026)
    screen_w = frame_w - 2 * bezel
    prepared, band = prepare(shot)
    sc = screen_w / prepared.size[0]
    screen = prepared.resize((screen_w, int(prepared.size[1] * sc)), Image.LANCZOS)
    frame_h = screen.size[1] + 2 * bezel
    img = Image.new("RGBA", (frame_w, frame_h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, frame_w - 1, frame_h - 1], radius=int(frame_w * 0.135), fill=FRAME, outline=FRAME_EDGE, width=max(2, int(frame_w * 0.004)))
    mask = Image.new("L", screen.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, screen_w - 1, screen.size[1] - 1], radius=int(screen_w * 0.112), fill=255)
    scr = screen.convert("RGBA"); scr.putalpha(mask)
    img.alpha_composite(scr, (bezel, bezel))
    pw, ph = int(screen_w * 0.29), int(screen_w * 0.082)
    d.rounded_rectangle([(frame_w - pw) // 2, bezel + int(screen_w * 0.030), (frame_w + pw) // 2, bezel + int(screen_w * 0.030) + ph], radius=ph // 2, fill=(6, 6, 6))
    return img, screen, int(band * sc)


def shadow_of(img, blur, offset, alpha=0.55):
    sh = Image.new("RGBA", (img.size[0] + blur * 6, img.size[1] + blur * 6), (0, 0, 0, 0))
    dark = Image.new("RGBA", img.size, (40, 20, 16, 255))
    dark.putalpha(img.split()[3].point(lambda a: int(a * alpha)))
    sh.paste(dark, (blur * 3, blur * 3 + offset), dark)
    return sh.filter(ImageFilter.GaussianBlur(blur)), blur * 3


def place(canvas, img, x, y, blur, offset, alpha=0.55):
    sh, pad = shadow_of(img, blur, offset, alpha)
    canvas.alpha_composite(sh, (x - pad, y - pad))
    canvas.alpha_composite(img, (x, y))


def callout(screen, band, crop, zoom, max_w, pad, radius, border, outline=GOLD, fill=CARD):
    sw, sh_ = screen.size
    body_h = sh_ - band
    x0, y0, x1, y1 = crop
    piece = screen.crop((int(x0 * sw), band + int(y0 * body_h), int(x1 * sw), band + int(y1 * body_h)))
    tw = min(int(piece.size[0] * zoom), max_w)
    piece = piece.resize((tw, int(piece.size[1] * tw / piece.size[0])), Image.LANCZOS)
    cw, ch = piece.size[0] + 2 * pad, piece.size[1] + 2 * pad
    card = Image.new("RGBA", (cw, ch), (0, 0, 0, 0))
    ImageDraw.Draw(card).rounded_rectangle([0, 0, cw - 1, ch - 1], radius=radius, fill=fill, outline=outline, width=border)
    m = Image.new("L", piece.size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, piece.size[0] - 1, piece.size[1] - 1], radius=max(4, radius - pad), fill=255)
    p = piece.convert("RGBA"); p.putalpha(m)
    card.alpha_composite(p, (pad, pad))
    return card


def badge(canvas, cx, cy, r, disc=MAROON, cross=GOLD):
    d = ImageDraw.Draw(canvas)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=disc)
    t = max(2, int(r * 0.16))
    d.rectangle([cx - t / 2, cy - r * 0.58, cx + t / 2, cy + r * 0.52], fill=cross)
    d.rectangle([cx - r * 0.40, cy - r * 0.22 - t / 2, cx + r * 0.40, cy - r * 0.22 + t / 2], fill=cross)


def diamond_rule(d, cx, y, half, col, w=2):
    gap = int(half * 0.12)
    d.line([(cx - half, y), (cx - gap, y)], fill=col, width=w)
    d.line([(cx + gap, y), (cx + half, y)], fill=col, width=w)
    s = int(half * 0.045) + 3
    d.polygon([(cx, y - s), (cx + s, y), (cx, y + s), (cx - s, y)], fill=col)


# ── STYLE: vellum (a missal page) ────────────────────────────────────────────
def render_vellum(i, shot, art, latin, title, sub, co, trust, size, tablet):
    W, H = size
    canvas = painting(W, H, art, blur=0.03, color=0.95, bright=1.0).convert("RGBA")
    k = 0.70 if tablet else 1.0
    m = int(W * 0.055)                       # the page sits inside the painting
    page = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    pd = ImageDraw.Draw(page)
    pd.rounded_rectangle([m, m, W - m, H + m], radius=int(W * 0.02), fill=PAGE + (248,))
    canvas.alpha_composite(page)
    d = ImageDraw.Draw(canvas)
    # double rule border, the outer heavier
    b1, b2 = m + int(W * 0.022), m + int(W * 0.034)
    d.rectangle([b1, b1, W - b1, H + 40], outline=MAROON, width=max(2, int(W * 0.0025)))
    d.rectangle([b2, b2, W - b2, H + 40], outline=GOLD, width=max(1, int(W * 0.0012)))
    # running head: small caps, maroon, a cross in the middle
    rh = garamond(W * 0.024 * k)
    yy = b2 + int(W * 0.02)
    tracked(d, "INTROIBO", rh, b2 + int(W * 0.035), yy, MAROON, W * 0.004, align="left")
    tracked(d, latin, rh, W - b2 - int(W * 0.035) - d.textlength(latin, font=rh) - len(latin) * W * 0.004, yy, MAROON, W * 0.004, align="left")
    tracked(d, ROMAN[i - 1], rh, W // 2, yy, GOLD, W * 0.004)
    # headline with a drop cap in maroon italic, body of the headline in ink
    tfont = serif(W * 0.100 * k, 700); dfont = serif(W * 0.19 * k, 700, italic=True)
    lines = title.split("\n")
    y = yy + int(W * 0.075)
    first, rest = lines[0][0], lines[0][1:]
    cap_w = d.textlength(first, font=dfont)
    # block width to centre: drop cap + first line
    col = int(W * 0.80)
    widths = [cap_w + d.textlength(rest, font=tfont)] + [d.textlength(l, font=tfont) for l in lines[1:]]
    x0 = W // 2 - widths[0] / 2
    asc_t = tfont.getmetrics()[0]; asc_d = dfont.getmetrics()[0]
    d.text((x0, y + asc_t - asc_d + int(W * 0.005)), first, font=dfont, fill=MAROON)
    d.text((x0 + cap_w, y), rest, font=tfont, fill=INK)
    y += int((tfont.getmetrics()[0] + tfont.getmetrics()[1]) * 1.0)
    for l in lines[1:]:
        w = d.textlength(l, font=tfont)
        d.text((W // 2 - w / 2, y), l, font=tfont, fill=INK)
        y += int((tfont.getmetrics()[0] + tfont.getmetrics()[1]) * 1.0)
    y += int(W * 0.015)
    diamond_rule(d, W // 2, y, int(W * 0.12), GOLD, max(2, int(W * 0.002))); y += int(W * 0.03)
    sfont = garamond(W * 0.040 * k, italic=True)
    y = text_block(d, balanced(d, sub, sfont, int(W * 0.72)), sfont, 0, y, INK, 1.25, cx=W // 2)
    if trust:
        y += int(sfont.size * 0.45); y = tracked(d, TRUST, garamond(W * 0.021 * k), W // 2, y, MAROON, W * 0.003)
    fw = int(W * (0.58 if tablet else 0.78)); top = int(y + H * 0.035)
    dev, screen, band = device(shot, fw); dx = (W - dev.size[0]) // 2
    place(canvas, dev, dx, top, int(W * 0.026), int(W * 0.018))
    return canvas.convert("RGB")


# ── STYLE: asymmetric ────────────────────────────────────────────────────────
def render_asym(i, shot, art, latin, title, sub, co, trust, size, tablet):
    W, H = size
    k = 0.70 if tablet else 1.0
    order = [n for n in range(1, len(SHOTS) + 1) if MIXED.get(n, "asymmetric") == "asymmetric"]
    # the phone alternates sides so that two asymmetric pages side by side carry their phones on the
    # OUTER edges (never facing each other across the gap, which reads as one wide phone)
    left_phone = (order.index(i) % 2 == 0) if i in order else (i % 2 == 0)
    canvas = Image.new("RGBA", (W, H), PAGE + (255,))
    a = painting(W, H, art, blur=0.04, color=0.9, bright=1.08).convert("RGBA")
    a.putalpha(vgradient(W, H, [(0, 40), (0.30, 120), (1.0, 215)]))
    canvas.alpha_composite(a)
    d = ImageDraw.Draw(canvas)
    mx = int(W * 0.075)
    # index and hairline
    nf = serif(W * 0.05 * k, 500, italic=True)
    y = int(H * 0.050)
    d.text((mx, y), ROMAN[i - 1], font=nf, fill=GOLD)
    d.line([(mx + int(W * 0.09), y + nf.size * 0.62), (W - mx, y + nf.size * 0.62)], fill=GOLD, width=max(1, int(W * 0.0012)))
    y += int(nf.size * 1.6)
    y = tracked(d, latin, sans(W * 0.021 * k, "SemiBold"), mx, y, MAROON, W * 0.006, align="left")
    y += int(W * 0.018)
    lines = title.split("\n")
    t1 = serif(W * 0.112 * k, 760); t2 = serif(W * 0.112 * k, 500, italic=True)
    d.text((mx, y), lines[0], font=t1, fill=INK); y += int((t1.getmetrics()[0] + t1.getmetrics()[1]) * 0.98)
    for l in lines[1:]:
        d.text((mx, y), l, font=t2, fill=MAROON); y += int((t2.getmetrics()[0] + t2.getmetrics()[1]) * 0.98)
    y += int(W * 0.015)
    sfont = sans(W * 0.035 * k)
    y = text_block(d, wrap(d, sub, sfont, int(W * 0.70)), sfont, mx, y, INK, 1.32, align="left")
    if trust:
        y += int(sfont.size * 0.6); y = tracked(d, TRUST, sans(W * 0.018 * k, "SemiBold"), mx, y, GOLD, W * 0.004, align="left")
    fw = int(W * (0.62 if tablet else 0.86)); top = int(y + H * 0.04)
    dev, screen, band = device(shot, fw)
    dx = -int(fw * 0.07) if left_phone else W - fw + int(fw * 0.07)
    place(canvas, dev, dx, top, int(W * 0.03), int(W * 0.02))
    x0, y0, x1, y1, side, cy = co
    card = callout(screen, band, (x0, y0, x1, y1), 1.30 if tablet else 1.42, int(W * 0.60), int(W * 0.012), int(W * 0.03), max(2, int(W * 0.0028)))
    cyy = int(top + (H - top) * max(0.25, cy) - card.size[1] / 2)
    cx = W - int(W * 0.045) - card.size[0] if left_phone else int(W * 0.045)
    place(canvas, card, cx, cyy, int(W * 0.022), int(W * 0.012), 0.45)
    return canvas.convert("RGB")


STYLES = {"vellum": render_vellum, "asymmetric": render_asym}
# The set: asymmetric pages as the main voice, vellum chapter pages at the text-centred screens.
# Keep the vellum pages between the asymmetric pairs so two phones never face each other.
MIXED = {1: "vellum", 4: "vellum", 7: "vellum", 10: "vellum"}


def render_mixed(i, *a):
    return STYLES[MIXED.get(i, "asymmetric")](i, *a)


def feature_graphic(path):
    W, H = 1024, 500
    canvas = painting(W, H, "raphael", blur=0.04, bright=1.08).convert("RGBA")
    veil = Image.new("RGBA", (W, H), PAGE + (170,)); canvas.alpha_composite(veil)
    icon = Image.open(f"{REPO}/prototype/icon-assets/introibo-appstore-1024.png").convert("RGBA").resize((300, 300), Image.LANCZOS)
    m = Image.new("L", icon.size, 0); ImageDraw.Draw(m).rounded_rectangle([0, 0, 299, 299], radius=66, fill=255); icon.putalpha(m)
    place(canvas, icon, 90, 100, 18, 10, 0.5)
    d = ImageDraw.Draw(canvas)
    d.text((450, 120), "Introibo", font=serif(118, 760), fill=MAROON)
    f = sans(33)
    d.text((456, 268), "A prayer companion for the", font=f, fill=INK)
    d.text((456, 310), "traditional Catholic life.", font=f, fill=INK)
    tracked(d, TRUST, sans(16, "SemiBold"), 456 + 262, 372, MAROON, 2)
    canvas.convert("RGB").save(path, "PNG")


def contact_sheet(out_dir):
    fs = sorted(f for f in os.listdir(f"{out_dir}/apple") if f.endswith("-6.9.png"))
    if not fs: return
    ims = [Image.open(f"{out_dir}/apple/{f}") for f in fs]
    h = 1400; sheet = Image.new("RGB", (sum(int(i.size[0] * h / i.size[1]) + 12 for i in ims), h), (30, 30, 30)); x = 0
    for im in ims:
        w = int(im.size[0] * h / im.size[1]); sheet.paste(im.resize((w, h)), (x, 0)); x += w + 12
    sheet.save(f"{out_dir}/contact-sheet-iphone-6.9.png", "PNG")


# ── App Store product-page artwork: Header and Search Results ─────────────────
# Landscape images App Store Connect asks for beside the screenshots. One slot
# each; every supported size is written so whichever the page offers is there.
#   HEADER: shown at the top of the product page, cropped to its centre on an
#   iPhone, with the App Store's own name, icon and Get button over it, so it
#   carries no words: a fan of phones on the painting, the key one centred.
#   SEARCH-RESULTS: shown whole in a search result in place of the first
#   screenshots, so it carries the headline beside three phones.
WIDE = {
    "HEADER": [(5244, 2950), (3840, 1646)],
    "SEARCH-RESULTS": [(5244, 2950), (3840, 2560), (1920, 1280)],
}
WIDE_DIR = "apple-header-and-search-results"


def wide_background(W, H, art, veil_alpha):
    canvas = painting(W, H, art, blur=0.03, color=0.9, bright=1.08).convert("RGBA")
    canvas.alpha_composite(Image.new("RGBA", (W, H), PAGE + (veil_alpha,)))
    return canvas


def phone_fan(canvas, files, cx, top, center_h, gap, scales, drops):
    """Phones from the outside in, so the centre one is drawn last and on top.
    files: centre first, then pairs outward (left, right)."""
    shots = [Image.open(f"{RAW}/{f}").convert("RGB") for f in files]
    base_w = None
    order = []
    for k, shot in enumerate(shots):
        ring = (k + 1) // 2                       # 0 centre, 1 inner pair, 2 outer pair
        side = 0 if k == 0 else (-1 if k % 2 == 1 else 1)
        order.append((ring, side, shot))
    placed = []
    for ring, side, shot in sorted(order, key=lambda o: -o[0]):
        probe, _, _ = device(shot, 1000)
        fw = int(1000 * center_h * scales[ring] / probe.size[1])
        dev, _, _ = device(shot, fw)
        if base_w is None or ring == 0: pass
        x = int(cx + side * gap[ring] - fw / 2)
        y = int(top + drops[ring])
        blur = max(6, int(fw * 0.05))
        place(canvas, dev, x, y, blur, int(blur * 0.6), 0.45)
        placed.append((x, y, fw, dev.size[1]))
    return placed


def header_asset(W, H):
    canvas = wide_background(W, H, "raphael", 120)
    # a soft cream glow behind the phones so they lift off the painting
    glow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(glow).ellipse([W * 0.22, -H * 0.2, W * 0.78, H * 1.25], fill=150)
    glow = glow.filter(ImageFilter.GaussianBlur(int(min(W, H) * 0.12)))
    veil = Image.new("RGBA", (W, H), PAGE + (0,)); veil.putalpha(glow); canvas.alpha_composite(veil)
    ch = H * 0.84
    cw = ch * 0.47                                 # a phone's width for its height, near enough
    phone_fan(canvas, ["02-missal.png", "06-office.png", "01-today.png", "03-prayers.png", "09-bilingual.png"],
              W / 2, H * 0.08, ch, {0: 0, 1: cw * 1.02, 2: cw * 1.92}, {0: 1.0, 1: 0.90, 2: 0.80}, {0: 0, 1: ch * 0.06, 2: ch * 0.12})
    return canvas.convert("RGB")


def search_asset(W, H):
    canvas = wide_background(W, H, "angelico", 150)
    d = ImageDraw.Draw(canvas)
    # three phones on the right, the side ones tucked behind the centre one
    ch = H * 0.80
    cw = ch * 0.47
    cx = W * 0.76
    phone_fan(canvas, ["02-missal.png", "06-office.png", "03-prayers.png"],
              cx, H * 0.10, ch, {0: 0, 1: cw * 0.62}, {0: 1.0, 1: 0.82}, {0: 0, 1: ch * 0.09})
    fan_left = cx - cw * 0.62 - cw * 0.82 / 2
    mx = int(W * 0.06)
    text_w = int(fan_left - mx - W * 0.035)        # the text column ends before the phones
    u = min(W / 3840, H / 2560)
    def fit(make, lines, size):
        while size > 10 and max(make(size).getlength(l) for l in lines) > text_w: size *= 0.97
        return make(size)
    # icon and name
    icon_s = int(280 * u)
    icon = Image.open(f"{REPO}/prototype/icon-assets/introibo-appstore-1024.png").convert("RGBA").resize((icon_s, icon_s), Image.LANCZOS)
    m = Image.new("L", icon.size, 0); ImageDraw.Draw(m).rounded_rectangle([0, 0, icon_s - 1, icon_s - 1], radius=int(icon_s * 0.22), fill=255); icon.putalpha(m)
    name_f = serif(170 * u, 760)
    t1 = fit(lambda z: serif(z, 760), ["The Latin Mass"], 200 * u)
    t2 = fit(lambda z: serif(z, 500, italic=True), ["and the Divine Office."], t1.size)
    t1 = serif(min(t1.size, t2.size), 760); t2 = serif(min(t1.size, t2.size), 500, italic=True)
    sf = sans(max(12, min(80 * u, t1.size * 0.40)))
    sub = "The 1962 Missal, the Roman and Monastic Breviaries, and the prayers of the Church, in Latin with English, Spanish, or French."
    sub_lines = wrap(d, sub, sf, text_w)
    tf = sans(max(8, sf.size * 0.52), "SemiBold")
    lh = lambda f: (f.getmetrics()[0] + f.getmetrics()[1])
    block_h = icon_s + int(100 * u) + int(2 * lh(t1) * 0.98) + int(50 * u) + int(len(sub_lines) * lh(sf) * 1.32) + int(60 * u) + lh(tf)
    y = int((H - block_h) / 2)
    place(canvas, icon, mx, y, max(4, int(18 * u)), int(10 * u), 0.45)
    d.text((mx + icon_s + int(50 * u), y + int((icon_s - lh(name_f)) / 2)), "Introibo", font=name_f, fill=MAROON)
    y += icon_s + int(100 * u)
    for txt, f, col in (("The Latin Mass", t1, INK), ("and the Divine Office.", t2, MAROON)):
        d.text((mx, y), txt, font=f, fill=col); y += int(lh(f) * 0.98)
    y += int(50 * u)
    y = text_block(d, sub_lines, sf, mx, y, INK, 1.32, align="left")
    y += int(60 * u)
    trust = TRUST if tf.getlength(TRUST) + 40 * u <= text_w else "AD-FREE  ·  OFFLINE  ·  NO ACCOUNT"
    tracked(d, trust, tf, mx, y, MAROON, 8 * u, align="left")
    return canvas.convert("RGB")


def wide_assets():
    out = f"{OUT_DIR}/{WIDE_DIR}"; os.makedirs(out, exist_ok=True)
    made = []
    for kind, sizes in WIDE.items():
        for W, H in sizes:
            img = header_asset(W, H) if kind == "HEADER" else search_asset(W, H)
            name = f"{kind}_{W}x{H}.png"
            img.save(f"{out}/{name}", "PNG"); made.append(name)
    # a labelled sheet of all five, to tell them apart at a glance
    thumbs = []
    for name in made:
        im = Image.open(f"{out}/{name}").convert("RGB")
        th = im.resize((int(im.width * 420 / im.height), 420), Image.LANCZOS)
        lab = Image.new("RGB", (max(th.width, 760), 420 + 110), (255, 255, 255))
        lab.paste(th, (0, 110))
        dd = ImageDraw.Draw(lab)
        kind, size = name[:-4].split("_")
        dd.text((0, 8), kind.replace("-", " "), font=sans(44, "SemiBold"), fill=MAROON)
        dd.text((0, 60), size.replace("x", " × ") + " px", font=sans(34), fill=INK)
        thumbs.append(lab)
    sheet = Image.new("RGB", (sum(t.width for t in thumbs) + 60 * (len(thumbs) + 1), 530 + 120), (255, 255, 255))
    x = 60
    for t in thumbs:
        sheet.paste(t, (x, 60)); x += t.width + 60
    sheet.save(f"{out}/_PREVIEW-all-five.png", "PNG")
    return made


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", choices=["apple", "play"])
    ap.add_argument("--sizes", help="comma-separated size keys (default: all)")
    ap.add_argument("--shots", help="comma-separated screenshot numbers (default: all)")
    ap.add_argument("--style", choices=["mixed", "vellum", "asymmetric"], default="mixed", help="the set, or one page style alone for comparison")
    ap.add_argument("--wide-only", action="store_true", help="only the App Store Header and Search Results artwork")
    args = ap.parse_args()
    want = set(args.sizes.split(",")) if args.sizes else None
    nums = set(int(x) for x in args.shots.split(",")) if args.shots else None
    render = render_mixed if args.style == "mixed" else STYLES[args.style]
    n = 0
    if args.wide_only:
        for name in wide_assets(): print("  ", name)
        return
    for store, sizes in (("apple", APPLE), ("play", PLAY)):
        if args.only and args.only != store: continue
        out = f"{OUT_DIR}/{store}"; os.makedirs(out, exist_ok=True)
        for i, (raw, art, latin, title, sub, co, trust) in enumerate(SHOTS, 1):
            if nums and i not in nums: continue
            path = f"{RAW}/{raw}"
            if not os.path.exists(path):
                print(f"  missing capture {raw} — screen {i} skipped"); continue
            shot = Image.open(path).convert("RGB")
            for key, size in sizes.items():
                if want and key not in want: continue
                tablet = key in ("ipad13", "tablet-7in", "tablet-10in")
                img = render(i, shot, art, latin, title, sub, co, trust, size, tablet)
                name = f"{i:02d}-{key}.png" if store == "apple" else f"{key}-{i:02d}.png"
                img.save(f"{out}/{name}", "PNG"); n += 1
        if store == "play" and not want and not nums:
            feature_graphic(f"{out}/feature-graphic-1024x500.png"); n += 1
    if not args.only or args.only == "apple":
        contact_sheet(OUT_DIR)
        if not want and not nums: n += len(wide_assets())
    print(f"Wrote {n} images under {OUT_DIR}/")


if __name__ == "__main__":
    sys.exit(main())
