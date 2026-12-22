"""Draws the capes, wings and the screen edge. Needs Pillow and numpy. Usage: python make_looks.py <textures folder>"""
import math, os, random, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

out = sys.argv[1]
rng = np.random.default_rng(7)
random.seed(7)


def save(folder, name, img):
    os.makedirs(os.path.join(out, folder), exist_ok=True)
    img.save(os.path.join(out, folder, name + ".png"), optimize=True)


def noise(w, h, cells, octaves=5):
    total = np.zeros((h, w))
    weight = 0
    for o in range(octaves):
        n = cells * 2 ** o
        small = Image.fromarray((rng.random((max(2, n * h // w), n)) * 255).astype("uint8"))
        total += np.asarray(small.resize((w, h), Image.BICUBIC), float) / 255 / 2 ** o
        weight += 1 / 2 ** o
    return total / weight


def ramp(t, stops):
    t = np.clip(t, 0, 1)
    return np.stack([np.interp(t, [s[0] for s in stops], [s[1][c] for s in stops]) for c in range(3)], -1)


def picture(a):
    return Image.fromarray(np.clip(a, 0, 255).astype("uint8"))


# ---- capes, 10 x 16 like the cape itself
W, H = 320, 512
y, x = np.mgrid[0:H, 0:W] / np.array([H, W]).reshape(2, 1, 1)

n = noise(W, H, 3)
a = ramp(y * .5 + n * .2, [(0, (6, 10, 28)), (.6, (10, 24, 44)), (1, (5, 8, 20))])
for center, color, width in ((.32, (60, 240, 180), .11), (.5, (60, 170, 255), .08), (.68, (170, 90, 255), .12)):
    wave = center + .13 * np.sin(y * 6 + center * 9) + (n - .5) * .5
    a += np.exp(-((x - wave) / width) ** 2)[..., None] * np.array(color) * (np.sin(np.clip(y, 0, 1) * math.pi) ** .7)[..., None]
save("cape", "aurora", picture(a).resize((160, 256), Image.LANCZOS))

n, m = noise(W, H, 3), noise(W, H, 4)
a = ramp(n * 1.5 - .3, [(0, (6, 5, 18)), (.45, (44, 18, 92)), (.7, (150, 50, 170)), (1, (255, 170, 220))]) * (.35 + m[..., None] * 1.1)
img = picture(a)
d = ImageDraw.Draw(img)
for _ in range(230):
    px, py, r = random.random() * W, random.random() * H, random.random() ** 3 * 2.4 + .5
    d.ellipse((px - r, py - r, px + r, py + r), fill=random.choice([(255, 255, 255), (200, 220, 255), (255, 225, 200)]))
save("cape", "galaxy", img.resize((160, 256), Image.LANCZOS))

n = noise(W, H, 4)
heat = np.clip(y * 1.25 - .2 + (n - .5) * 1.1, 0, 1)
save("cape", "flame", picture(ramp(heat, [(0, (22, 6, 10)), (.35, (120, 16, 14)), (.6, (240, 84, 18)), (.82, (255, 190, 50)), (1, (255, 244, 190))])).resize((160, 256), Image.LANCZOS))

# Gray, so that the mod can give it the player's color.
shade = 150 + 70 * (1 - y) + 14 * np.sin(x * 22)
img = picture(np.repeat(shade[..., None], 3, -1))
d = ImageDraw.Draw(img)
d.rectangle((10, 10, W - 11, H - 11), outline=(255, 255, 255), width=5)
logo = [(160, 140), (238, 320), (160, 278), (82, 320)]
d.polygon(logo, fill=(255, 255, 255))
d.polygon([(160, 208), (182, 258), (160, 246), (138, 258)], fill=(150, 150, 150))
save("cape", "plain", img.resize((160, 256), Image.LANCZOS))

# ---- wings: the shoulder is at the left edge, 55 % down; gray for the player's color
S = 1024


def finish(name, img):
    save("wings", name, img.resize((256, 256), Image.LANCZOS))


def feather(img, base, angle, length, width, light):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    dx, dy = math.cos(angle), math.sin(angle)
    left, right = [], []
    for i in range(25):
        t = i / 24
        half = width * (math.sin(min(1, t * 1.35 + .12) * math.pi / 2)) * (1 if t < .72 else math.sqrt(max(0, 1 - ((t - .72) / .28) ** 2)))
        px, py = base[0] + dx * length * t, base[1] + dy * length * t
        left.append((px - dy * half, py + dx * half))
        right.append((px + dy * half, py - dx * half))
    d.polygon(left + right[::-1], fill=(light,) * 3 + (255,), outline=(max(0, light - 70),) * 3 + (255,), width=5)
    d.line([base, (base[0] + dx * length * .9, base[1] + dy * length * .9)], fill=(max(0, light - 45),) * 3 + (255,), width=5)
    img.alpha_composite(layer)


def arm(t):
    """The bone from the shoulder up to the wrist and out to the tip."""
    p = [(20, 565), (170, 190), (400, 60), (610, 190)]
    s = 1 - t
    return tuple(s ** 3 * p[0][i] + 3 * s * s * t * p[1][i] + 3 * s * t * t * p[2][i] + t ** 3 * p[3][i] for i in (0, 1))


img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
for count, scale, light, start in ((17, 1, 205, .06), (16, .66, 226, .03), (15, .36, 246, 0)):
    for i in range(count):
        t = start + (1 - start) * (i / (count - 1))
        feather(img, arm(t), math.radians(104 - 82 * t), (330 + 60 * t + 200 * math.sin(t * math.pi * .62)) * scale * (1 if t < .9 else .8), 60 * (.75 + scale * .3), light)
finish("angel", img)

img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
root, wrist = (16, 565), (330, 110)
tips = [(1000, 200), (960, 560), (740, 830), (400, 900), (60, 800)]
edge = [wrist]
for i, tip in enumerate(tips):
    if i:
        before = tips[i - 1]
        middle = ((before[0] + tip[0]) / 2, (before[1] + tip[1]) / 2)
        pull = (middle[0] + (wrist[0] - middle[0]) * .3, middle[1] + (wrist[1] - middle[1]) * .3)
        for k in range(1, 20):
            q = k / 20
            edge.append(tuple((1 - q) ** 2 * before[c] + 2 * q * (1 - q) * pull[c] + q * q * tip[c] for c in (0, 1)))
    edge.append(tip)
mask = Image.new("L", (S, S))
ImageDraw.Draw(mask).polygon(edge + [root], fill=255)
yy, xx = np.mgrid[0:S, 0:S]
skin = 200 - np.hypot(xx - wrist[0], yy - wrist[1]) * .1 + (noise(S, S, 6) - .5) * 60
img.paste(Image.merge("RGB", [picture(skin)] * 3), (0, 0), mask)
for tip in tips:
    for w, c in ((26, 70), (14, 240)):
        d.line([wrist, tip], fill=(c, c, c, 255), width=w)
for w, c in ((46, 70), (30, 245)):
    d.line([root, wrist], fill=(c, c, c, 255), width=w, joint="curve")
d.polygon([(330, 125), (300, 20), (365, 95)], fill=(245, 245, 245, 255))
finish("dragon", img)

img = Image.new("RGBA", (S, S), (0, 0, 0, 0))


def lobe(cx, cy, rx, ry, turn, light):
    for grow, color in ((1, (40, 40, 48, 255)), (.88, (light,) * 3 + (235,)), (.55, (255, 255, 255, 235))):
        pts = []
        for i in range(120):
            q = i / 120 * math.tau
            r = 1 + .07 * math.cos(3 * q)
            px, py = math.cos(q) * rx * grow * r, math.sin(q) * ry * grow * r
            pts.append((cx + px * math.cos(turn) - py * math.sin(turn), cy + px * math.sin(turn) + py * math.cos(turn)))
        layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
        ImageDraw.Draw(layer).polygon(pts, fill=color)
        img.paste(layer, (0, 0), layer.getchannel("A").point(lambda v: 255 if v else 0))


lobe(300, 720, 300, 190, .75, 190)
lobe(450, 340, 500, 240, -.5, 205)
d = ImageDraw.Draw(img)
for cx, cy, r in ((790, 130, 30), (850, 215, 24), (880, 300, 18), (480, 900, 24), (400, 940, 18)):
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=(255, 255, 255, 255))
finish("butterfly", img)

# ---- the edge of the screen
v, u = np.mgrid[0:256, 0:256] / 127.5 - 1
edge = np.clip((np.maximum(np.abs(u), np.abs(v)) * .45 + np.hypot(u, v) * .55 - .62) / .6, 0, 1) ** 1.6
img = Image.new("RGBA", (256, 256), (255, 255, 255, 255))
img.putalpha(picture(edge * 255))
save("gui", "edge", img)
open(os.path.join(out, "gui", "edge.png.mcmeta"), "w").write('{"texture": {"blur": true}}')
