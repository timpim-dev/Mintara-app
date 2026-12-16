#!/usr/bin/env python3
"""
Mintara 24-Second 60fps Material 3 Expressive Launch Video Renderer + EffectCraft Kit Exporter.
Renders:
  1) docs/launch-video/mintara-launch-1080p-60fps.mp4  (1920x1080 @ 60fps, H.264 + AAC)
  2) docs/launch-video/mintara-launch-shorts-60fps.mp4 (1080x1920 @ 60fps, H.264 + AAC)
  3) docs/launch-video/effectcraft-kit/                (60fps scene clips + transparent PNG bento/phone layers + audio)
"""

import math
import os
import struct
import subprocess
import wave
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = "/Users/lilly/Codes/mintara"
RAW_DIR = os.path.join(ROOT, "docs/launch-video/raw")
OUT_DIR = os.path.join(ROOT, "docs/launch-video")
KIT_DIR = os.path.join(OUT_DIR, "effectcraft-kit")
FFMPEG = "/opt/homebrew/bin/ffmpeg"

FPS = 60
DURATION = 24.0
TOTAL_FRAMES = int(FPS * DURATION)

# Mintara M3 Expressive Palette
BG_DARK = (19, 21, 16)
SURF = (27, 30, 22)
SURF_HI = (38, 43, 31)
TXT_MAIN = (238, 242, 229)
TXT_MUTED = (161, 171, 148)
LIME_ACCENT = (168, 213, 107)
LIME_BG = (35, 82, 5)
LIME_FG = (217, 247, 163)
BLUE_BG = (6, 76, 140)
BLUE_FG = (234, 244, 255)
PLUM_BG = (93, 19, 132)
PLUM_FG = (247, 216, 255)
RUST_BG = (139, 49, 0)
RUST_FG = (255, 237, 228)


def load_font(size: int, bold: bool = False):
    candidates = [
        "/System/Library/Fonts/Supplemental/Arial Bold.ttf" if bold else "/System/Library/Fonts/Supplemental/Arial.ttf",
        "/System/Library/Fonts/SFNS.ttf",
        "/System/Library/Fonts/Helvetica.ttc",
    ]
    for path in candidates:
        if os.path.exists(path):
            try:
                return ImageFont.truetype(path, size=size)
            except Exception:
                continue
    return ImageFont.load_default()


def spring_ease(t: float) -> float:
    t = max(0.0, min(1.0, t))
    return 1.0 - math.exp(-6.5 * t) * math.cos(3.2 * t)


def smoothstep(t: float) -> float:
    t = max(0.0, min(1.0, t))
    return t * t * (3.0 - 2.0 * t)


def make_scallop_polygon(cx: float, cy: float, radius: float, lobes: int, angle_rad: float, amp: float = 0.11, steps: int = 180):
    pts = []
    for i in range(steps):
        theta = (2.0 * math.pi * i) / steps
        r = radius * (1.0 + amp * math.sin(lobes * (theta - angle_rad)))
        pts.append((cx + r * math.cos(theta), cy + r * math.sin(theta)))
    return pts


def synthesize_soundtrack(wav_path: str, duration: float = DURATION, sr: int = 44100):
    """Generates a clean, warm modern electronic pad + gentle marimba pulse soundtrack matching the 6 video beats."""
    n_samples = int(duration * sr)
    # Warm Fmaj9 -> Dmin9 -> Bbmaj7 -> C6 progression across 24s
    chords = [
        (0.0, 3.0, [174.61, 220.00, 261.63, 329.63, 392.00]),
        (3.0, 7.5, [146.83, 220.00, 261.63, 329.63, 440.00]),
        (7.5, 11.5, [116.54, 174.61, 220.00, 261.63, 349.23]),
        (11.5, 15.5, [130.81, 196.00, 246.94, 293.66, 392.00]),
        (15.5, 20.5, [146.83, 220.00, 261.63, 349.23, 440.00]),
        (20.5, 24.0, [174.61, 261.63, 329.63, 392.00, 523.25]),
    ]
    transitions = [0.0, 3.0, 7.5, 11.5, 15.5, 20.5]
    arp_notes = [261.63, 329.63, 392.00, 523.25, 392.00, 329.63]

    buf = bytearray()
    for i in range(n_samples):
        t = i / sr
        # Global fade-in / fade-out
        env = min(1.0, t / 0.6) * min(1.0, max(0.0, (duration - t) / 1.4))

        # Warm ambient pad
        pad = 0.0
        for s_t, e_t, freqs in chords:
            if s_t - 0.4 <= t <= e_t + 0.4:
                w = smoothstep((t - (s_t - 0.4)) / 0.8) * (1.0 - smoothstep((t - (e_t - 0.4)) / 0.8))
                for k, f in enumerate(freqs):
                    detune = 1.0 + (k - 2) * 0.0012
                    pad += w * (0.045 / (1 + 0.25 * k)) * math.sin(2.0 * math.pi * f * detune * t)

        # Gentle 120BPM eighth-note marimba pulse
        step_dur = 0.25
        step_idx = int(t / step_dur)
        local_t = t - step_idx * step_dur
        arp_f = arp_notes[step_idx % len(arp_notes)]
        pluck_env = math.exp(-14.0 * local_t) * min(1.0, local_t / 0.006)
        pluck = 0.065 * pluck_env * (math.sin(2.0 * math.pi * arp_f * t) + 0.25 * math.sin(4.0 * math.pi * arp_f * t))

        # Subtle soft sub-chime on beat transitions
        chime = 0.0
        for tr in transitions:
            dt = t - tr
            if 0.0 <= dt < 0.75:
                chime += 0.08 * math.exp(-5.5 * dt) * math.sin(2.0 * math.pi * 659.25 * dt)

        val = max(-0.92, min(0.92, env * (pad + pluck + chime)))
        # Subtle stereo widening
        val_l = int(max(-32767, min(32767, val * 32767)))
        val_r = int(max(-32767, min(32767, (val * 0.96 + 0.02 * math.sin(2.0 * math.pi * 0.5 * t)) * 32767)))
        buf.extend(struct.pack("<hh", val_l, val_r))

    with wave.open(wav_path, "wb") as wf:
        wf.setnchannels(2)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        wf.writeframes(bytes(buf))


class ClipFrameReader:
    """Streams decoded RGB frames from a raw phone recording scaled cleanly to target phone viewport."""

    def __init__(self, mp4_path: str, target_w: int, target_h: int, fallback_png: str):
        self.target_w = target_w
        self.target_h = target_h
        self.frames = []
        if os.path.exists(mp4_path) and os.path.getsize(mp4_path) > 10_000:
            cmd = [
                FFMPEG, "-v", "error", "-i", mp4_path,
                "-vf", f"fps={FPS},scale={target_w}:{target_h}:flags=lanczos",
                "-f", "rawvideo", "-pix_fmt", "rgb24", "-"
            ]
            raw = subprocess.check_output(cmd)
            frame_bytes = target_w * target_h * 3
            count = len(raw) // frame_bytes
            for idx in range(count):
                chunk = raw[idx * frame_bytes:(idx + 1) * frame_bytes]
                self.frames.append(Image.frombytes("RGB", (target_w, target_h), chunk))
        if not self.frames:
            im = Image.open(fallback_png).convert("RGB").resize((target_w, target_h), Image.Resampling.LANCZOS)
            self.frames = [im]

    def get(self, idx: int) -> Image.Image:
        return self.frames[min(idx, len(self.frames) - 1)]


def build_phone_mask_and_frame(pw: int, ph: int, radius: int):
    # 2x supersampled mask for razor-sharp rounded corners
    ss = 2
    mask_hi = Image.new("L", (pw * ss, ph * ss), 0)
    ImageDraw.Draw(mask_hi).rounded_rectangle([0, 0, pw * ss - 1, ph * ss - 1], radius=radius * ss, fill=255)
    mask = mask_hi.resize((pw, ph), Image.Resampling.LANCZOS)

    # Outer bezel + soft shadow
    pad = 36
    bezel = Image.new("RGBA", (pw + pad * 2, ph + pad * 2), (0, 0, 0, 0))
    shadow = Image.new("RGBA", (pw + pad * 2, ph + pad * 2), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle(
        [pad - 4, pad + 8, pad + pw + 4, pad + ph + 14],
        radius=radius + 8,
        fill=(0, 0, 0, 165),
    )
    shadow = shadow.filter(ImageFilter.GaussianBlur(14))
    bezel.alpha_composite(shadow)

    border_hi = Image.new("RGBA", ((pw + 16) * ss, (ph + 16) * ss), (0, 0, 0, 0))
    d = ImageDraw.Draw(border_hi)
    d.rounded_rectangle([0, 0, (pw + 16) * ss - 1, (ph + 16) * ss - 1], radius=(radius + 8) * ss, fill=(36, 41, 30, 255), outline=(92, 106, 74, 210), width=4)
    border = border_hi.resize((pw + 16, ph + 16), Image.Resampling.LANCZOS)
    bezel.alpha_composite(border, (pad - 8, pad - 8))
    return mask, bezel, pad


def make_bento_card(w: int, h: int, bg_rgb, fg_rgb, badge: str, title: str, subtitle: str, radius: int = 34) -> Image.Image:
    ss = 2
    card_hi = Image.new("RGBA", (w * ss, h * ss), (0, 0, 0, 0))
    d = ImageDraw.Draw(card_hi)
    d.rounded_rectangle([0, 0, w * ss - 1, h * ss - 1], radius=radius * ss, fill=(*bg_rgb, 245), outline=(255, 255, 255, 34), width=3)
    card = card_hi.resize((w, h), Image.Resampling.LANCZOS)

    # Translucent pill badge via alpha_composite
    pill_layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    pd = ImageDraw.Draw(pill_layer)
    f_badge = load_font(16, bold=True)
    f_title = load_font(28, bold=True)
    f_sub = load_font(18, bold=False)

    bw = int(pd.textlength(badge, font=f_badge)) + 28
    pd.rounded_rectangle([24, 20, 24 + bw, 52], radius=16, fill=(255, 255, 255, 34))
    card.alpha_composite(pill_layer)

    draw = ImageDraw.Draw(card)
    draw.text((38, 27), badge, font=f_badge, fill=(*fg_rgb, 255))
    draw.text((24, 66), title, font=f_title, fill=(*fg_rgb, 255))
    draw.text((24, 108), subtitle, font=f_sub, fill=(*fg_rgb, 218))
    return card


def make_logo_badge(size: int) -> Image.Image:
    src = Image.open(os.path.join(ROOT, "docs/brand/mintara-logo.png")).convert("RGBA")
    art = src.crop(src.getbbox())
    ss = 2
    circle_hi = Image.new("RGBA", (size * ss, size * ss), (0, 0, 0, 0))
    ImageDraw.Draw(circle_hi).ellipse([0, 0, size * ss - 1, size * ss - 1], fill=(255, 255, 255, 255))
    circle = circle_hi.resize((size, size), Image.Resampling.LANCZOS)
    tw = int(size * 0.68)
    th = int(tw * (art.height / art.width))
    resized = art.resize((tw, th), Image.Resampling.LANCZOS)
    circle.alpha_composite(resized, ((size - tw) // 2, (size - th) // 2))
    return circle


def make_pfp_badge(size: int) -> Image.Image:
    pfp_path = os.path.join(ROOT, "composeApp/src/commonMain/composeResources/drawable/dev_pfp_wix.png")
    src = Image.open(pfp_path).convert("RGBA")
    src_resized = src.resize((size - 8, size - 8), Image.Resampling.LANCZOS)
    mask = Image.new("L", (size - 8, size - 8), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, size - 9, size - 9], fill=255)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(out).ellipse([0, 0, size - 1, size - 1], fill=(237, 228, 255, 255))
    out.paste(src_resized, (4, 4), mask)
    return out


SCENES = [
    {
        "start": 3.0, "end": 7.5, "clip": "clip01_home.mp4", "fallback": "01_home.png",
        "kicker": "MATERIAL 3 EXPRESSIVE",
        "headline": "Space-Filling.\nAnimated. Clear.",
        "sub": "Live reconciled balances, expandable 7-day Activity Pulse, and instant 1-tap Privacy Mode.",
        "c1": (LIME_BG, LIME_FG, "LOCAL-FIRST", "SQLite v8 Engine", "Works 100% offline with zero trackers"),
        "c2": (SURF_HI, TXT_MAIN, "PRIVACY SHIELD", "1-Tap Value Masking", "Hide balances instantly in public"),
    },
    {
        "start": 7.5, "end": 11.5, "clip": "clip02_money.mp4", "fallback": "02_money_accounts.png",
        "kicker": "PERSONAL FINANCE",
        "headline": "Accounts, Budgets\n& Recurring Bills.",
        "sub": "Full edit & delete control, multi-currency reconciliation, and smart local subscription scanning.",
        "c1": (BLUE_BG, BLUE_FG, "ATOMIC LEDGER", "Multi-Currency Ready", "Transfers never double-count spending"),
        "c2": (LIME_BG, LIME_FG, "SMART BUDGETS", "Threshold Alerts", "Visual progress bars & bill detection"),
    },
    {
        "start": 11.5, "end": 15.5, "clip": "clip03_work.mp4", "fallback": "03_work_commissions.png",
        "kicker": "CREATOR WORKFLOW",
        "headline": "Vinted-Style Chat &\nLive Request Links.",
        "sub": "Publish mobile-ready commission web pages and manage offers, statuses, and deposits in one thread.",
        "c1": (PLUM_BG, PLUM_FG, "PUBLIC PORTAL", "Shareable Web Links", "Mobile-adapted request pages in 1 tap"),
        "c2": (RUST_BG, RUST_FG, "ORDER PIPELINE", "Vinted-Style Thread", "Accept offers, chat & track milestones"),
    },
    {
        "start": 15.5, "end": 20.5, "clip": "clip04_tools.mp4", "fallback": "04_tools_print.png",
        "kicker": "MAKER & TRADE TOOLS",
        "headline": "3D Print Costing,\nAI Trade & Owed %.",
        "sub": "Filament + failure margin math, live Gemini/OpenAI trade valuation, and simple/compound interest.",
        "c1": (LIME_BG, LIME_FG, "3D PRINT & AI TRADE", "Live Market Pricing", "Spool/power math + AI resale estimates"),
        "c2": (BLUE_BG, BLUE_FG, "OWED & INTEREST", "Simple or Compound", "Track who owes you with period previews"),
    },
]


def render_video(out_mp4: str, width: int, height: int, wav_path: str, export_kit: bool = False):
    is_vertical = height > width
    pw = 410 if not is_vertical else 520
    ph = int(round(pw * (2424 / 1080)))
    if ph > int(height * (0.86 if not is_vertical else 0.58)):
        ph = int(height * (0.86 if not is_vertical else 0.58))
        pw = int(round(ph * (1080 / 2424)))

    phone_mask, phone_bezel, bpad = build_phone_mask_and_frame(pw, ph, radius=int(pw * 0.115))
    logo_lg = make_logo_badge(144 if not is_vertical else 160)
    logo_sm = make_logo_badge(54)
    pfp_badge = make_pfp_badge(76)

    readers = {}
    cards = {}
    card_w = 500 if not is_vertical else (width - 96)
    card_h = 154 if not is_vertical else 144
    for idx, sc in enumerate(SCENES):
        readers[idx] = ClipFrameReader(
            os.path.join(RAW_DIR, sc["clip"]),
            pw,
            ph,
            os.path.join(RAW_DIR, sc["fallback"]),
        )
        c1 = make_bento_card(card_w, card_h, *sc["c1"])
        c2 = make_bento_card(card_w, card_h, *sc["c2"])
        cards[idx] = (c1, c2)
        if export_kit:
            c1.save(os.path.join(KIT_DIR, f"overlay_scene{idx+2}_bento_top.png"))
            c2.save(os.path.join(KIT_DIR, f"overlay_scene{idx+2}_bento_bottom.png"))

    outro_reader = ClipFrameReader(
        os.path.join(RAW_DIR, "clip05_settings_about.mp4"),
        pw,
        ph,
        os.path.join(RAW_DIR, "05_settings.png"),
    )

    if export_kit:
        logo_lg.save(os.path.join(KIT_DIR, "overlay_mintara_logo_circle.png"))
        pfp_badge.save(os.path.join(KIT_DIR, "overlay_creator_7_starred_wix.png"))
        phone_bezel.save(os.path.join(KIT_DIR, "overlay_phone_bezel_frame.png"))

    f_hero = load_font(74 if not is_vertical else 64, bold=True)
    f_h1 = load_font(56 if not is_vertical else 48, bold=True)
    f_kicker = load_font(19, bold=True)
    f_sub = load_font(23 if not is_vertical else 21, bold=False)
    f_brand = load_font(26, bold=True)
    f_cta = load_font(24, bold=True)

    # Pre-build subtle dark vignette base
    base_bg = Image.new("RGBA", (width, height), (*BG_DARK, 255))

    cmd = [
        FFMPEG, "-y", "-v", "error",
        "-f", "rawvideo", "-pix_fmt", "rgba", "-s", f"{width}x{height}", "-r", str(FPS), "-i", "-",
        "-i", wav_path,
        "-c:v", "libx264", "-preset", "fast", "-crf", "18", "-pix_fmt", "yuv420p",
        "-c:a", "aac", "-b:a", "192k", "-shortest", "-movflags", "+faststart",
        out_mp4,
    ]
    proc = subprocess.Popen(cmd, stdin=subprocess.PIPE)

    for f_idx in range(TOTAL_FRAMES):
        t = f_idx / FPS
        canvas = base_bg.copy()
        draw = ImageDraw.Draw(canvas)

        # Ambient slowly rotating discreet M3 Expressive 12-lobe scallops (true alpha blend!)
        amb = Image.new("RGBA", (width, height), (0, 0, 0, 0))
        ad = ImageDraw.Draw(amb)
        ang1 = t * 0.22
        ang2 = -t * 0.17
        ad.polygon(make_scallop_polygon(width * 0.86, height * 0.16, min(width, height) * 0.34, 12, ang1), fill=(168, 213, 107, 16))
        ad.polygon(make_scallop_polygon(width * 0.12, height * 0.86, min(width, height) * 0.30, 12, ang2), fill=(185, 130, 245, 14))
        canvas.alpha_composite(amb)
        draw = ImageDraw.Draw(canvas)

        if t < 3.0:
            # BEAT 1: Brand Reveal (0.0s - 3.0s)
            p = spring_ease(t / 0.85)
            fade_out = 1.0 - smoothstep((t - 2.55) / 0.45)
            cx, cy = width // 2, int(height * 0.42 - (1.0 - p) * 40)

            # Rotating lime scallop behind logo
            halo_r = int(118 * (0.75 + 0.25 * p))
            draw.polygon(make_scallop_polygon(cx, cy, halo_r, 12, t * 0.75, amp=0.10), fill=(*LIME_BG, int(235 * fade_out)))
            draw.polygon(make_scallop_polygon(cx, cy, halo_r - 8, 12, t * 0.75, amp=0.10), outline=(*LIME_ACCENT, int(220 * fade_out)), width=3)

            lx = cx - logo_lg.width // 2
            ly = cy - logo_lg.height // 2
            canvas.alpha_composite(logo_lg, (lx, ly))

            title = "Mintara"
            tw = int(draw.textlength(title, font=f_hero))
            draw.text((cx - tw // 2, cy + 126), title, font=f_hero, fill=(*TXT_MAIN, int(255 * fade_out)))

            sub = "Material 3 Expressive • Offline-First Finance, Commissions & Creator Tools"
            if is_vertical:
                sub = "Offline-First Finance, Commissions & Tools"
            sw = int(draw.textlength(sub, font=f_sub))
            draw.text((cx - sw // 2, cy + 214), sub, font=f_sub, fill=(*TXT_MUTED, int(240 * fade_out)))

            pill = "v0.1.0-beta.1  •  Android  •  iOS  •  Self-Hostable Cloud"
            pw_txt = int(draw.textlength(pill, font=f_kicker)) + 44
            draw.rounded_rectangle([cx - pw_txt // 2, cy + 266, cx + pw_txt // 2, cy + 310], radius=22, fill=(*LIME_BG, int(235 * fade_out)))
            draw.text((cx - (pw_txt - 44) // 2, cy + 277), pill, font=f_kicker, fill=(*LIME_FG, int(255 * fade_out)))

        elif t < 20.5:
            # BEATS 2..5: Live 60fps Phone Choreography + Bento Callouts
            sc_idx = 0
            for idx, sc in enumerate(SCENES):
                if sc["start"] <= t < sc["end"]:
                    sc_idx = idx
                    break
            sc = SCENES[sc_idx]
            local_t = t - sc["start"]
            seg_len = sc["end"] - sc["start"]
            enter = spring_ease(local_t / 0.65)
            exit_fade = 1.0 - smoothstep((local_t - (seg_len - 0.35)) / 0.35)

            # Top-left persistent brand pill
            draw.rounded_rectangle([48, 38, 256, 106], radius=34, fill=(*SURF, 235))
            canvas.alpha_composite(logo_sm, (58, 45))
            draw.text((124, 56), "Mintara", font=f_brand, fill=(*TXT_MAIN, 255))

            # Render live phone screen frame
            clip_frame_idx = int(local_t * FPS)
            screen_rgb = readers[sc_idx].get(clip_frame_idx)

            if not is_vertical:
                phone_x = int(width * 0.63 + (1.0 - enter) * 90)
                phone_y = (height - ph) // 2
            else:
                phone_x = (width - pw) // 2
                phone_y = int(height * 0.36 + (1.0 - enter) * 70)

            canvas.alpha_composite(phone_bezel, (phone_x - bpad, phone_y - bpad))
            canvas.paste(screen_rgb, (phone_x, phone_y), phone_mask)

            # Left / Top Headline & Bento Cards
            tx = 64 if not is_vertical else 48
            ty = 152 if not is_vertical else 128
            kicker_w = int(draw.textlength(sc["kicker"], font=f_kicker)) + 32
            draw.rounded_rectangle([tx, ty, tx + kicker_w, ty + 38], radius=19, fill=(*LIME_BG, int(240 * exit_fade)))
            draw.text((tx + 16, ty + 9), sc["kicker"], font=f_kicker, fill=(*LIME_FG, int(255 * exit_fade)))

            for line_i, line in enumerate(sc["headline"].split("\n")):
                draw.text(
                    (tx, ty + 54 + line_i * (64 if not is_vertical else 54)),
                    line,
                    font=f_h1,
                    fill=(*TXT_MAIN, int(255 * exit_fade)),
                )

            if not is_vertical:
                # Wrap subtitle cleanly to 2 lines
                words = sc["sub"].split()
                mid = len(words) // 2 + 1
                l1, l2 = " ".join(words[:mid]), " ".join(words[mid:])
                draw.text((tx, ty + 196), l1, font=f_sub, fill=(*TXT_MUTED, int(235 * exit_fade)))
                draw.text((tx, ty + 226), l2, font=f_sub, fill=(*TXT_MUTED, int(235 * exit_fade)))

                c1, c2 = cards[sc_idx]
                c1_x = int(tx - (1.0 - spring_ease((local_t - 0.12) / 0.6)) * 80)
                c2_x = int(tx - (1.0 - spring_ease((local_t - 0.24) / 0.6)) * 80)
                canvas.alpha_composite(c1, (c1_x, ty + 286))
                canvas.alpha_composite(c2, (c2_x, ty + 458))
            else:
                c1, _ = cards[sc_idx]
                cy_bot = phone_y + ph + 34
                if cy_bot + c1.height < height - 24:
                    canvas.alpha_composite(c1, (48, cy_bot))

        else:
            # BEAT 6: Cloud + Self-Hosted + Creator Outro (20.5s - 24.0s)
            local_t = t - 20.5
            enter = spring_ease(local_t / 0.7)
            screen_rgb = outro_reader.get(int(local_t * FPS))

            if not is_vertical:
                phone_x = int(width * 0.65 + (1.0 - enter) * 70)
                phone_y = (height - ph) // 2
                canvas.alpha_composite(phone_bezel, (phone_x - bpad, phone_y - bpad))
                canvas.paste(screen_rgb, (phone_x, phone_y), phone_mask)

                tx = 72
                canvas.alpha_composite(logo_lg, (tx, 108))
                draw.text((tx + 168, 128), "Mintara", font=f_hero, fill=(*TXT_MAIN, 255))
                draw.text((tx + 172, 212), "Your Money. Your Commissions. Your Cloud.", font=f_sub, fill=(*LIME_FG, 255))

                # 5 DB / Self-Hosted Bento
                b1 = make_bento_card(
                    680, 152, PLUM_BG, PLUM_FG,
                    "CLOUD OR 1-COMMAND SELF-HOSTED",
                    "5 DBs: Postgres, MySQL, Supabase, Firebase, PB",
                    "64-bit AES-GCM attested official Docker image & Admin Control",
                )
                canvas.alpha_composite(b1, (tx, 294))

                # Creator card (7_starred_wix)
                draw.rounded_rectangle([tx, 472, tx + 680, 582], radius=32, fill=(*SURF, 255), outline=(92, 106, 74, 180), width=2)
                canvas.alpha_composite(pfp_badge, (tx + 20, 489))
                draw.text((tx + 114, 496), "Created by 7_starred_wix", font=f_brand, fill=(*TXT_MAIN, 255))
                draw.text((tx + 114, 532), "Open Beta Available Now • Android, iOS & Docker", font=f_sub, fill=(*TXT_MUTED, 255))

                # Lime CTA Pill
                draw.rounded_rectangle([tx, 616, tx + 680, 692], radius=38, fill=(*LIME_ACCENT, 255))
                cta_txt = "github.com/timpim-dev/Mintara-app"
                cw = int(draw.textlength(cta_txt, font=f_cta))
                draw.text((tx + (680 - cw) // 2, 640), cta_txt, font=f_cta, fill=(20, 33, 5, 255))
            else:
                cx = width // 2
                canvas.alpha_composite(logo_lg, (cx - logo_lg.width // 2, 120))
                t1 = "Mintara"
                draw.text((cx - int(draw.textlength(t1, font=f_hero)) // 2, 304), t1, font=f_hero, fill=(*TXT_MAIN, 255))
                phone_x = (width - pw) // 2
                phone_y = 430
                canvas.alpha_composite(phone_bezel, (phone_x - bpad, phone_y - bpad))
                canvas.paste(screen_rgb, (phone_x, phone_y), phone_mask)

                draw.rounded_rectangle([64, height - 180, width - 64, height - 104], radius=38, fill=(*LIME_ACCENT, 255))
                cta_txt = "github.com/timpim-dev/Mintara-app"
                cw = int(draw.textlength(cta_txt, font=f_cta))
                draw.text((cx - cw // 2, height - 156), cta_txt, font=f_cta, fill=(20, 33, 5, 255))

        proc.stdin.write(canvas.tobytes())

    proc.stdin.close()
    proc.wait()
    if proc.returncode != 0:
        raise RuntimeError(f"ffmpeg failed with exit code {proc.returncode}")


def export_effectcraft_scene_clips(wav_path: str):
    """Exports normalized 60fps 1080x2424 clean scene clips + master stems into docs/launch-video/effectcraft-kit/."""
    os.makedirs(KIT_DIR, exist_ok=True)
    # Copy soundtrack
    subprocess.run(["cp", wav_path, os.path.join(KIT_DIR, "mintara_soundtrack_24s.wav")], check=True)
    raw_clips = [
        ("clip01_home.mp4", "scene02_home_privacy_60fps.mp4"),
        ("clip02_money.mp4", "scene03_money_budgets_60fps.mp4"),
        ("clip03_work.mp4", "scene04_work_commissions_links_60fps.mp4"),
        ("clip04_tools.mp4", "scene05_tools_print_trade_owed_60fps.mp4"),
        ("clip05_settings_about.mp4", "scene06_settings_about_60fps.mp4"),
    ]
    for src_name, dst_name in raw_clips:
        src_p = os.path.join(RAW_DIR, src_name)
        if os.path.exists(src_p):
            subprocess.run([
                FFMPEG, "-y", "-v", "error", "-i", src_p,
                "-vf", "fps=60", "-c:v", "libx264", "-preset", "fast", "-crf", "17", "-pix_fmt", "yuv420p",
                os.path.join(KIT_DIR, dst_name),
            ], check=True)

    # Also render a transparent rotating 12-lobe scallop loop (ProRes 4444 .mov with alpha) for EffectCraft layering!
    scallop_mov = os.path.join(KIT_DIR, "overlay_rotating_scallop_alpha.mov")
    cmd = [
        FFMPEG, "-y", "-v", "error",
        "-f", "rawvideo", "-pix_fmt", "rgba", "-s", "512x512", "-r", "60", "-i", "-",
        "-c:v", "prores_ks", "-profile:v", "4444", "-pix_fmt", "yuva444p10le",
        scallop_mov,
    ]
    p = subprocess.Popen(cmd, stdin=subprocess.PIPE)
    for i in range(240):  # seamless 4-second 60fps loop
        im = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        ang = (2.0 * math.pi * i) / (240 * 12)
        d.polygon(make_scallop_polygon(256, 256, 210, 12, ang, amp=0.10), fill=(*LIME_BG, 235))
        d.polygon(make_scallop_polygon(256, 256, 200, 12, ang, amp=0.10), outline=(*LIME_ACCENT, 255), width=4)
        p.stdin.write(im.tobytes())
    p.stdin.close()
    p.wait()


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    os.makedirs(KIT_DIR, exist_ok=True)
    wav_path = os.path.join(OUT_DIR, "mintara-soundtrack.wav")
    print("[1/4] Synthesizing stereo 24s launch soundtrack...")
    synthesize_soundtrack(wav_path)

    out_1080p = os.path.join(OUT_DIR, "mintara-launch-1080p-60fps.mp4")
    print("[2/4] Rendering 1920x1080 @ 60fps Landscape Launch Video + EffectCraft overlays...")
    render_video(out_1080p, 1920, 1080, wav_path, export_kit=True)

    out_shorts = os.path.join(OUT_DIR, "mintara-launch-shorts-60fps.mp4")
    print("[3/4] Rendering 1080x1920 @ 60fps Vertical Shorts/Reels Launch Video...")
    render_video(out_shorts, 1080, 1920, wav_path, export_kit=False)

    print("[4/4] Exporting EffectCraft 60fps scene clips & ProRes 4444 alpha scallop loop...")
    export_effectcraft_scene_clips(wav_path)
    print("DONE!", out_1080p, out_shorts)


if __name__ == "__main__":
    main()
