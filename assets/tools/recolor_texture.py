import argparse
import os
import shutil
import sys
from collections import Counter
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
BEFORE_DIR = os.path.join(HERE, "before")
AFTER_DIR = os.path.join(HERE, "after")
WHITE = (255, 255, 255)


def parse_hex(text):
    text = text.strip().lstrip("#")
    if text.lower().startswith("0x"):
        text = text[2:]
    if len(text) == 8:
        text = text[2:]
    if len(text) != 6:
        raise argparse.ArgumentTypeError(f"'{text}' is not an RRGGBB or AARRGGBB hex color")
    try:
        return tuple(int(text[i:i + 2], 16) for i in (0, 2, 4))
    except ValueError:
        raise argparse.ArgumentTypeError(f"'{text}' is not an RRGGBB or AARRGGBB hex color")


def to_hex(rgb):
    return "".join(f"{c:02X}" for c in rgb)


def parse_colors(text):
    colors = [parse_hex(part) for part in text.split("-")]
    if len(colors) > 2:
        raise argparse.ArgumentTypeError(f"'{text}' must be one color or LOW-HIGH")
    return colors


def parse_rule(text):
    sides = text.split("=")
    if len(sides) != 2:
        raise argparse.ArgumentTypeError(f"'{text}' must look like FROM=TO")
    return parse_colors(sides[0]), parse_colors(sides[1])


def lerp(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def brightness(rgb):
    return 0.299 * rgb[0] + 0.587 * rgb[1] + 0.114 * rgb[2]


def in_range(rgb, source, tolerance):
    low, high = source[0], source[-1]
    return all(min(a, b) - tolerance <= c <= max(a, b) + tolerance for c, a, b in zip(rgb, low, high))


def shade(level, middle, target):
    if level <= middle:
        return lerp((0, 0, 0), target, level / middle if middle else 1)
    return lerp(target, WHITE, (level - middle) / (255 - middle))


def build_palette(counts, source, target, tolerance, flat):
    matched = {rgb: n for rgb, n in counts.items() if in_range(rgb, source, tolerance)}
    if not matched:
        return {}
    levels = sorted(brightness(rgb) for rgb, n in matched.items() for _ in range(n))
    low, middle, high = levels[0], levels[(len(levels) - 1) // 2], levels[-1]

    palette = {}
    for rgb in matched:
        level = brightness(rgb)
        if len(target) == 2:
            palette[rgb] = lerp(target[0], target[1], (level - low) / (high - low) if high > low else 0)
        elif flat:
            palette[rgb] = target[0]
        else:
            palette[rgb] = shade(level, middle, target[0])
    return palette


def count_colors(image):
    return Counter(p[:3] for p in pixels(image) if p[3] > 0)


def pixels(image):
    data = image.tobytes()
    return [tuple(data[i:i + 4]) for i in range(0, len(data), 4)]


def recolor(image, rules, tolerance, flat):
    counts = count_colors(image)
    palette = {}
    for source, target in rules:
        changes = build_palette(counts, source, target, tolerance, flat)
        if not changes:
            sys.exit(f"No pixels match {'-'.join(to_hex(c) for c in source)}; run with --list to see the colors")
        for rgb, new in changes.items():
            palette.setdefault(rgb, new)

    out = Image.new("RGBA", image.size)
    out.putdata([palette.get(p[:3], p[:3]) + (p[3],) if p[3] > 0 else p for p in pixels(image)])
    return out, palette, counts


def same_file(a, b):
    with open(a, "rb") as first, open(b, "rb") as second:
        return first.read() == second.read()


def save_before(texture):
    os.makedirs(BEFORE_DIR, exist_ok=True)
    stem, ext = os.path.splitext(os.path.basename(texture))
    path = os.path.join(BEFORE_DIR, stem + ext)
    number = 2
    while os.path.exists(path) and not same_file(path, texture):
        path = os.path.join(BEFORE_DIR, f"{stem}_{number}{ext}")
        number += 1
    if not os.path.exists(path):
        shutil.copyfile(texture, path)
    return path


def print_colors(counts):
    for rgb, n in sorted(counts.items(), key=lambda item: brightness(item[0])):
        print(f"{to_hex(rgb)}  x{n}")


def main():
    parser = argparse.ArgumentParser(description="Convert colors in a PNG texture into other colors")
    parser.add_argument("texture", help="source PNG")
    parser.add_argument("rules", nargs="*", type=parse_rule, metavar="FROM=TO",
                        help="FROM is a color or LOW-HIGH range, TO is a color or DARK-LIGHT gradient")
    parser.add_argument("--list", action="store_true", help="print the texture's colors, darkest first, and exit")
    parser.add_argument("--name", help="output file name, defaults to the source name")
    parser.add_argument("--tolerance", type=int, default=0, help="widen every FROM match by this much per channel")
    parser.add_argument("--flat", action="store_true", help="paint one solid color instead of keeping the shading")
    parser.add_argument("--copy-to", help="folder that also receives the finished texture")
    args = parser.parse_args()

    if not os.path.isfile(args.texture):
        sys.exit(f"Texture not found: {args.texture}")
    with Image.open(args.texture) as source:
        image = source.convert("RGBA")
    if args.list:
        print_colors(count_colors(image))
        return
    if not args.rules:
        sys.exit("Give at least one FROM=TO rule, or --list")

    out, palette, counts = recolor(image, args.rules, args.tolerance, args.flat)
    name = os.path.splitext(args.name or os.path.basename(args.texture))[0] + ".png"
    before = save_before(args.texture)
    os.makedirs(AFTER_DIR, exist_ok=True)
    after = os.path.join(AFTER_DIR, name)
    out.save(after)

    for rgb in sorted(palette, key=brightness):
        print(f"{to_hex(rgb)} -> {to_hex(palette[rgb])}  x{counts[rgb]}")
    print(f"Before: {before}")
    print(f"After:  {after}")
    if args.copy_to:
        os.makedirs(args.copy_to, exist_ok=True)
        print(f"Copied: {shutil.copyfile(after, os.path.join(args.copy_to, name))}")


if __name__ == "__main__":
    main()
