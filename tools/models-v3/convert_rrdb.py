"""Converts Real-ESRGAN x2plus and x4plus (RRDBNet, BSD-3-Clause, xinntao/Real-ESRGAN) to LiteRT.

The 2x model the app used before (realesr-general-2x) was the compact x4v3 network run at 4x and
box-averaged to 2x: trained for heavily damaged images, it flattened skin, hair and fabric and
over-sharpened edges. x2plus is Real-ESRGAN's own 2x model with the full 23-block RRDB body; it keeps
fine texture much closer to the photo.

x4plus is the same 23-block network at 4x, for small photos (crops, screenshots, old pictures) that
need 2K or 4K output. Its body runs at the input's resolution, so it uses a 128 px tile: the same
work per tile as x2plus at 256 px, 512 px out.

Same tile contract as the other restoration models: one float32 RGB NHWC tile in 0..1, no clamp in
the graph (the app clamps). Weights are stored as fp16 (half the download); the result is checked
against PyTorch on real photo tiles.

Usage: python convert_rrdb.py OUT_DIR [x2plus|x4plus ...]
"""

from __future__ import annotations

import hashlib
import json
import sys
from pathlib import Path

import numpy as np
import requests
import torch
import torch.nn as nn
import torch.nn.functional as F

OUT = Path(sys.argv[1] if len(sys.argv) > 1 else "out")
WORK = Path("work")
MODELS = {
    "x2plus": dict(
        id="realesr-x2plus", task="super_resolution_2x", name="Real-ESRGAN 2x (native)", scale=2, tile=256,
        url="https://github.com/xinntao/Real-ESRGAN/releases/download/v0.2.1/RealESRGAN_x2plus.pth",
        sha256="49fafd45f8fd7aa8d31ab2a22d14d91b536c34494a5cfe31eb5d89c2fa266abb",
    ),
    "x4plus": dict(
        id="realesr-x4plus", task="super_resolution_4x", name="Real-ESRGAN 4x", scale=4, tile=128,
        url="https://github.com/xinntao/Real-ESRGAN/releases/download/v0.1.0/RealESRGAN_x4plus.pth",
        sha256="4fa0d38905f75ac06eb49a7951b426670021be3018265fd191d2125df9d682f1",
    ),
}


class RDB(nn.Module):
    def __init__(self, nf=64, gc=32):
        super().__init__()
        self.conv1 = nn.Conv2d(nf, gc, 3, 1, 1)
        self.conv2 = nn.Conv2d(nf + gc, gc, 3, 1, 1)
        self.conv3 = nn.Conv2d(nf + 2 * gc, gc, 3, 1, 1)
        self.conv4 = nn.Conv2d(nf + 3 * gc, gc, 3, 1, 1)
        self.conv5 = nn.Conv2d(nf + 4 * gc, nf, 3, 1, 1)
        self.lrelu = nn.LeakyReLU(0.2)

    def forward(self, x):
        x1 = self.lrelu(self.conv1(x))
        x2 = self.lrelu(self.conv2(torch.cat((x, x1), 1)))
        x3 = self.lrelu(self.conv3(torch.cat((x, x1, x2), 1)))
        x4 = self.lrelu(self.conv4(torch.cat((x, x1, x2, x3), 1)))
        return self.conv5(torch.cat((x, x1, x2, x3, x4), 1)) * 0.2 + x


class RRDB(nn.Module):
    def __init__(self, nf=64, gc=32):
        super().__init__()
        self.rdb1, self.rdb2, self.rdb3 = RDB(nf, gc), RDB(nf, gc), RDB(nf, gc)

    def forward(self, x):
        return self.rdb3(self.rdb2(self.rdb1(x))) * 0.2 + x


class RRDBNet(nn.Module):
    """realesrgan/archs/rrdbnet_arch.py: for scale 2 a pixel-unshuffle in, then two nearest 2x ups out."""

    def __init__(self, scale: int, nf=64, nb=23):
        super().__init__()
        self.scale = scale
        self.conv_first = nn.Conv2d(12 if scale == 2 else 3, nf, 3, 1, 1)
        self.body = nn.Sequential(*[RRDB(nf) for _ in range(nb)])
        self.conv_body = nn.Conv2d(nf, nf, 3, 1, 1)
        self.conv_up1 = nn.Conv2d(nf, nf, 3, 1, 1)
        self.conv_up2 = nn.Conv2d(nf, nf, 3, 1, 1)
        self.conv_hr = nn.Conv2d(nf, nf, 3, 1, 1)
        self.conv_last = nn.Conv2d(nf, 3, 3, 1, 1)
        self.lrelu = nn.LeakyReLU(0.2)

    def forward(self, x):
        # pixel_unshuffle as four strided slices: the reshape it exports to is 6-D, which the GPU
        # delegate can't run. Channels come out ordered (row, column, colour) instead of
        # (colour, row, column); remap_first_conv() reorders conv_first's weights to match.
        if self.scale == 2:
            x = torch.cat([x[:, :, i::2, j::2] for i in (0, 1) for j in (0, 1)], 1)
        f = self.conv_first(x)
        f = f + self.conv_body(self.body(f))
        f = self.lrelu(self.conv_up1(F.interpolate(f, scale_factor=2.0, mode="nearest")))
        f = self.lrelu(self.conv_up2(F.interpolate(f, scale_factor=2.0, mode="nearest")))
        return self.conv_last(self.lrelu(self.conv_hr(f)))


def remap_first_conv(state: dict) -> dict:
    """conv_first input channel c*4 + i*2 + j (pixel_unshuffle) becomes (i*2 + j)*3 + c."""
    w = state["conv_first.weight"]
    order = [c * 4 + i * 2 + j for i in (0, 1) for j in (0, 1) for c in range(3)]
    return dict(state, **{"conv_first.weight": w[:, order]})


class ChannelsLast(nn.Module):
    def __init__(self, net):
        super().__init__()
        self.net = net

    def forward(self, x):
        return self.net(x.permute(0, 3, 1, 2)).permute(0, 2, 3, 1)


def fetch(url: str, dest: Path) -> Path:
    if not dest.exists():
        dest.parent.mkdir(parents=True, exist_ok=True)
        with requests.get(url, stream=True, timeout=300) as r:
            r.raise_for_status()
            with open(dest, "wb") as f:
                for chunk in r.iter_content(1 << 20):
                    f.write(chunk)
    return dest


def sha256(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def photo_tiles(tile: int) -> list[np.ndarray]:
    from PIL import Image

    path = fetch("https://raw.githubusercontent.com/xinntao/Real-ESRGAN/master/inputs/00003.png", WORK / "test.png")
    a = np.asarray(Image.open(path).convert("RGB").resize((512, 512), Image.BICUBIC), dtype=np.float32) / 255.0
    return [np.ascontiguousarray(a[y:y + tile, x:x + tile]) for y, x in [(0, 0), (256, 256), (128, 64)]]


def convert(key: str) -> dict:
    import litert_torch
    from litert_torch.generative.quantize import quant_recipes
    from ai_edge_litert.interpreter import Interpreter

    m = MODELS[key]
    scale, tile = m["scale"], m["tile"]
    weights = fetch(m["url"], WORK / Path(m["url"]).name)
    digest = sha256(weights)
    if m["sha256"] and digest != m["sha256"]:
        raise SystemExit(f"{key} weights changed upstream: {digest}")
    net = RRDBNet(scale)
    state = torch.load(weights, map_location="cpu", weights_only=True)
    state = state.get("params_ema", state.get("params", state))
    net.load_state_dict(remap_first_conv(state) if scale == 2 else state, strict=True)
    net.eval()
    sample = torch.rand(1, tile, tile, 3)
    edge = litert_torch.convert(ChannelsLast(net).eval(), (sample,), quant_config=quant_recipes.full_fp16_recipe())
    path = OUT / f"{m['id']}.tflite"
    edge.export(str(path))

    it = Interpreter(model_path=str(path), num_threads=4)
    it.allocate_tensors()
    inp, out = it.get_input_details()[0], it.get_output_details()[0]
    assert list(inp["shape"]) == [1, tile, tile, 3], inp["shape"]
    assert list(out["shape"]) == [1, scale * tile, scale * tile, 3], out["shape"]
    worst = 0.0
    for t in photo_tiles(tile):
        it.set_tensor(inp["index"], t[None])
        it.invoke()
        got = it.get_tensor(out["index"])[0]
        with torch.no_grad():
            want = net(torch.from_numpy(t).permute(2, 0, 1)[None])[0].permute(1, 2, 0).numpy()
        worst = max(worst, float(np.mean(np.abs(np.clip(got, 0, 1) - np.clip(want, 0, 1)))))
    print(f"{m['id']}: {path.stat().st_size} bytes, weights {digest}, mean difference from PyTorch {worst:.5f}")
    if worst > 4e-3:
        raise SystemExit(f"converted model differs from PyTorch by {worst:.4f}")
    info = {
        "id": m["id"], "task": m["task"], "name": m["name"],
        "file": path.name, "sha256": sha256(path), "sizeBytes": path.stat().st_size,
        "licence": "BSD-3-Clause", "source": "https://github.com/xinntao/Real-ESRGAN",
        "tile": tile, "pad": 16, "meanAbsDiff": round(worst, 6), "weightsSha256": digest,
    }
    (OUT / f"{m['id']}.json").write_text(json.dumps(info, indent=2))
    return info


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)
    for key in sys.argv[2:] or list(MODELS):
        convert(key)
    return 0


if __name__ == "__main__":
    sys.exit(main())
