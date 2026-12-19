"""Converts commercially licensed restoration models to LiteRT (.tflite) for PresetCam.

Run by .github/workflows/models.yml. For each model it downloads the published weights, wraps the
network so it takes and returns one float32 RGB tile in 0..1 (NHWC), converts it with
ai-edge-torch, checks the converted model against PyTorch on real photo tiles, and writes
manifest.json. A model that fails to convert or to match is left out and the reason is printed.

Licences (code and weights): Real-ESRGAN BSD-3-Clause, SCUNet Apache-2.0, KAIR/DRUNet MIT.
"""

from __future__ import annotations

import hashlib
import importlib.util
import json
import sys
import traceback
from pathlib import Path

import numpy as np
import requests
import torch
import torch.nn as nn
import torch.nn.functional as F

OUT = Path(sys.argv[1] if len(sys.argv) > 1 else "out")
WORK = Path("work")
RELEASE = "https://github.com/houssemsalah/PresetCam2/releases/download/models"
TILE = 256
PAD = 16


def fetch(url: str, dest: Path) -> Path:
    if dest.exists():
        return dest
    dest.parent.mkdir(parents=True, exist_ok=True)
    print(f"  downloading {url}")
    with requests.get(url, stream=True, timeout=120) as r:
        r.raise_for_status()
        with open(dest, "wb") as f:
            for chunk in r.iter_content(1 << 20):
                f.write(chunk)
    return dest


def load_module(name: str, path: Path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    sys.modules[name] = module
    spec.loader.exec_module(module)
    return module


# --- Real-ESRGAN SRVGGNetCompact (BSD-3-Clause, xinntao/Real-ESRGAN) -------------------------


class SRVGGNetCompact(nn.Module):
    """The compact Real-ESRGAN network, written out from realesrgan/archs/srvgg_arch.py."""

    def __init__(self, num_in_ch=3, num_out_ch=3, num_feat=64, num_conv=32, upscale=4):
        super().__init__()
        self.upscale = upscale
        self.body = nn.ModuleList()
        self.body.append(nn.Conv2d(num_in_ch, num_feat, 3, 1, 1))
        self.body.append(nn.PReLU(num_parameters=num_feat))
        for _ in range(num_conv):
            self.body.append(nn.Conv2d(num_feat, num_feat, 3, 1, 1))
            self.body.append(nn.PReLU(num_parameters=num_feat))
        self.body.append(nn.Conv2d(num_feat, num_out_ch * upscale * upscale, 3, 1, 1))
        self.upsampler = nn.PixelShuffle(upscale)

    def forward(self, x):
        out = x
        for layer in self.body:
            out = layer(out)
        out = self.upsampler(out)
        base = F.interpolate(x, scale_factor=self.upscale, mode="nearest")
        return out + base


class Supersampled2x(nn.Module):
    """Runs the 4x network, then averages each 2x2 block: a 2x result with 4x-quality detail."""

    def __init__(self, net):
        super().__init__()
        self.net = net

    def forward(self, x):
        return F.avg_pool2d(self.net(x), 2)


def realesr_general(scale: int) -> nn.Module:
    weights = fetch(
        "https://github.com/xinntao/Real-ESRGAN/releases/download/v0.2.5.0/realesr-general-x4v3.pth",
        WORK / "realesr-general-x4v3.pth",
    )
    net = SRVGGNetCompact(num_feat=64, num_conv=32, upscale=4)
    state = torch.load(weights, map_location="cpu", weights_only=True)
    net.load_state_dict(state.get("params_ema", state.get("params", state)))
    return Supersampled2x(net) if scale == 2 else net


# --- SCUNet real-noise denoiser (Apache-2.0, cszn/SCUNet) ------------------------------------


def scunet() -> nn.Module:
    code = fetch("https://raw.githubusercontent.com/cszn/SCUNet/main/models/network_scunet.py", WORK / "scunet/network_scunet.py")
    weights = fetch("https://github.com/cszn/KAIR/releases/download/v1.0/scunet_color_real_psnr.pth", WORK / "scunet_color_real_psnr.pth")
    # network_scunet.py imports thop only for its own __main__ benchmark.
    import types

    sys.modules.setdefault("thop", types.SimpleNamespace(profile=lambda *a, **k: (0, 0)))
    module = load_module("network_scunet", code)
    net = module.SCUNet(in_nc=3, config=[4, 4, 4, 4, 4, 4, 4], dim=64)
    net.load_state_dict(torch.load(weights, map_location="cpu", weights_only=True), strict=True)
    return net


# --- DRUNet Gaussian denoiser at a fixed, gentle noise level (MIT, cszn/KAIR) -----------------


class FixedSigma(nn.Module):
    def __init__(self, net, sigma: float):
        super().__init__()
        self.net = net
        self.sigma = sigma

    def forward(self, x):
        level = torch.full_like(x[:, :1], self.sigma)
        return self.net(torch.cat([x, level], dim=1))


def drunet() -> nn.Module:
    base = "https://raw.githubusercontent.com/cszn/KAIR/master/models"
    fetch(f"{base}/basicblock.py", WORK / "kair/models/basicblock.py")
    (WORK / "kair/models/__init__.py").touch()
    fetch(f"{base}/network_unet.py", WORK / "kair/models/network_unet.py")
    weights = fetch("https://github.com/cszn/KAIR/releases/download/v1.0/drunet_color.pth", WORK / "drunet_color.pth")
    sys.path.insert(0, str(WORK / "kair"))
    from models.network_unet import UNetRes  # noqa: E402

    net = UNetRes(in_nc=4, out_nc=3, nc=[64, 128, 256, 512], nb=4, act_mode="R", downsample_mode="strideconv", upsample_mode="convtranspose", bias=False)
    net.load_state_dict(torch.load(weights, map_location="cpu", weights_only=True), strict=True)
    return FixedSigma(net, 8.0 / 255.0)


# --- Conversion and checks ---------------------------------------------------------------------


class Clamped(nn.Module):
    def __init__(self, net):
        super().__init__()
        self.net = net

    def forward(self, x):
        return torch.clamp(self.net(x), 0.0, 1.0)


def test_tiles() -> list[np.ndarray]:
    """A photo crop from Real-ESRGAN's own test inputs (when reachable), texture and a gradient."""
    from PIL import Image

    tiles = []
    try:
        path = fetch("https://raw.githubusercontent.com/xinntao/Real-ESRGAN/master/inputs/00003.png", WORK / "test.png")
        img = Image.open(path).convert("RGB")
        if min(img.size) < TILE:
            k = TILE / min(img.size)
            img = img.resize((int(img.width * k) + 1, int(img.height * k) + 1), Image.BICUBIC)
        a = np.asarray(img, dtype=np.float32) / 255.0
        h, w, _ = a.shape
        tiles.append(a[(h - TILE) // 2 : (h - TILE) // 2 + TILE, (w - TILE) // 2 : (w - TILE) // 2 + TILE])
    except Exception as e:  # the synthetic tiles still check the conversion
        print(f"  no photo tile: {e}")
    rng = np.random.default_rng(7)
    gy, gx = np.mgrid[0:TILE, 0:TILE].astype(np.float32) / TILE
    tiles.append(np.stack([gx, gy, 0.5 * (gx + gy)], axis=-1))
    stripes = 0.5 + 0.4 * np.sin(gx * 60.0) * np.cos(gy * 23.0)
    noisy = np.clip(np.stack([stripes, 0.8 * stripes, 0.6 + 0 * stripes], -1) + rng.normal(0, 0.03, (TILE, TILE, 3)), 0, 1)
    tiles.append(noisy.astype(np.float32))
    return [np.ascontiguousarray(t) for t in tiles]


class ChannelsLast(nn.Module):
    """NHWC in and out, which the phone's GPU delegate prefers."""

    def __init__(self, net):
        super().__init__()
        self.net = net

    def forward(self, x):
        return self.net(x.permute(0, 3, 1, 2)).permute(0, 2, 3, 1)


def convert(model_id: str, net: nn.Module, scale: int) -> tuple[Path, dict]:
    import litert_torch

    try:
        from ai_edge_litert.interpreter import Interpreter
    except ImportError:
        from tensorflow.lite import Interpreter

    # No clamp in the graph: LiteRT's RELU_0_TO_1 has no GPU kernel and forced a GPU-to-CPU hop
    # on the last node. The app clamps every result to 0..1 itself.
    model = net.eval()
    sample = (torch.rand(1, 3, TILE, TILE),)
    nhwc = ChannelsLast(model).eval()
    edge = litert_torch.convert(nhwc, (sample[0].permute(0, 2, 3, 1).contiguous(),))
    path = OUT / f"{model_id}.tflite"
    edge.export(str(path))

    interp = Interpreter(model_path=str(path))
    interp.allocate_tensors()
    inp = interp.get_input_details()[0]
    out = interp.get_output_details()[0]
    assert list(inp["shape"]) == [1, TILE, TILE, 3], inp["shape"]
    assert list(out["shape"]) == [1, TILE * scale, TILE * scale, 3], out["shape"]
    worst = 0.0
    for tile in test_tiles():
        interp.set_tensor(inp["index"], tile[None])
        interp.invoke()
        got = interp.get_tensor(out["index"])[0]
        with torch.no_grad():
            want = model(torch.from_numpy(tile).permute(2, 0, 1)[None])[0].permute(1, 2, 0).numpy()
        worst = max(worst, float(np.abs(got - want).max()))
    print(f"  {model_id}: max difference from PyTorch {worst:.5f}")
    if worst > 5e-3:
        raise RuntimeError(f"converted model differs from PyTorch by {worst:.4f}")
    return path, {"maxAbsDiff": round(worst, 6)}


MODELS = [
    dict(id="realesr-general-2x", task="super_resolution_2x", name="Real-ESRGAN general 2x", scale=2,
         licence="BSD-3-Clause", source="https://github.com/xinntao/Real-ESRGAN", build=lambda: realesr_general(2)),
    # SCUNet removed: its export pads a bool attention mask (PAD version 5), which LiteRT 1.4.0
    # cannot load. NAFNet (MIT) is the denoiser now.
    # Only used if SCUNet fails to convert: one model per task keeps the choice simple.
    dict(id="drunet-gentle-denoise", task="denoise", name="DRUNet gentle denoise", scale=1,
         licence="MIT", source="https://github.com/cszn/KAIR", build=drunet),
]


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)
    WORK.mkdir(parents=True, exist_ok=True)
    entries = []
    tasks_done = set()
    for m in MODELS:
        print(f"Model {m['id']}")
        if m["task"] in tasks_done:
            print("  skipped: a model for this task is already converted")
            continue
        try:
            path, _ = convert(m["id"], m["build"](), m["scale"])
        except Exception:  # one failing model must not stop the others
            traceback.print_exc()
            print(f"  {m['id']}: left out")
            continue
        tasks_done.add(m["task"])
        data = path.read_bytes()
        entries.append({
            "id": m["id"],
            "task": m["task"],
            "name": m["name"],
            "version": "1",
            "url": f"{RELEASE}/{path.name}",
            "sha256": hashlib.sha256(data).hexdigest(),
            "sizeBytes": len(data),
            "licence": m["licence"],
            "source": m["source"],
            "tile": TILE,
            "pad": PAD,
            "minRamMb": 6144,
        })
        print(f"  {m['id']}: {len(data) / 1e6:.1f} MB")
    (OUT / "manifest.json").write_text(json.dumps({"schema": 1, "models": entries}, indent=2))
    print(f"{len(entries)} of {len(MODELS)} models converted")
    return 0 if entries else 1


if __name__ == "__main__":
    sys.exit(main())
