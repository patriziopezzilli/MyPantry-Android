#!/usr/bin/env python3
"""Generates all Google Play Console artwork & screenshots for MyPantry (Android).

Outputs under mypantry-android/play_store/:
- icon_512x512.png
- feature_graphic_it_1024x500.png
- feature_graphic_en_1024x500.png
- feature_graphic_dark_it_1024x500.png
- screenshots-phone-it/ (1080x1920, 9 slides)
- screenshots-phone-en/ (1080x1920, 9 slides)
- screenshots-tablet-7in-it/ (1200x1920, 6 slides)
- screenshots-tablet-10in-it/ (1600x2560, 6 slides)
"""
import math
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
REPO_ROOT = os.path.abspath(os.path.join(ROOT, ".."))
IOS_ASSETS = os.path.join(REPO_ROOT, "mypantry", "app_images")
APP_ICON = os.path.join(
    REPO_ROOT, "mypantry", "MyPantry", "Resources", "Assets.xcassets", "AppIcon.appiconset", "AppIcon.png"
)
OUT_DIR = os.path.join(ROOT, "play_store")
FONTS = "/System/Library/Fonts/"

PAPER = (244, 238, 226)
INK = (38, 33, 28)
TOMATO = (178, 58, 39)
APRICOT = (255, 214, 160)
EMBER = (232, 115, 90)

THEMES = {
    "paper": dict(bg=PAPER, text=INK, accent=TOMATO, eyebrow=TOMATO, stitch=(38, 33, 28, 60), grain=INK),
    "tomato": dict(bg=TOMATO, text=PAPER, accent=APRICOT, eyebrow=APRICOT, stitch=(244, 238, 226, 110), grain=(0, 0, 0)),
    "ink": dict(bg=(30, 26, 23), text=PAPER, accent=EMBER, eyebrow=EMBER, stitch=(244, 238, 226, 70), grain=(255, 255, 255)),
}

CROPS = {
    "bulletin": ("04-dispensa.png", (36, 815, 1170, 1425)),
    "streak": ("04-dispensa.png", (36, 1450, 1170, 1705)),
    "rows": ("06-categoria-frigo.png", (36, 1005, 1170, 1200)),
    "subcards": ("08-sottocategoria-latticini.png", (36, 480, 1170, 795)),
    "scan": ("12-scanner.png", (70, 1810, 1140, 2290)),
    "kpi": ("18-analisi.png", (30, 825, 1176, 1515)),
    "leader": ("21-classifica.png", (36, 1175, 1170, 1590)),
    "reminders": ("22-impostazioni.png", (36, 1265, 1176, 1985)),
    "progress": ("16-lista-dettaglio.png", (30, 340, 1176, 490)),
}

SLIDES_IT = [
    dict(name="01-hero", screen="04-dispensa.png", theme="paper", eyebrow="LA MIA DISPENSA",
         headline="Non sprecare\npiù *cibo.*", tilt=0,
         callouts=[("bulletin", 0.60, 0.60, 0.72, -4), ("streak", 0.36, 0.82, 0.68, 3)]),
    dict(name="02-scadenze", screen="06-categoria-frigo.png", theme="tomato", eyebrow="OGNI DATA SOTTO CONTROLLO",
         headline="Sai cosa scade\n*prima* che accada.", tilt=-5,
         callouts=[("rows", 0.55, 0.66, 0.80, 3)]),
    dict(name="03-scanner", screen="12-scanner.png", theme="paper", eyebrow="SCANNER & SCONTRINI",
         headline="Inquadra. Tocca.\n*Fatto.*", tilt=0,
         callouts=[("scan", 0.54, 0.76, 0.74, -3)]),
    dict(name="04-organizza", screen="08-sottocategoria-latticini.png", theme="ink", eyebrow="CATEGORIE & FREEZER",
         headline="Uno scaffale per\n*ogni cosa.*", tilt=5,
         callouts=[("subcards", 0.44, 0.58, 0.82, -3)]),
    dict(name="05-liste", screen="16-lista-dettaglio.png", theme="tomato", eyebrow="LISTA SPESA CONDIVISA",
         headline="Una sola lista\nper *tutta la famiglia.*", tilt=0,
         callouts=[("progress", 0.52, 0.55, 0.84, -3)]),
    dict(name="06-analisi", screen="18-analisi.png", theme="paper", eyebrow="ANALISI & PORTAFOGLIO",
         headline="Scopri quanto\n*risparmi.*", tilt=-5,
         callouts=[("kpi", 0.58, 0.70, 0.72, 3)]),
    dict(name="07-classifica", screen="21-classifica.png", theme="ink", eyebrow="CLASSIFICA GLOBALE",
         headline="Zero sprechi,\n*insieme.*", tilt=0,
         callouts=[("leader", 0.52, 0.66, 0.78, -3)]),
    dict(name="08-promemoria", screen="22-impostazioni.png", theme="paper", eyebrow="PROMEMORIA INTELLIGENTI",
         headline="Avvisi che arrivano\nal *momento giusto.*", tilt=5,
         callouts=[("reminders", 0.46, 0.70, 0.74, -3)]),
    dict(name="09-dark", screen="04-dispensa.png", screen2="dark-04-dispensa.png", theme="tomato", eyebrow="TEMA CHIARO & SCURO",
         headline="Curata,\ngiorno *e* notte.", tilt=0, callouts=[]),
]

SLIDES_EN = [
    dict(name="01-hero", screen="04-dispensa.png", theme="paper", eyebrow="MYPANTRY",
         headline="Never waste\nfood *again.*", tilt=0,
         callouts=[("bulletin", 0.60, 0.60, 0.72, -4), ("streak", 0.36, 0.82, 0.68, 3)]),
    dict(name="02-expiry", screen="06-categoria-frigo.png", theme="tomato", eyebrow="EVERY DATE TRACKED",
         headline="Know what expires\n*before* it does.", tilt=-5,
         callouts=[("rows", 0.55, 0.66, 0.80, 3)]),
    dict(name="03-scan", screen="12-scanner.png", theme="paper", eyebrow="BARCODE & RECEIPT OCR",
         headline="Scan it. Tap it.\n*Done.*", tilt=0,
         callouts=[("scan", 0.54, 0.76, 0.74, -3)]),
    dict(name="04-organize", screen="08-sottocategoria-latticini.png", theme="ink", eyebrow="CATEGORIES & FREEZER",
         headline="A shelf for\n*everything.*", tilt=5,
         callouts=[("subcards", 0.44, 0.58, 0.82, -3)]),
    dict(name="05-lists", screen="16-lista-dettaglio.png", theme="tomato", eyebrow="SHARED SHOPPING LISTS",
         headline="One list for\nthe *whole family.*", tilt=0,
         callouts=[("progress", 0.52, 0.55, 0.84, -3)]),
    dict(name="06-insights", screen="18-analisi.png", theme="paper", eyebrow="INSIGHTS & WALLET",
         headline="See how much\nyou *save.*", tilt=-5,
         callouts=[("kpi", 0.58, 0.70, 0.72, 3)]),
    dict(name="07-leaderboard", screen="21-classifica.png", theme="ink", eyebrow="GLOBAL LEADERBOARD",
         headline="Beat food waste,\n*together.*", tilt=0,
         callouts=[("leader", 0.52, 0.66, 0.78, -3)]),
    dict(name="08-reminders", screen="22-impostazioni.png", theme="paper", eyebrow="SMART REMINDERS",
         headline="Reminders that\nactually *arrive.*", tilt=5,
         callouts=[("reminders", 0.46, 0.70, 0.74, -3)]),
    dict(name="09-dark", screen="04-dispensa.png", screen2="dark-04-dispensa.png", theme="tomato", eyebrow="LIGHT & DARK MODE",
         headline="Beautiful,\nday *and* night.", tilt=0, callouts=[]),
]


def font(name, size, variation):
    face = ImageFont.truetype(os.path.join(FONTS, name), max(8, int(size)))
    try:
        face.set_variation_by_name(variation)
    except Exception:
        pass
    return face


def grain(size, color, seed=7):
    rng = np.random.default_rng(seed)
    noise = rng.random((size[1], size[0]))
    alpha = np.where(noise > 0.985, 24, np.where(noise > 0.93, 9, 0)).astype(np.uint8)
    layer = Image.new("RGBA", size, color + (0,))
    layer.putalpha(Image.fromarray(alpha, "L"))
    return layer


def stitch(canvas, color, inset, dash, width):
    draw = ImageDraw.Draw(canvas)
    w, h = canvas.size
    radius = inset * 1.4
    left, top, right, bottom = inset, inset, w - inset, h - inset
    path = []
    path += [((x, top), (min(x + dash, right - radius), top)) for x in range(int(left + radius), int(right - radius), dash * 2)]
    path += [((x, bottom), (min(x + dash, right - radius), bottom)) for x in range(int(left + radius), int(right - radius), dash * 2)]
    path += [((left, y), (left, min(y + dash, bottom - radius))) for y in range(int(top + radius), int(bottom - radius), dash * 2)]
    path += [((right, y), (right, min(y + dash, bottom - radius))) for y in range(int(top + radius), int(bottom - radius), dash * 2)]
    for a, b in path:
        draw.line([a, b], fill=color, width=width)
    step = max(4, int(math.degrees(dash / max(1.0, radius))))
    for cx, cy, start in [(left + radius, top + radius, 180), (right - radius, top + radius, 270),
                          (right - radius, bottom - radius, 0), (left + radius, bottom - radius, 90)]:
        box = [cx - radius, cy - radius, cx + radius, cy + radius]
        for angle in range(start, start + 90, step * 2):
            draw.arc(box, angle, min(angle + step, start + 90), fill=color, width=width)


def rich_lines(text):
    lines = []
    for raw in text.split("\n"):
        parts, accent = [], False
        for chunk in raw.split("*"):
            if chunk:
                parts.append((chunk, accent))
            accent = not accent
        lines.append(parts)
    return lines


def draw_wave(draw, x, y, length, amplitude, color, width):
    points = []
    steps = 40
    for i in range(steps + 1):
        t = i / steps
        points.append((x + t * length, y + math.sin(t * math.pi * 2.2 + 0.4) * amplitude * (0.6 + 0.4 * t)))
    draw.line(points, fill=color, width=width, joint="curve")


def draw_headline(canvas, text, theme, top, size, width_limit, cx=None):
    cx = canvas.size[0] / 2 if cx is None else cx
    while True:
        regular = font("NewYork.ttf", size, "Bold")
        italic = font("NewYorkItalic.ttf", size, "Bold Italic")
        lines = rich_lines(text)
        widths = [sum((italic if a else regular).getlength(s) for s, a in line) for line in lines]
        if max(widths) <= width_limit or size < 18:
            break
        size *= 0.94
    draw = ImageDraw.Draw(canvas)
    leading = size * 1.08
    y = top
    for line, line_width in zip(lines, widths):
        x = cx - line_width / 2
        for segment, accent in line:
            face = italic if accent else regular
            draw.text((x, y), segment, font=face, fill=theme["accent"] if accent else theme["text"])
            if accent:
                underline_y = y + size * 1.18
                seg_w = face.getlength(segment.rstrip(".,"))
                draw_wave(draw, x + size * 0.04, underline_y, max(8, seg_w - size * 0.08), size * 0.04, theme["accent"], max(2, int(size * 0.03)))
            x += face.getlength(segment)
        y += leading
    return y


def eyebrow(canvas, text, theme, y, size, cx=None):
    cx = canvas.size[0] / 2 if cx is None else cx
    face = font("SFNS.ttf", size, "Semibold")
    tracking = size * 0.22
    total = sum(face.getlength(c) + tracking for c in text) - tracking
    x = cx - total / 2
    draw = ImageDraw.Draw(canvas)
    rule = size * 1.4
    draw.line([(x - rule - size * 0.5, y + size * 0.62), (x - size * 0.5, y + size * 0.62)], fill=theme["eyebrow"], width=max(2, int(size * 0.09)))
    for c in text:
        draw.text((x, y), c, font=face, fill=theme["eyebrow"])
        x += face.getlength(c) + tracking
    x -= tracking
    draw.line([(x + size * 0.5, y + size * 0.62), (x + size * 0.5 + rule, y + size * 0.62)], fill=theme["eyebrow"], width=max(2, int(size * 0.09)))


def rounded_mask(size, radius, scale=3):
    big = Image.new("L", (size[0] * scale, size[1] * scale), 0)
    ImageDraw.Draw(big).rounded_rectangle([0, 0, big.size[0] - 1, big.size[1] - 1], radius * scale, fill=255)
    return big.resize(size, Image.LANCZOS)


def adapt_android_screen(raw_img):
    """Replaces iOS status-bar band & home-bar with a clean Android punch-hole top bar & gesture pill."""
    img = raw_img.copy().convert("RGBA")
    w, h = img.size
    draw = ImageDraw.Draw(img)
    # Sample top background color right below the iOS status bar (around y=145 on 2622h)
    top_band_h = int(h * 0.052)
    sample_y = min(h - 1, top_band_h + 12)
    bg_pixel = img.getpixel((int(w * 0.15), sample_y))
    draw.rectangle([0, 0, w, top_band_h], fill=bg_pixel)

    # Clean Android time & minimal status indicators
    is_dark = (bg_pixel[0] + bg_pixel[1] + bg_pixel[2]) / 3 < 100
    fg = (244, 238, 226, 235) if is_dark else (38, 33, 28, 235)
    time_font = font("SFNS.ttf", h * 0.017, "Semibold")
    draw.text((int(w * 0.08), int(top_band_h * 0.38)), "11:20", font=time_font, fill=fg)

    # Battery pill right side
    bx, by = int(w * 0.85), int(top_band_h * 0.44)
    bw, bh = int(w * 0.055), int(h * 0.013)
    draw.rounded_rectangle([bx, by, bx + bw, by + bh], int(bh * 0.25), outline=fg, width=max(2, int(w * 0.003)))
    draw.rounded_rectangle([bx + 3, by + 3, bx + bw - 3, by + bh - 3], int(bh * 0.15), fill=fg)

    # Android centered punch-hole camera
    cam_r = int(w * 0.018)
    cam_cx, cam_cy = int(w / 2), int(top_band_h * 0.56)
    draw.ellipse([cam_cx - cam_r, cam_cy - cam_r, cam_cx + cam_r, cam_cy + cam_r], fill=(10, 10, 10, 255))

    # Replace bottom indicator area cleanly with Android gesture pill
    bot_band_h = int(h * 0.028)
    bot_sample_y = max(0, h - bot_band_h - 8)
    bot_bg = img.getpixel((int(w * 0.5), bot_sample_y))
    draw.rectangle([0, h - bot_band_h, w, h], fill=bot_bg)
    pill_w, pill_h = int(w * 0.34), max(4, int(h * 0.004))
    px0, py0 = int((w - pill_w) / 2), int(h - bot_band_h * 0.55)
    draw.rounded_rectangle([px0, py0, px0 + pill_w, py0 + pill_h], pill_h // 2, fill=fg[:3] + (140,))
    return img.convert("RGB")


def android_device(screen, width):
    """Android flagship mockup (minimal bezel, sleek radius, punch-hole screen)."""
    bezel, body_radius, screen_radius = 0.024, 0.092, 0.074
    b = int(width * bezel)
    screen_w = width - 2 * b
    screen_h = int(screen.height * screen_w / screen.width)
    height = screen_h + 2 * b
    body = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    body.paste(Image.new("RGBA", (width, height), (110, 104, 98, 255)), (0, 0), rounded_mask((width, height), int(width * body_radius)))
    inner = max(2, int(width * 0.006))
    body.paste(
        Image.new("RGBA", (width - 2 * inner, height - 2 * inner), (18, 16, 15, 255)),
        (inner, inner),
        rounded_mask((width - 2 * inner, height - 2 * inner), int(width * body_radius) - inner),
    )
    shot = adapt_android_screen(screen).convert("RGBA").resize((screen_w, screen_h), Image.LANCZOS)
    body.paste(shot, (b, b), rounded_mask((screen_w, screen_h), int(width * screen_radius)))
    return body


def with_shadow(layer, blur, opacity, offset):
    pad = blur * 3
    out = Image.new("RGBA", (layer.width + 2 * pad, layer.height + 2 * pad), (0, 0, 0, 0))
    alpha = layer.split()[3].point(lambda a: int(a * opacity))
    shadow = Image.new("RGBA", layer.size, (20, 12, 6, 255))
    shadow.putalpha(alpha)
    out.alpha_composite(shadow, (pad + offset[0], pad + offset[1]))
    out = out.filter(ImageFilter.GaussianBlur(blur))
    out.alpha_composite(layer, (pad, pad))
    return out


def place(canvas, layer, cx, cy, angle=0):
    if angle:
        layer = layer.rotate(angle, resample=Image.BICUBIC, expand=True)
    canvas.alpha_composite(layer, (int(cx - layer.width / 2), int(cy - layer.height / 2)))


def callout(crop, width):
    image = crop.convert("RGBA")
    height = int(image.height * width / image.width)
    image = image.resize((width, height), Image.LANCZOS)
    radius = int(width * 0.045)
    border = max(3, int(width * 0.012))
    card = Image.new("RGBA", (width + 2 * border, height + 2 * border), (0, 0, 0, 0))
    card.paste(Image.new("RGBA", card.size, (255, 253, 248, 255)), (0, 0), rounded_mask(card.size, radius + border))
    card.paste(image, (border, border), rounded_mask((width, height), radius))
    return with_shadow(card, max(4, int(width * 0.03)), 0.42, (0, max(2, int(width * 0.02))))


def with_barcode(screen):
    pixels = np.asarray(screen.convert("L"))
    h = pixels.shape[0]
    band = pixels[int(h * 0.15):int(h * 0.485)]
    ys, xs = np.nonzero(band > 245)
    if len(xs) == 0:
        return screen
    left, right = xs.min(), xs.max()
    top, bottom = ys.min() + int(h * 0.15), ys.max() + int(h * 0.15)
    image = screen.copy().convert("RGBA")
    fw, fh = right - left, bottom - top
    label_w, label_h = int(fw * 0.62), int(fh * 0.62)
    label = Image.new("RGBA", (label_w, label_h), (0, 0, 0, 0))
    ImageDraw.Draw(label).rounded_rectangle([0, 0, label_w - 1, label_h - 1], max(6, int(label_h * 0.08)), fill=(250, 248, 242, 255))
    draw = ImageDraw.Draw(label)
    rng = np.random.default_rng(3)
    x, pad = label_w * 0.08, label_h * 0.12
    while x < label_w * 0.92:
        bar = label_w * rng.choice([0.008, 0.014, 0.022, 0.03])
        draw.rectangle([x, pad, x + bar, label_h - pad * 2.2], fill=(20, 18, 16, 255))
        x += bar + label_w * rng.choice([0.008, 0.014, 0.02])
    digits = font("SFNS.ttf", label_h * 0.13, "Medium")
    text = "8 000000 000001"
    draw.text(((label_w - digits.getlength(text)) / 2, label_h - pad * 1.9), text, font=digits, fill=(20, 18, 16, 255))
    label = label.rotate(-4, resample=Image.BICUBIC, expand=True)
    image.alpha_composite(label, (int(left + (fw - label.width) / 2), int(top + (fh - label.height) / 2)))
    glow = Image.new("RGBA", image.size, (0, 0, 0, 0))
    line_y = top + fh * 0.52
    ImageDraw.Draw(glow).line([(left + fw * 0.06, line_y), (right - fw * 0.06, line_y)], fill=(255, 70, 50, 255), width=max(4, int(fh * 0.03)))
    image.alpha_composite(glow.filter(ImageFilter.GaussianBlur(max(3, int(fh * 0.02)))))
    image.alpha_composite(glow)
    return image.convert("RGB")


def load_screens():
    files = os.listdir(IOS_ASSETS)
    loaded = {}
    for name in files:
        if name.endswith(".png"):
            loaded[name] = Image.open(os.path.join(IOS_ASSETS, name)).convert("RGB")
    return loaded


def compose_slide(slide, size, screens, crops, is_tablet=False):
    w, h = size
    theme = THEMES[slide["theme"]]
    canvas = Image.new("RGBA", (w, h), theme["bg"] + (255,))
    canvas.alpha_composite(grain((w, h), theme["grain"]))
    stitch(canvas, theme["stitch"], int(w * 0.032), max(8, int(w * 0.011)), max(2, int(w * 0.0025)))

    eyebrow_size = w * (0.022 if is_tablet else 0.026)
    eyebrow(canvas, slide["eyebrow"], theme, h * 0.055, eyebrow_size)
    headline_size = w * (0.072 if is_tablet else 0.092)
    bottom = draw_headline(canvas, slide["headline"], theme, h * 0.055 + eyebrow_size * 2.5, headline_size, w * 0.85)

    device_top = bottom + h * 0.035
    device_w = int(w * (0.64 if is_tablet else 0.78))
    scr = screens[slide["screen"]]
    if slide["screen"] == "12-scanner.png":
        scr = with_barcode(scr)

    if "screen2" in slide:
        back = android_device(screens[slide["screen2"]], int(device_w * 0.74))
        front = android_device(scr, int(device_w * 0.74))
        back_s = with_shadow(back, max(6, int(w * 0.025)), 0.5, (0, max(4, int(w * 0.02))))
        front_s = with_shadow(front, max(6, int(w * 0.025)), 0.5, (0, max(4, int(w * 0.02))))
        place(canvas, back_s.rotate(-6, resample=Image.BICUBIC, expand=True), w * 0.68, device_top + back.height / 2 + h * 0.01, 0)
        place(canvas, front_s.rotate(6, resample=Image.BICUBIC, expand=True), w * 0.32, device_top + front.height / 2 + h * 0.05, 0)
    else:
        phone = with_shadow(android_device(scr, device_w), max(6, int(w * 0.028)), 0.45, (0, max(4, int(w * 0.022))))
        cx = w / 2 + (w * 0.025 if slide["tilt"] < 0 else -w * 0.025 if slide["tilt"] > 0 else 0)
        cy = device_top + phone.height / 2 - w * 0.04 + abs(slide["tilt"]) * w * 0.004
        place(canvas, phone, cx, cy, slide["tilt"])

    for name, x, y, width, angle in slide["callouts"]:
        layer = callout(crops[name], int(w * width * 0.78))
        place(canvas, layer, w * x, max(h * y, device_top + layer.height * 0.55), angle)

    return canvas.convert("RGB")


def compose_feature_graphic(theme_name, eyebrow_txt, headline_txt, screen_names, screens):
    """Creates Play Console Feature Graphic: exact 1024x500 RGB PNG."""
    w, h = 1024, 500
    theme = THEMES[theme_name]
    canvas = Image.new("RGBA", (w, h), theme["bg"] + (255,))
    canvas.alpha_composite(grain((w, h), theme["grain"]))
    stitch(canvas, theme["stitch"], 20, 12, 2)

    device_w = 190
    phones_cx, phones_cy = w * 0.72, h * 0.55
    left_s, centre_s, right_s = (
        with_barcode(screens[n]) if n == "12-scanner.png" else screens[n]
        for n in screen_names
    )
    side_w = int(device_w * 0.85)
    for scr, dx, angle in ((left_s, -0.78, 7), (right_s, 0.78, -7)):
        layer = with_shadow(android_device(scr, side_w), 10, 0.42, (0, 8))
        place(canvas, layer, phones_cx + dx * device_w, phones_cy + 18, angle)
    place(canvas, with_shadow(android_device(centre_s, device_w), 12, 0.48, (0, 10)), phones_cx, phones_cy, 0)

    text_cx, text_w = w * 0.27, w * 0.40
    icon_size = 76
    eyebrow_size = 16
    headline_size = 48
    lines = headline_txt.count("\n") + 1
    block = icon_size * 1.28 + eyebrow_size * 2.4 + headline_size * (1.08 * lines + 0.15)
    top = (h - block) / 2
    icon = Image.open(APP_ICON).convert("RGBA").resize((icon_size, icon_size), Image.LANCZOS)
    rounded = Image.new("RGBA", icon.size, (0, 0, 0, 0))
    rounded.paste(icon, (0, 0), rounded_mask(icon.size, int(icon_size * 0.22)))
    place(canvas, with_shadow(rounded, 6, 0.35, (0, 4)), text_cx, top + icon_size / 2, 0)
    y = top + icon_size * 1.25
    eyebrow(canvas, eyebrow_txt, theme, y, eyebrow_size, text_cx)
    draw_headline(canvas, headline_txt, theme, y + eyebrow_size * 2.4, headline_size, text_w, text_cx)
    return canvas.convert("RGB")


def generate_play_icon():
    icon = Image.open(APP_ICON).convert("RGBA").resize((512, 512), Image.LANCZOS)
    out_path = os.path.join(OUT_DIR, "icon_512x512.png")
    icon.save(out_path, "PNG", optimize=True)
    print("wrote", out_path)


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    screens = load_screens()
    crops = {k: screens[src].crop(box) for k, (src, box) in CROPS.items()}

    generate_play_icon()

    compose_feature_graphic(
        "paper", "LA MIA DISPENSA", "Inquadra. Tocca.\n*Fatto.*",
        ("04-dispensa.png", "12-scanner.png", "18-analisi.png"), screens
    ).save(os.path.join(OUT_DIR, "feature_graphic_it_1024x500.png"), optimize=True)

    compose_feature_graphic(
        "paper", "MYPANTRY", "Scan it. Tap it.\n*Done.*",
        ("04-dispensa.png", "12-scanner.png", "18-analisi.png"), screens
    ).save(os.path.join(OUT_DIR, "feature_graphic_en_1024x500.png"), optimize=True)

    compose_feature_graphic(
        "ink", "LA MIA DISPENSA", "Zero sprechi,\n*insieme.*",
        ("08-sottocategoria-latticini.png", "21-classifica.png", "16-lista-dettaglio.png"), screens
    ).save(os.path.join(OUT_DIR, "feature_graphic_dark_it_1024x500.png"), optimize=True)
    print("wrote feature graphics")

    targets = [
        ("screenshots-phone-it", SLIDES_IT, (1080, 1920), False),
        ("screenshots-phone-en", SLIDES_EN, (1080, 1920), False),
        ("screenshots-tablet-7in-it", SLIDES_IT[:6], (1200, 1920), True),
        ("screenshots-tablet-10in-it", SLIDES_IT[:6], (1600, 2560), True),
    ]
    for folder, slides, size, is_tab in targets:
        d = os.path.join(OUT_DIR, folder)
        os.makedirs(d, exist_ok=True)
        for slide in slides:
            out = os.path.join(d, slide["name"] + ".png")
            compose_slide(slide, size, screens, crops, is_tablet=is_tab).save(out, optimize=True)
        print("wrote", d)


if __name__ == "__main__":
    main()
