"""Generate the 100 built-in default avatars (256x256 PNG, intended for circular cropping)."""

import colorsys
import math
from pathlib import Path

from PIL import Image, ImageDraw


SIZE = 256
K = 2
OUT = (58, 48, 54)
OUT_DIR = Path(__file__).resolve().parents[1] / "src/main/resources/static/images/avatars/default"


def rgb(h, s, v):
    r, g, b = colorsys.hsv_to_rgb(h / 360.0, s, v)
    return int(r * 255), int(g * 255), int(b * 255)


def mix(a, b, t):
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3))


def box(values):
    return tuple(int(v * K) for v in values)


def ellipse(d, values, fill=None, outline=None, width=1):
    d.ellipse(box(values), fill=fill, outline=outline, width=int(width * K))


def rounded_rect(d, values, radius, fill=None, outline=None, width=1):
    d.rounded_rectangle(box(values), radius=radius * K, fill=fill, outline=outline, width=int(width * K))


def line(d, points, fill, width):
    d.line([(int(x * K), int(y * K)) for x, y in points], fill=fill, width=int(width * K), joint="curve")


def polygon(d, points, fill, outline=None):
    d.polygon([(int(x * K), int(y * K)) for x, y in points], fill=fill, outline=outline)


def eyes(d, left_x=100, right_x=156, y=137, radius=8, color=OUT):
    ellipse(d, (left_x - radius, y - radius, left_x + radius, y + radius), fill=color)
    ellipse(d, (right_x - radius, y - radius, right_x + radius, y + radius), fill=color)
    ellipse(d, (left_x - 2, y - 4, left_x + 2, y), fill=(255, 255, 255))
    ellipse(d, (right_x - 2, y - 4, right_x + 2, y), fill=(255, 255, 255))


def background(d, hue):
    top = rgb(hue, 0.22, 1.0)
    bottom = rgb(hue, 0.48, 0.88)
    for y in range(SIZE * K):
        ratio = y / (SIZE * K - 1)
        d.line([(0, y), (SIZE * K, y)], fill=mix(top, bottom, ratio))
    bubble = mix(top, (255, 255, 255), 0.28)
    ellipse(d, (-28, -30, 88, 86), fill=bubble)
    ellipse(d, (178, 172, 292, 286), fill=bubble)
    ellipse(d, (214, 28, 260, 74), fill=mix(top, (255, 255, 255), 0.48))


def draw_smile(d):
    ellipse(d, (48, 55, 208, 225), fill=(255, 245, 224))
    eyes(d)
    ellipse(d, (76, 163, 98, 181), fill=(246, 164, 164))
    ellipse(d, (158, 163, 180, 181), fill=(246, 164, 164))
    d.arc(box((94, 148, 162, 198)), start=12, end=168, fill=OUT, width=5 * K)


def draw_cat(d):
    orange = (242, 169, 108)
    polygon(d, [(65, 116), (68, 48), (126, 85)], orange)
    polygon(d, [(130, 85), (188, 48), (191, 116)], orange)
    polygon(d, [(79, 96), (77, 65), (107, 85)], (247, 188, 177))
    polygon(d, [(149, 85), (179, 65), (177, 96)], (247, 188, 177))
    ellipse(d, (53, 73, 203, 221), fill=orange)
    eyes(d)
    polygon(d, [(121, 159), (135, 159), (128, 170)], (223, 115, 118))
    d.arc(box((102, 160, 126, 188)), start=5, end=120, fill=OUT, width=3 * K)
    d.arc(box((130, 160, 154, 188)), start=60, end=175, fill=OUT, width=3 * K)
    line(d, [(83, 168), (39, 157)], OUT, 3)
    line(d, [(83, 176), (37, 180)], OUT, 3)
    line(d, [(173, 168), (217, 157)], OUT, 3)
    line(d, [(173, 176), (219, 180)], OUT, 3)


def draw_bear(d):
    brown = (177, 125, 95)
    light = (238, 199, 161)
    ellipse(d, (51, 51, 111, 111), fill=brown)
    ellipse(d, (145, 51, 205, 111), fill=brown)
    ellipse(d, (68, 68, 94, 94), fill=light)
    ellipse(d, (162, 68, 188, 94), fill=light)
    ellipse(d, (54, 72, 202, 221), fill=brown)
    ellipse(d, (91, 146, 165, 204), fill=light)
    eyes(d, 100, 156, 132, 8)
    ellipse(d, (116, 153, 140, 174), fill=OUT)
    d.arc(box((108, 169, 127, 189)), start=5, end=125, fill=OUT, width=3 * K)
    d.arc(box((129, 169, 148, 189)), start=55, end=175, fill=OUT, width=3 * K)


def draw_bunny(d):
    pink = (249, 202, 206)
    light = (255, 245, 241)
    ellipse(d, (68, 27, 116, 130), fill=pink)
    ellipse(d, (140, 27, 188, 130), fill=pink)
    ellipse(d, (79, 42, 105, 115), fill=light)
    ellipse(d, (151, 42, 177, 115), fill=light)
    ellipse(d, (52, 84, 204, 224), fill=pink)
    eyes(d, 101, 155, 143, 8)
    polygon(d, [(120, 162), (136, 162), (128, 173)], (226, 124, 143))
    d.arc(box((113, 171, 143, 194)), start=15, end=165, fill=OUT, width=3 * K)
    line(d, [(76, 172), (38, 164)], OUT, 2.5)
    line(d, [(76, 180), (39, 186)], OUT, 2.5)
    line(d, [(180, 172), (218, 164)], OUT, 2.5)
    line(d, [(180, 180), (217, 186)], OUT, 2.5)


def draw_robot(d):
    metal = (190, 213, 224)
    dark_metal = (103, 142, 161)
    line(d, [(128, 88), (128, 55)], dark_metal, 5)
    ellipse(d, (117, 38, 139, 60), fill=(248, 191, 98))
    rounded_rect(d, (46, 88, 210, 214), 30, fill=metal, outline=dark_metal, width=4)
    rounded_rect(d, (28, 128, 52, 176), 8, fill=dark_metal)
    rounded_rect(d, (204, 128, 228, 176), 8, fill=dark_metal)
    ellipse(d, (82, 124, 112, 154), fill=(43, 72, 86))
    ellipse(d, (144, 124, 174, 154), fill=(43, 72, 86))
    ellipse(d, (91, 130, 101, 140), fill=(142, 236, 196))
    ellipse(d, (153, 130, 163, 140), fill=(142, 236, 196))
    rounded_rect(d, (99, 171, 157, 181), 3, fill=dark_metal)
    line(d, [(102, 190), (154, 190)], dark_metal, 3)


def draw_fox(d):
    orange = (240, 140, 85)
    light = (255, 240, 225)
    polygon(d, [(50, 139), (68, 56), (120, 92)], orange)
    polygon(d, [(136, 92), (188, 56), (206, 139)], orange)
    polygon(d, [(66, 106), (74, 73), (101, 95)], (118, 69, 66))
    polygon(d, [(155, 95), (182, 73), (190, 106)], (118, 69, 66))
    polygon(d, [(50, 139), (88, 91), (128, 111), (168, 91), (206, 139), (170, 196), (128, 224), (86, 196)], orange)
    polygon(d, [(74, 156), (110, 151), (128, 180), (146, 151), (182, 156), (161, 207), (128, 221), (95, 207)], light)
    eyes(d, 99, 157, 140, 7)
    ellipse(d, (120, 170, 136, 183), fill=OUT)
    d.arc(box((112, 178, 144, 199)), start=20, end=160, fill=OUT, width=3 * K)


def draw_panda(d):
    ellipse(d, (50, 48, 108, 106), fill=OUT)
    ellipse(d, (148, 48, 206, 106), fill=OUT)
    ellipse(d, (52, 72, 204, 226), fill=(250, 249, 245))
    ellipse(d, (82, 117, 120, 159), fill=OUT)
    ellipse(d, (136, 117, 174, 159), fill=OUT)
    ellipse(d, (96, 129, 108, 143), fill=(255, 255, 255))
    ellipse(d, (148, 129, 160, 143), fill=(255, 255, 255))
    ellipse(d, (118, 158, 138, 175), fill=OUT)
    d.arc(box((111, 169, 146, 196)), start=18, end=162, fill=OUT, width=3 * K)


def draw_frog(d):
    green = (135, 203, 129)
    light_green = (185, 229, 169)
    ellipse(d, (51, 54, 107, 110), fill=green)
    ellipse(d, (149, 54, 205, 110), fill=green)
    ellipse(d, (43, 81, 213, 217), fill=green)
    ellipse(d, (62, 65, 97, 100), fill=light_green)
    ellipse(d, (159, 65, 194, 100), fill=light_green)
    ellipse(d, (72, 72, 89, 90), fill=OUT)
    ellipse(d, (169, 72, 186, 90), fill=OUT)
    ellipse(d, (81, 171, 99, 183), fill=(247, 180, 180))
    ellipse(d, (157, 171, 175, 183), fill=(247, 180, 180))
    d.arc(box((82, 151, 174, 205)), start=18, end=162, fill=OUT, width=4 * K)


def draw_penguin(d):
    navy = (62, 81, 108)
    white = (250, 249, 243)
    ellipse(d, (65, 37, 191, 230), fill=navy)
    ellipse(d, (86, 103, 170, 222), fill=white)
    ellipse(d, (92, 111, 118, 140), fill=white)
    ellipse(d, (138, 111, 164, 140), fill=white)
    ellipse(d, (100, 119, 110, 131), fill=OUT)
    ellipse(d, (146, 119, 156, 131), fill=OUT)
    polygon(d, [(111, 148), (145, 148), (128, 169)], (245, 163, 78))
    ellipse(d, (89, 187, 111, 201), fill=(248, 166, 180))
    ellipse(d, (145, 187, 167, 201), fill=(248, 166, 180))


def draw_star(d):
    yellow = (252, 207, 98)
    light = (255, 236, 163)
    points = []
    for i in range(10):
        angle = -math.pi / 2 + i * math.pi / 5
        radius = 90 if i % 2 == 0 else 47
        points.append((128 + radius * math.cos(angle), 130 + radius * math.sin(angle)))
    polygon(d, points, fill=yellow, outline=(214, 153, 57))
    eyes(d, 104, 152, 127, 7)
    ellipse(d, (86, 147, 98, 156), fill=(245, 156, 140))
    ellipse(d, (158, 147, 170, 156), fill=(245, 156, 140))
    d.arc(box((110, 134, 146, 164)), start=18, end=162, fill=OUT, width=3 * K)
    ellipse(d, (52, 58, 60, 66), fill=light)
    ellipse(d, (201, 73, 207, 79), fill=light)


DRAWERS = [
    draw_smile, draw_cat, draw_bear, draw_bunny, draw_robot,
    draw_fox, draw_panda, draw_frog, draw_penguin, draw_star,
]
HUES = [210, 190, 165, 145, 115, 40, 20, 340, 295, 265]


def main():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    for i in range(100):
        style = i // 10
        palette = i % 10
        img = Image.new("RGB", (SIZE * K, SIZE * K))
        draw = ImageDraw.Draw(img)
        background(draw, HUES[palette])
        DRAWERS[style](draw)
        img = img.resize((SIZE, SIZE), Image.Resampling.LANCZOS)
        img.save(OUT_DIR / f"avatar-{i + 1:03d}.png", "PNG", optimize=True)
    print(f"generated 100 avatars in {OUT_DIR}")


if __name__ == "__main__":
    main()
