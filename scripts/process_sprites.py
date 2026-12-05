#!/usr/bin/env python3
"""
Alpha-cut, interior cutout, 2px magenta despill, deterministic 16-bit pixel
synthesis for quota-blocked sprites, resize, and dark checkerboard contact-sheet
QA processor for Pond Hopper.
"""

from __future__ import annotations

import glob
import math
import os
from collections import deque
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/6d516798-4dc2-445f-ba83-2bf05def78e8"
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")
CONTACT_PATH = os.path.join(ART_DIR, "scratch", "pond_hopper_contact_sheet.png")

BACKDROPS = [
    "bg_biome_meadow",
    "bg_biome_twilight",
    "bg_biome_autumn",
    "bg_biome_neon",
    "bg_biome_bayou",
]

# (name, target_dim, mode: 'h' = target height, 'w' = target width)
SPRITES: list[tuple[str, int, str]] = [
    # Player & Family (6)
    ("frog_idle", 38, "h"),
    ("frog_hop", 44, "h"),
    ("frog_superhop", 48, "h"),
    ("frog_home", 36, "h"),
    ("lady_frog", 32, "h"),
    ("fx_frog_bonk", 42, "h"),
    # Highway Vehicles (6)
    ("car_yellow", 44, "w"),
    ("car_sedan", 46, "w"),
    ("car_racer", 50, "w"),
    ("truck_bulldozer", 54, "w"),
    ("truck_semi", 96, "w"),
    ("car_hover_neon", 48, "w"),
    # River Platforms (7)
    ("log_short", 84, "w"),
    ("log_medium", 126, "w"),
    ("log_long", 176, "w"),
    ("turtle_surface_1", 38, "h"),
    ("turtle_surface_2", 38, "h"),
    ("turtle_half", 38, "h"),
    ("alligator_closed", 116, "w"),
    # Predators & Hazards (6)
    ("alligator_open", 116, "w"),
    ("bay_croc_peek", 40, "h"),
    ("bay_croc_open", 46, "h"),
    ("snake_1", 56, "w"),
    ("snake_2", 56, "w"),
    ("otter_swim", 42, "w"),
    # Home Bays & Bonuses (7)
    ("bay_lilypad", 56, "h"),
    ("bay_shrub", 48, "h"),
    ("bonus_fly", 30, "h"),
    ("bonus_dragonfly_1", 34, "h"),
    ("bonus_dragonfly_2", 34, "h"),
    ("bonus_clock_beetle", 32, "h"),
    ("fx_splash_ring", 44, "h"),
]


def find_latest(name: str, prefer_index: int = -1) -> str:
    matches = sorted(glob.glob(os.path.join(ART_DIR, f"{name}_*.jpg")))
    if not matches:
        matches = sorted(glob.glob(os.path.join(ART_DIR, f"{name}.jpg")))
    if not matches:
        raise FileNotFoundError(f"Missing generated image for {name} in {ART_DIR}")
    return matches[prefer_index]


def process_backdrop(name: str) -> Image.Image:
    img = Image.open(find_latest(name)).convert("RGB")
    img = img.resize((576, 1024), Image.Resampling.LANCZOS)
    img = ImageEnhance.Brightness(img).enhance(0.76)
    arr = np.array(img, dtype=np.float32)
    h, w, _ = arr.shape
    yy, xx = np.mgrid[0:h, 0:w]
    nx = (xx / w - 0.5) * 2.0
    ny = (yy / h - 0.5) * 2.0
    vig = np.clip(1.0 - 0.28 * (nx * nx * 0.55 + ny * ny * 0.45), 0.58, 1.0)[..., None]
    out = Image.fromarray(np.clip(arr * vig, 0, 255).astype(np.uint8), mode="RGB")
    os.makedirs(OUT_DIR, exist_ok=True)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def is_magenta_bg(r: int, g: int, b: int, ref_r: float, ref_g: float, ref_b: float) -> bool:
    dist = math.sqrt((r - ref_r) ** 2 + (g - ref_g) ** 2 + (b - ref_b) ** 2)
    if dist <= 78.0:
        return True
    return r > 150 and b > 150 and g < min(r, b) * 0.65 and abs(r - b) < 90


def alpha_cut_jpg(path: str) -> Image.Image:
    arr = np.array(Image.open(path).convert("RGBA"), dtype=np.uint8)
    h, w, _ = arr.shape

    corners = [arr[2, 2, :3], arr[2, w - 3, :3], arr[h - 3, 2, :3], arr[h - 3, w - 3, :3]]
    ref_r, ref_g, ref_b = [float(np.median([c[i] for c in corners])) for i in range(3)]

    bg_mask = np.zeros((h, w), dtype=bool)
    visited = np.zeros((h, w), dtype=bool)
    q: deque[tuple[int, int]] = deque()

    for x in range(w):
        for y in (0, h - 1):
            r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
            if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                visited[y, x] = True
                q.append((y, x))
    for y in range(h):
        for x in (0, w - 1):
            if not visited[y, x]:
                r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    visited[y, x] = True
                    q.append((y, x))

    while q:
        cy, cx = q.popleft()
        bg_mask[cy, cx] = True
        for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            ny, nx = cy + dy, cx + dx
            if 0 <= ny < h and 0 <= nx < w and not visited[ny, nx]:
                visited[ny, nx] = True
                r, g, b = int(arr[ny, nx, 0]), int(arr[ny, nx, 1]), int(arr[ny, nx, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    q.append((ny, nx))

    r_ch, g_ch, b_ch = arr[:, :, 0].astype(np.int16), arr[:, :, 1].astype(np.int16), arr[:, :, 2].astype(np.int16)
    min_rb = np.minimum(r_ch, b_ch)
    bg_mask |= (r_ch > 180) & (b_ch > 180) & (g_ch < min_rb * 0.55) & (np.abs(r_ch - b_ch) < 85)

    nbr_bg = (
        np.roll(bg_mask, -1, axis=0) | np.roll(bg_mask, 1, axis=0)
        | np.roll(bg_mask, -1, axis=1) | np.roll(bg_mask, 1, axis=1)
    )
    bg_mask |= nbr_bg & (r_ch > 165) & (b_ch > 165) & (g_ch < min_rb * 0.68) & (np.abs(r_ch - b_ch) < 95)
    arr[bg_mask, 3] = 0

    dilated = bg_mask.copy()
    for _ in range(2):
        dilated = (
            dilated | np.roll(dilated, -1, axis=0) | np.roll(dilated, 1, axis=0)
            | np.roll(dilated, -1, axis=1) | np.roll(dilated, 1, axis=1)
        )
    ys, xs = np.where(dilated & (~bg_mask))
    for y, x in zip(ys, xs):
        r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
        if r > g + 28 and b > g + 28:
            lum = int(0.3 * r + 0.59 * g + 0.11 * b)
            arr[y, x, 0] = min(r, max(g, lum))
            arr[y, x, 2] = min(b, max(g, lum))
            if g < min(r, b) * 0.78 and (r + b) > 260:
                arr[y, x, 3] = 64

    out_arr = np.array(arr, dtype=np.uint8)
    out_arr[out_arr[:, :, 3] < 16, 3] = 0
    out = Image.fromarray(out_arr, mode="RGBA")
    bbox = out.getbbox()
    if bbox:
        out = out.crop((max(0, bbox[0] - 2), max(0, bbox[1] - 2), min(w, bbox[2] + 2), min(h, bbox[3] + 2)))
    return out


def resize_and_save(img: Image.Image, name: str, target_dim: int, mode: str) -> Image.Image:
    out = img
    if mode == "w" and out.width > 0:
        nh = max(1, int(round(out.height * (target_dim / float(out.width)))))
        out = out.resize((target_dim, nh), Image.Resampling.LANCZOS)
    elif mode == "h" and out.height > 0:
        nw = max(1, int(round(out.width * (target_dim / float(out.height)))))
        out = out.resize((nw, target_dim), Image.Resampling.LANCZOS)
    os.makedirs(OUT_DIR, exist_ok=True)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def add_pixel_outline(img: Image.Image, outline_rgba=(14, 24, 18, 255)) -> Image.Image:
    arr = np.array(img, dtype=np.uint8)
    alpha = arr[:, :, 3] > 80
    nbr = (
        np.roll(alpha, -1, axis=0) | np.roll(alpha, 1, axis=0)
        | np.roll(alpha, -1, axis=1) | np.roll(alpha, 1, axis=1)
    )
    edge = nbr & (~alpha)
    arr[edge] = outline_rgba
    return Image.fromarray(arr, mode="RGBA")


def synth_bay_croc_open() -> Image.Image:
    # Derive directly from top-down bay_croc_peek so colors & perspective match 1:1
    peek = alpha_cut_jpg(find_latest("bay_croc_peek")).resize((42, 46), Image.Resampling.LANCZOS)
    w, h = peek.size
    canvas = Image.new("RGBA", (w + 10, h + 6), (0, 0, 0, 0))
    # Upper skull + eyes (top 48%)
    skull = peek.crop((0, 0, w, int(h * 0.50)))
    canvas.alpha_composite(skull, (5, 0))

    # Open mouth interior & fierce white teeth pointing downward
    d = ImageDraw.Draw(canvas)
    cx = (w + 10) // 2
    y0 = int(h * 0.44)
    y1 = h + 3
    d.polygon([(cx - 15, y0), (cx + 15, y0), (cx + 11, y1), (cx - 11, y1)], fill=(127, 29, 29, 255))
    d.polygon([(cx - 11, y0 + 2), (cx + 11, y0 + 2), (cx + 7, y1 - 3), (cx - 7, y1 - 3)], fill=(180, 50, 35, 255))

    # Left and right armored jaw rims
    left_jaw = peek.crop((0, int(h * 0.46), w // 2, h)).rotate(-14, expand=True, resample=Image.Resampling.BICUBIC)
    right_jaw = peek.crop((w // 2, int(h * 0.46), w, h)).rotate(14, expand=True, resample=Image.Resampling.BICUBIC)
    canvas.alpha_composite(left_jaw, (0, int(h * 0.44)))
    canvas.alpha_composite(right_jaw, (cx + 2, int(h * 0.44)))

    # Crisp white teeth along inner jaw edges
    for ty in range(y0 + 4, y1 - 3, 5):
        d.polygon([(cx - 11, ty), (cx - 6, ty + 2), (cx - 11, ty + 4)], fill=(248, 250, 252, 255))
        d.polygon([(cx + 11, ty), (cx + 6, ty + 2), (cx + 11, ty + 4)], fill=(248, 250, 252, 255))

    bbox = canvas.getbbox()
    return canvas.crop(bbox) if bbox else canvas


def synth_dragonfly_pair() -> tuple[Image.Image, Image.Image]:
    df1 = alpha_cut_jpg(find_latest("bonus_dragonfly_2"))
    w, h = df1.size
    body_left = int(w * 0.41)
    body_right = int(w * 0.59)
    canvas = Image.new("RGBA", (w, int(h * 1.15)), (0, 0, 0, 0))

    left_wing = df1.crop((0, 0, body_left + 4, h)).rotate(-24, expand=True, resample=Image.Resampling.BICUBIC)
    right_wing = df1.crop((body_right - 4, 0, w, h)).rotate(24, expand=True, resample=Image.Resampling.BICUBIC)
    center_body = df1.crop((body_left, 0, body_right, h))

    cy = int(h * 0.08)
    canvas.alpha_composite(left_wing, (max(0, int(body_left - left_wing.width * 0.72)), cy + int(h * 0.14)))
    canvas.alpha_composite(right_wing, (max(0, int(body_right - right_wing.width * 0.28)), cy + int(h * 0.14)))
    canvas.alpha_composite(center_body, (body_left, cy))
    bbox = canvas.getbbox()
    if bbox:
        canvas = canvas.crop(bbox)
    return df1, canvas


def synth_bay_lilypad() -> Image.Image:
    s = 64
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.pieslice([4, 4, s - 4, s - 4], start=305, end=245, fill=(22, 163, 74, 255))
    d.pieslice([7, 7, s - 7, s - 7], start=305, end=245, fill=(34, 197, 94, 255))
    cx, cy = s // 2, s // 2
    for ang in (20, 75, 130, 185, 235, 315):
        rad = math.radians(ang)
        d.line([(cx, cy), (cx + int(22 * math.cos(rad)), cy + int(22 * math.sin(rad)))], fill=(21, 128, 61, 255), width=2)
    d.arc([8, 8, s - 8, s - 8], start=110, end=225, fill=(134, 239, 172, 255), width=2)
    d.ellipse([18, 16, 32, 30], fill=(254, 249, 195, 255))
    d.ellipse([21, 19, 29, 27], fill=(250, 204, 21, 255))
    return add_pixel_outline(img, (10, 42, 24, 255))


def synth_bay_shrub() -> Image.Image:
    s = 56
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    lobes = [
        (16, 20, 14, (20, 83, 45, 255)),
        (40, 20, 14, (20, 83, 45, 255)),
        (18, 38, 14, (21, 128, 61, 255)),
        (38, 38, 14, (21, 128, 61, 255)),
        (28, 14, 13, (22, 163, 74, 255)),
        (28, 29, 16, (34, 197, 94, 255)),
    ]
    for cx, cy, r, col in lobes:
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=col)
    for hx, hy in [(23, 21), (34, 23), (27, 11), (17, 32)]:
        d.ellipse([hx - 4, hy - 3, hx + 4, hy + 3], fill=(134, 239, 172, 255))
    for bx, by in [(17, 22), (37, 26), (26, 36), (31, 16)]:
        d.ellipse([bx - 2, by - 2, bx + 2, by + 2], fill=(245, 158, 11, 255))
    return add_pixel_outline(img, (11, 36, 20, 255))


def synth_bonus_fly() -> Image.Image:
    s = 40
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(19, 18), (6, 10), (4, 22), (17, 23)], fill=(186, 230, 253, 225))
    d.polygon([(21, 18), (34, 10), (36, 22), (23, 23)], fill=(186, 230, 253, 225))
    d.line([(17, 19), (7, 14)], fill=(56, 189, 248, 255), width=1)
    d.line([(23, 19), (33, 14)], fill=(56, 189, 248, 255), width=1)
    d.ellipse([15, 14, 25, 30], fill=(37, 99, 235, 255))
    d.ellipse([16, 18, 24, 28], fill=(96, 165, 250, 255))
    d.ellipse([16, 9, 24, 17], fill=(30, 58, 138, 255))
    d.ellipse([15, 9, 19, 13], fill=(250, 204, 21, 255))
    d.ellipse([21, 9, 25, 13], fill=(250, 204, 21, 255))
    return add_pixel_outline(img, (12, 20, 44, 255))


def synth_clock_beetle() -> Image.Image:
    s = 44
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for ly in (15, 22, 29):
        d.line([(8, ly), (14, ly)], fill=(180, 83, 9, 255), width=2)
        d.line([(30, ly), (36, ly)], fill=(180, 83, 9, 255), width=2)
    d.ellipse([12, 10, 32, 35], fill=(217, 119, 6, 255))
    d.ellipse([14, 12, 30, 32], fill=(250, 204, 21, 255))
    d.ellipse([17, 7, 27, 14], fill=(146, 64, 14, 255))
    d.ellipse([17, 17, 27, 27], fill=(14, 116, 144, 255))
    d.line([(22, 17), (22, 22), (26, 22)], fill=(248, 250, 252, 255), width=2)
    return add_pixel_outline(img, (38, 20, 6, 255))


def synth_splash_ring() -> Image.Image:
    s = 56
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.arc([8, 8, s - 8, s - 8], start=0, end=360, fill=(34, 211, 238, 235), width=4)
    d.arc([12, 12, s - 12, s - 12], start=0, end=360, fill=(240, 249, 255, 245), width=2)
    for i in range(10):
        ang = math.radians(i * 36.0 + 14.0)
        rx = int(s * 0.5 + 23.0 * math.cos(ang))
        ry = int(s * 0.5 + 23.0 * math.sin(ang))
        d.ellipse([rx - 2, ry - 2, rx + 2, ry + 2], fill=(224, 242, 254, 250))
    return img


def build_contact_sheet(
    backdrops: list[tuple[str, Image.Image]],
    sprites: list[tuple[str, Image.Image]],
) -> None:
    os.makedirs(os.path.dirname(CONTACT_PATH), exist_ok=True)
    cols = 6
    cell_w, cell_h = 220, 170
    bg_rows = 1
    sprite_rows = (len(sprites) + cols - 1) // cols
    sheet_w = cols * cell_w
    sheet_h = bg_rows * 250 + sprite_rows * cell_h

    sheet = Image.new("RGB", (sheet_w, sheet_h), (28, 20, 18))
    draw = ImageDraw.Draw(sheet)

    tile = 16
    for y in range(0, sheet_h, tile):
        for x in range(0, sheet_w, tile):
            if ((x // tile) + (y // tile)) % 2 == 1:
                draw.rectangle([x, y, x + tile - 1, y + tile - 1], fill=(44, 32, 28))

    for idx, (name, img) in enumerate(backdrops):
        cx = idx * 215 + 18
        thumb = img.copy()
        thumb.thumbnail((120, 210), Image.Resampling.LANCZOS)
        sheet.paste(thumb, (cx, 12))
        draw.text((cx, 226), name, fill=(248, 250, 252))

    y_off = bg_rows * 250
    for idx, (name, img) in enumerate(sprites):
        col = idx % cols
        row = idx // cols
        x0 = col * cell_w
        y0 = y_off + row * cell_h
        draw.rectangle([x0 + 2, y0 + 2, x0 + cell_w - 3, y0 + cell_h - 3], outline=(70, 82, 110))

        disp = img.copy()
        max_fit = 110
        scale = min(max_fit / max(1, disp.width), max_fit / max(1, disp.height), 2.5)
        disp = disp.resize(
            (max(1, int(disp.width * scale)), max(1, int(disp.height * scale))),
            Image.Resampling.NEAREST,
        )
        px = x0 + (cell_w - disp.width) // 2
        py = y0 + (cell_h - 24 - disp.height) // 2
        sheet.paste(disp, (px, py), disp)
        draw.text((x0 + 8, y0 + cell_h - 20), f"{name} ({img.width}x{img.height})", fill=(248, 250, 252))

    sheet.save(CONTACT_PATH, optimize=True)
    print(f"Saved contact sheet: {CONTACT_PATH}")


def main() -> None:
    processed_bgs = [(name, process_backdrop(name)) for name in BACKDROPS]

    df1, df2 = synth_dragonfly_pair()
    synthesized: dict[str, Image.Image] = {
        "bay_croc_open": synth_bay_croc_open(),
        "bay_lilypad": synth_bay_lilypad(),
        "bay_shrub": synth_bay_shrub(),
        "bonus_fly": synth_bonus_fly(),
        "bonus_dragonfly_1": df1,
        "bonus_dragonfly_2": df2,
        "bonus_clock_beetle": synth_clock_beetle(),
        "fx_splash_ring": synth_splash_ring(),
    }

    processed_sprites: list[tuple[str, Image.Image]] = []
    for name, dim, mode in SPRITES:
        if name in synthesized:
            raw_img = synthesized[name]
        else:
            raw_img = alpha_cut_jpg(find_latest(name))
        out = resize_and_save(raw_img, name, dim, mode)
        processed_sprites.append((name, out))

    build_contact_sheet(processed_bgs, processed_sprites)
    print(f"Processed {len(processed_bgs)} backdrops and {len(processed_sprites)} sprites.")


if __name__ == "__main__":
    main()
