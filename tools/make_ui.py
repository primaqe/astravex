"""Draws the interface's shapes and icons. Needs Pillow. Usage: python make_ui.py <output folder>"""
import json, math, os, sys
from PIL import Image, ImageDraw, ImageFilter

out = sys.argv[1]


def save(name, img):
    img.save(os.path.join(out, name), optimize=True)
    json.dump({"texture": {"blur": True}}, open(os.path.join(out, name + ".mcmeta"), "w"))


def white(mask):
    img = Image.new("RGBA", mask.size, (255, 255, 255, 255))
    img.putalpha(mask)
    return img


# a soft shadow, cut into nine parts by the mod
m = Image.new("L", (288, 288))
ImageDraw.Draw(m).rounded_rectangle((72, 72, 215, 215), 24, fill=255)
save("shadow.png", white(m.filter(ImageFilter.GaussianBlur(27))))

S = 960  # every icon is drawn on a 10 x 10 grid at 96 units each, then shrunk
u = lambda *p: [tuple(c * S / 10 for c in q) for q in p]


def icon(draw_it):
    m = Image.new("L", (S, S))
    d = ImageDraw.Draw(m)
    line = lambda pts, w=1.0, f=255: (d.line(u(*pts), fill=f, width=int(w * S / 10), joint="curve"),
                                     [d.ellipse(u((x - w / 2, y - w / 2), (x + w / 2, y + w / 2)), fill=f) for x, y in pts])
    poly = lambda pts, f=255: d.polygon(u(*pts), fill=f)
    disc = lambda x, y, r, f=255: d.ellipse(u((x - r, y - r), (x + r, y + r)), fill=f)
    ring = lambda x, y, r, w=.9: d.ellipse(u((x - r, y - r), (x + r, y + r)), outline=255, width=int(w * S / 10))
    box = lambda a, b, r=.6, f=255: d.rounded_rectangle(u(a, b), r * S / 10, fill=f)
    draw_it(line, poly, disc, ring, box)
    return m


def star(cx, cy, r, inner=.28):
    return [(cx + (r if i % 2 == 0 else r * inner) * math.sin(i * math.pi / 4), cy - (r if i % 2 == 0 else r * inner) * math.cos(i * math.pi / 4)) for i in range(8)]


ICONS = [
    # Items, Crafting, Money, Trades, Ready
    lambda l, p, c, r, b: (b((1, 1.6), (9, 4), .5), b((1.6, 4.5), (8.4, 9), .5), b((3.7, 5.5), (6.3, 6.6), .5, 0)),
    lambda l, p, c, r, b: (l([(2, 8.4), (6.2, 4.2)], 1.3), p([(3.6, 2.4), (6, .8), (9.2, 4), (7.6, 6.4), (6.6, 5.4), (7, 4.6), (5.4, 3), (4.6, 3.4)])),
    lambda l, p, c, r, b: (c(5, 5, 4), r(5, 5, 3.1, .5), c(5, 5, 2.7, 0), p(star(5, 5, 2.4, .42))),
    lambda l, p, c, r, b: (l([(1.4, 7.6), (3.8, 4.8), (5.6, 6.2), (8.4, 2.6)], 1.1), l([(6, 2.3), (8.6, 2.3), (8.6, 4.9)], 1)),
    lambda l, p, c, r, b: (p([(5, .7), (8.8, 2.1), (8.5, 5.6), (7.2, 7.8), (5, 9.4), (2.8, 7.8), (1.5, 5.6), (1.2, 2.1)]), l([(3.2, 5), (4.6, 6.3), (6.9, 3.6)], .9, 0)),
    # Ghost, Lab, Settings, Search, Chevron
    lambda l, p, c, r, b: (c(5, 4.4, 3.4), b((1.6, 4.4), (8.4, 8), 0), [c(x, 8, 1.13) for x in (2.73, 5, 7.27)], c(3.8, 4.2, .75, 0), c(6.2, 4.2, .75, 0)),
    lambda l, p, c, r, b: (b((3.2, .8), (6.8, 2), .3), p([(4, 1.8), (6, 1.8), (6, 4.2), (8.8, 8.4), (8, 9.2), (2, 9.2), (1.2, 8.4), (4, 4.2)]), p([(4.6, 2.4), (5.4, 2.4), (5.4, 4.4), (6.3, 5.8), (3.7, 5.8), (4.6, 4.4)], 0)),
    lambda l, p, c, r, b: ([l([(5 + 3.1 * math.cos(i * math.pi / 4), 5 + 3.1 * math.sin(i * math.pi / 4)), (5 + 3.9 * math.cos(i * math.pi / 4), 5 + 3.9 * math.sin(i * math.pi / 4))], 1.5) for i in range(8)], c(5, 5, 3.2), c(5, 5, 1.4, 0)),
    lambda l, p, c, r, b: (r(4.2, 4.2, 3), l([(6.4, 6.4), (8.7, 8.7)], 1)),
    lambda l, p, c, r, b: l([(2.4, 3.9), (5, 6.4), (7.6, 3.9)], 1.1),
    # Check, Close, Logo, Alert, Clock
    lambda l, p, c, r, b: l([(2, 5.3), (4.2, 7.4), (8, 2.9)], 1.2),
    lambda l, p, c, r, b: (l([(2.4, 2.4), (7.6, 7.6)], 1.1), l([(7.6, 2.4), (2.4, 7.6)], 1.1)),
    lambda l, p, c, r, b: (p([(5, .6), (9.2, 9.2), (5, 7), (.8, 9.2)]), p([(5, 4), (6.2, 6.6), (5, 5.9), (3.8, 6.6)], 0)),
    lambda l, p, c, r, b: (p([(5, 1), (9.4, 9), (.6, 9)]), b((4.45, 3.7), (5.55, 6.5), .4, 0), c(5, 7.6, .65, 0)),
    lambda l, p, c, r, b: (r(5, 5, 4), l([(5, 2.8), (5, 5), (6.7, 6)], .8)),
    # Size
    lambda l, p, c, r, b: (c(3.4, 2.4, 1.5), b((1.7, 4.4), (5.1, 9.2), 1), l([(7.7, 1.6), (7.7, 8.4)], .9), l([(6.3, 2.9), (7.7, 1.4), (9.1, 2.9)], .9), l([(6.3, 7.1), (7.7, 8.6), (9.1, 7.1)], .9)),
    # Customize, Calendar, Party, Slayer, Download
    lambda l, p, c, r, b: ([l([(1.2, y), (8.8, y)], .8) for y in (2.2, 5, 7.8)], [(c(x, y, 1.5), c(x, y, .7, 0)) for x, y in ((6.6, 2.2), (3.2, 5), (6, 7.8))]),
    lambda l, p, c, r, b: (b((1, 1.8), (9, 9), .8), b((1.9, 4), (8.1, 8.1), .3, 0), l([(3.2, .9), (3.2, 2.6)], .9), l([(6.8, .9), (6.8, 2.6)], .9), b((4.6, 5.4), (7, 7.2), .3)),
    lambda l, p, c, r, b: (c(3.6, 3, 1.7), b((.9, 5.4), (6.3, 9.2), 1.4), c(7.2, 3.6, 1.3), b((7, 5.7), (9.3, 9.2), 1.1)),
    lambda l, p, c, r, b: (l([(1.8, 1.8), (7, 7)], 1.1), l([(8.2, 1.8), (3, 7)], 1.1), l([(5.6, 8.2), (8.2, 5.6)], .9), l([(4.4, 8.2), (1.8, 5.6)], .9), l([(7.2, 7.2), (8.6, 8.6)], 1.1), l([(2.8, 7.2), (1.4, 8.6)], 1.1)),
    lambda l, p, c, r, b: (l([(5, 1.2), (5, 6)], 1.1), l([(2.6, 4), (5, 6.4), (7.4, 4)], 1.1), l([(1.6, 8.6), (8.4, 8.6)], 1.1)),
    # Pet, Bestiary
    lambda l, p, c, r, b: (c(5, 6.7, 2.1), c(3.4, 7.7, 1.2), c(6.6, 7.7, 1.2), c(1.6, 4.9, 1.1), c(3.7, 2.7, 1.2), c(6.3, 2.7, 1.2), c(8.4, 4.9, 1.1)),
    lambda l, p, c, r, b: (b((1.4, .8), (8.6, 9.2), 1), b((2.7, .8), (3.3, 7.4), 0, 0), l([(2.6, 7.9), (7.8, 7.9)], .5, 0), p(star(6, 4.2, 2.1, .42), 0)),
    # Lock, Link
    lambda l, p, c, r, b: (r(5, 3.9, 2.9, 1.1), b((2.1, 4), (7.9, 5), 0, 0), b((2.1, 3.6), (3.2, 5.2), 0), b((6.8, 3.6), (7.9, 5.2), 0), b((1.4, 4.7), (8.6, 9.4), .9), c(5, 6.7, .85, 0), b((4.6, 6.9), (5.4, 8.3), .2, 0)),
    lambda l, p, c, r, b: (l([(3.9, 6.1), (6.1, 3.9)], 1.1), l([(4.7, 2.9), (6.1, 1.6), (7.6, 1.6), (8.4, 2.4), (8.4, 3.9), (7.1, 5.3)], 1.1), l([(5.3, 7.1), (3.9, 8.4), (2.4, 8.4), (1.6, 7.6), (1.6, 6.1), (2.9, 4.7)], 1.1)),
    # Flips, Goals, Skill
    lambda l, p, c, r, b: (l([(1.4, 3), (8, 3)], 1), l([(6.4, 1.3), (8.4, 3), (6.4, 4.5)], 1), l([(8.6, 7.2), (2, 7.2)], 1), l([(3.6, 5.6), (1.6, 7.2), (3.6, 8.8)], 1)),
    lambda l, p, c, r, b: (b((1.9, .8), (3, 9.4), .5), p([(2.6, 1.4), (8.8, 1.4), (7.1, 3.7), (8.8, 6), (2.6, 6)])),
    lambda l, p, c, r, b: (b((1.1, 6.4), (3.2, 9), .4), b((3.95, 4.2), (6.05, 9), .4), b((6.8, 1.6), (8.9, 9), .4)),
    # Cart
    lambda l, p, c, r, b: (l([(.9, 1.7), (2.3, 1.7), (3.6, 6.6), (8.1, 6.6)], .9), p([(2.7, 2.8), (9.3, 2.8), (8.3, 5.7), (3.5, 5.7)]), c(4.2, 8.4, 1), c(7.6, 8.4, 1)),
    # Overlay
    lambda l, p, c, r, b: ([l([(x, y + 2 * sy), (x, y), (x + 2 * sx, y)], .9) for x, y, sx, sy in ((1.2, 1.2, 1, 1), (8.8, 1.2, -1, 1), (1.2, 8.8, 1, -1), (8.8, 8.8, -1, -1))], c(5, 5, 1.7)),
]
# The mod shrinks these to the exact size it needs, see Raster.java.
size = 192
atlas = Image.new("L", (size * 5, size * 6))
for i, draw_it in enumerate(ICONS):
    atlas.paste(icon(draw_it).resize((size, size), Image.LANCZOS), (i % 5 * size, i // 5 * size))
save("icons.png", white(atlas))
