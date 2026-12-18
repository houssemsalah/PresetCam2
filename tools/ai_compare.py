#!/usr/bin/env python3
"""Compare PresetCam AI edits with Galaxy AI (or iPhone) edits of the same photo.

Folder layout, one sub-folder per test photo:

    sets/
      01-night-portrait/
        original.jpg     the untouched photo
        presetcam.jpg    saved from PresetCam's editor
        samsung.jpg      the same edit in Galaxy AI / Gallery (optional: iphone.jpg, any other name)

Run:  python3 tools/ai_compare.py sets/ --out report/

For every set it measures each edited version against the original and writes a crop sheet
(original | each edit, same 100% crop) plus report.csv and report.md. Lower colour shift and
structure change are better; more detail with less noise is better. The numbers point at what to
look at; the final call is made by eye on the crop sheets.

Needs: Python 3.9+, numpy, Pillow.
"""
from __future__ import annotations

import argparse
import csv
import sys
from dataclasses import dataclass, asdict
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageOps

BLOCK = 16
CROP = 512


@dataclass
class Metrics:
    set_name: str
    version: str
    width: int
    height: int
    scale: float
    colour_shift: float      # mean |Lab-ish block mean difference| vs the original, 0..1
    structure_change: float  # 1 - correlation of block-mean luma with the original
    detail: float            # mean gradient energy at original scale, relative to the original
    noise: float             # robust noise estimate in flat regions, relative to the original


def load(path: Path) -> np.ndarray:
    img = ImageOps.exif_transpose(Image.open(path)).convert("RGB")
    return np.asarray(img, dtype=np.float32) / 255.0


def luma(rgb: np.ndarray) -> np.ndarray:
    return rgb[..., 0] * 0.2126 + rgb[..., 1] * 0.7152 + rgb[..., 2] * 0.0722


def resize(rgb: np.ndarray, w: int, h: int) -> np.ndarray:
    img = Image.fromarray(np.clip(rgb * 255.0 + 0.5, 0, 255).astype(np.uint8))
    return np.asarray(img.resize((w, h), Image.LANCZOS), dtype=np.float32) / 255.0


def block_means(rgb: np.ndarray, block: int) -> np.ndarray:
    h = rgb.shape[0] // block * block
    w = rgb.shape[1] // block * block
    c = rgb[:h, :w].reshape(h // block, block, w // block, block, -1)
    return c.mean(axis=(1, 3))


def opponent(rgb: np.ndarray) -> np.ndarray:
    """A cheap perceptual-ish space: luma and two opponent chroma axes."""
    y = luma(rgb)
    rg = rgb[..., 0] - rgb[..., 1]
    by = 0.5 * (rgb[..., 0] + rgb[..., 1]) - rgb[..., 2]
    return np.stack([y, rg, by], axis=-1)


def gradient_energy(y: np.ndarray) -> float:
    gx = np.diff(y, axis=1)
    gy = np.diff(y, axis=0)
    return float(np.mean(np.abs(gx)) + np.mean(np.abs(gy)))


def flat_noise(y: np.ndarray, flat_mask: np.ndarray) -> float:
    lap = (4 * y[1:-1, 1:-1] - y[:-2, 1:-1] - y[2:, 1:-1] - y[1:-1, :-2] - y[1:-1, 2:])
    m = flat_mask[1:-1, 1:-1]
    vals = lap[m] if m.any() else lap.ravel()
    return float(1.4826 * np.median(np.abs(vals - np.median(vals))))


def flat_regions(y: np.ndarray) -> np.ndarray:
    """Pixels in the lowest-texture 20% of 16x16 blocks of the original."""
    h = y.shape[0] // BLOCK * BLOCK
    w = y.shape[1] // BLOCK * BLOCK
    blocks = y[:h, :w].reshape(h // BLOCK, BLOCK, w // BLOCK, BLOCK)
    texture = blocks.std(axis=(1, 3))
    cut = np.quantile(texture, 0.2)
    mask_blocks = texture <= cut
    mask = np.zeros_like(y, dtype=bool)
    mask[:h, :w] = np.repeat(np.repeat(mask_blocks, BLOCK, axis=0), BLOCK, axis=1)
    return mask


def measure(set_name: str, version: str, original: np.ndarray, edited: np.ndarray) -> Metrics:
    oh, ow = original.shape[:2]
    eh, ew = edited.shape[:2]
    at_orig = edited if (eh, ew) == (oh, ow) else resize(edited, ow, oh)
    o_blocks = block_means(opponent(original), BLOCK)
    e_blocks = block_means(opponent(at_orig), BLOCK)
    colour = float(np.mean(np.abs(o_blocks[..., 1:] - e_blocks[..., 1:])) + abs(float(o_blocks[..., 0].mean() - e_blocks[..., 0].mean())))
    a = o_blocks[..., 0].ravel() - o_blocks[..., 0].mean()
    b = e_blocks[..., 0].ravel() - e_blocks[..., 0].mean()
    corr = float(np.dot(a, b) / (np.linalg.norm(a) * np.linalg.norm(b) + 1e-9))
    yo = luma(original)
    ye = luma(at_orig)
    flat = flat_regions(yo)
    detail = gradient_energy(ye) / max(gradient_energy(yo), 1e-9)
    noise = flat_noise(ye, flat) / max(flat_noise(yo, flat), 1e-9)
    return Metrics(set_name, version, ew, eh, ew / ow, colour, 1.0 - corr, detail, noise)


def crop_sheet(original: np.ndarray, versions: dict[str, np.ndarray], out: Path) -> None:
    """Same 512 px region (at original scale, from the most detailed block) from every version."""
    y = luma(original)
    h, w = y.shape
    size = min(CROP, h, w)
    blocks = block_means(np.abs(np.diff(y, axis=1))[..., None][: h - 1, :], 64)[..., 0]
    by, bx = np.unravel_index(int(np.argmax(blocks)), blocks.shape)
    cy = min(max(by * 64 + 32 - size // 2, 0), h - size)
    cx = min(max(bx * 64 + 32 - size // 2, 0), w - size)
    tiles = [("original", original[cy:cy + size, cx:cx + size])]
    for name, img in versions.items():
        k = img.shape[1] / w
        y0, x0, s = int(round(cy * k)), int(round(cx * k)), int(round(size * k))
        part = img[y0:y0 + s, x0:x0 + s]
        tiles.append((name, resize(part, size, size) if part.shape[0] != size else part))
    sheet = Image.new("RGB", (size * len(tiles), size + 28), "black")
    draw = ImageDraw.Draw(sheet)
    for i, (name, t) in enumerate(tiles):
        sheet.paste(Image.fromarray(np.clip(t * 255 + 0.5, 0, 255).astype(np.uint8)), (i * size, 28))
        draw.text((i * size + 8, 8), name, fill="white")
    sheet.save(out, quality=95)


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("sets", type=Path)
    parser.add_argument("--out", type=Path, default=Path("ai-compare-report"))
    args = parser.parse_args(argv)
    args.out.mkdir(parents=True, exist_ok=True)
    rows: list[Metrics] = []
    for folder in sorted(p for p in args.sets.iterdir() if p.is_dir()):
        originals = [p for p in folder.iterdir() if p.stem.lower() == "original"]
        if not originals:
            print(f"skip {folder.name}: no original.*", file=sys.stderr)
            continue
        original = load(originals[0])
        versions = {
            p.stem: load(p)
            for p in sorted(folder.iterdir())
            if p.is_file() and p.stem.lower() != "original" and p.suffix.lower() in {".jpg", ".jpeg", ".png", ".heic", ".webp"}
        }
        for name, img in versions.items():
            rows.append(measure(folder.name, name, original, img))
        crop_sheet(original, versions, args.out / f"{folder.name}.jpg")
    with open(args.out / "report.csv", "w", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=list(Metrics.__dataclass_fields__))
        writer.writeheader()
        for r in rows:
            writer.writerow(asdict(r))
    with open(args.out / "report.md", "w") as f:
        f.write("| set | version | size | colour shift | structure change | detail | noise |\n|---|---|---|---|---|---|---|\n")
        for r in rows:
            f.write(f"| {r.set_name} | {r.version} | {r.width}x{r.height} | {r.colour_shift:.4f} | {r.structure_change:.4f} | {r.detail:.2f} | {r.noise:.2f} |\n")
    print(f"{len(rows)} versions measured; see {args.out}/report.md and the crop sheets")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
