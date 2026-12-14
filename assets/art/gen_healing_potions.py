import os
import sys
from PIL import Image

LEVELS = 10
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
RES = os.path.join(ROOT, "common", "src", "main", "resources", "assets", "hbs_foundation")
TEX_DIR = os.path.join(RES, "textures", "item")
MODEL_DIR = os.path.join(RES, "models", "item")


def lerp(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def write_textures(weak, potent):
    for level in range(1, LEVELS + 1):
        t = (level - 1) / (LEVELS - 1)
        out = Image.new("RGBA", weak.size)
        out.putdata([lerp(p, q, t) for p, q in zip(weak.getdata(), potent.getdata())])
        out.save(os.path.join(TEX_DIR, f"healing_potion_{level}.png"))


def write_models():
    overrides = ",\n".join(
        f'    {{ "predicate": {{ "custom_model_data": {level} }}, "model": "hbs_foundation:item/healing_potion_{level}" }}'
        for level in range(2, LEVELS + 1))
    base = ('{\n  "parent": "minecraft:item/generated",\n'
            '  "textures": {\n    "layer0": "hbs_foundation:item/healing_potion_1"\n  },\n'
            '  "overrides": [\n' + overrides + '\n  ]\n}\n')
    with open(os.path.join(MODEL_DIR, "healing_potion.json"), "w", newline="\n") as f:
        f.write(base)

    for level in range(2, LEVELS + 1):
        model = ('{\n  "parent": "minecraft:item/generated",\n'
                 f'  "textures": {{\n    "layer0": "hbs_foundation:item/healing_potion_{level}"\n  }}\n}}\n')
        with open(os.path.join(MODEL_DIR, f"healing_potion_{level}.json"), "w", newline="\n") as f:
            f.write(model)


def main():
    weak = Image.open(os.path.join(HERE, "healing_potion_weak.png")).convert("RGBA")
    potent = Image.open(os.path.join(HERE, "healing_potion_potent.png")).convert("RGBA")
    if weak.size != potent.size:
        sys.exit("weak and potent textures must be the same size")
    write_textures(weak, potent)
    write_models()
    print(f"Wrote {LEVELS} textures and models")


if __name__ == "__main__":
    main()
