"""Adds ready-made LiteRT models to PresetCam's model list and checks every model with the app's runtime.

Run by .github/workflows/models.yml after convert.py, in an environment with ai-edge-litert pinned to
the same LiteRT version the app ships (see gradle/libs.versions.toml), so a model that would fail to
load on the phone (an op version the runtime doesn't know, as SCUNet once did) never gets published.

For each model it:
  1. downloads the file and checks its SHA-256 against the value pinned here,
  2. loads it with the app's runtime, checks the tensor shapes and runs real photo tiles through it,
  3. checks the result does its job (denoise removes added noise and leaves a clean tile alone; the
     eraser fills a hole in a smooth area so it matches its surroundings).

It then writes manifest-v2.json (schema 2) with, per task, the first model that passed. manifest.json
(schema 1) from convert.py is left as it is for PresetCam 0.13 and earlier.

Licences (code and weights), all allowing commercial use:
  NAFNet: MIT (megvii-research/NAFNet). MI-GAN: MIT code and MIT weights (Picsart-AI-Research/MI-GAN).
  The .tflite conversions are published by litert-community on Hugging Face.
"""

from __future__ import annotations

import hashlib
import json
import shutil
import sys
from pathlib import Path

import numpy as np
import requests

OUT = Path(sys.argv[1] if len(sys.argv) > 1 else "out")
WORK = Path("work")
RELEASE = "https://github.com/houssemsalah/PresetCam2/releases/download/models"
RUNTIME = "litert-" + __import__("importlib.metadata", fromlist=["version"]).version("ai-edge-litert")

PREBUILT = [
    dict(
        id="nafnet-sidd-denoise", task="denoise", name="NAFNet real-photo denoise", scale=1,
        licence="MIT", source="https://github.com/megvii-research/NAFNet",
        url="https://huggingface.co/litert-community/NAFNet-SIDD-width32-LiteRT/resolve/main/nafnet_sidd_width32_fp16.tflite",
        sha256="f8fbaa422411683c53e802cf7cc7cf9be0a0de00886ad4af057232e26b172a0c", size=62454048,
        tile=256, pad=32, range="unit", msPerTileGpu=110,
    ),
    dict(
        id="migan-512-eraser", task="inpaint", name="MI-GAN object eraser", scale=1,
        licence="MIT", source="https://github.com/Picsart-AI-Research/MI-GAN",
        url="https://huggingface.co/litert-community/MI-GAN-512-Places2-LiteRT/resolve/main/migan_fp16.tflite",
        sha256="ef53f8dca69e5ce29629441128322c4d9a0a527b2a043703e0ab497f2463c25f", size=16312640,
        tile=512, pad=0, range="signed", msPerTileGpu=70,
    ),
]

# Per task, which model to prefer when several pass. SCUNet stays as the denoise fallback only:
# it is three times the size and its attention layers keep it off the phone's GPU.
PREFERENCE = {
    "denoise": ["nafnet-sidd-denoise", "scunet-real-denoise", "drunet-gentle-denoise"],
    "super_resolution_2x": ["realesr-general-2x"],
    "inpaint": ["migan-512-eraser"],
}


def interpreter(path: Path):
    from ai_edge_litert.interpreter import Interpreter

    it = Interpreter(model_path=str(path), num_threads=4)
    it.allocate_tensors()
    return it


def sha256(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def fetch(url: str, dest: Path) -> Path:
    if dest.exists():
        return dest
    dest.parent.mkdir(parents=True, exist_ok=True)
    print(f"  downloading {url}")
    with requests.get(url, stream=True, timeout=300) as r:
        r.raise_for_status()
        tmp = dest.with_suffix(".part")
        with open(tmp, "wb") as f:
            for chunk in r.iter_content(1 << 20):
                f.write(chunk)
        tmp.rename(dest)
    return dest


def photo(size: int) -> np.ndarray:
    """A real photo crop (Real-ESRGAN's own test input, BSD-3) as float32 HWC in 0..1."""
    from PIL import Image

    path = fetch("https://raw.githubusercontent.com/xinntao/Real-ESRGAN/master/inputs/00003.png", WORK / "test.png")
    img = Image.open(path).convert("RGB")
    if min(img.size) < size:
        k = size / min(img.size)
        img = img.resize((int(img.width * k) + 1, int(img.height * k) + 1), Image.BICUBIC)
    a = np.asarray(img, dtype=np.float32) / 255.0
    h, w, _ = a.shape
    return np.ascontiguousarray(a[(h - size) // 2:(h - size) // 2 + size, (w - size) // 2:(w - size) // 2 + size])


def gradient(size: int) -> np.ndarray:
    gy, gx = np.mgrid[0:size, 0:size].astype(np.float32) / size
    return np.stack([0.3 + 0.4 * gx, 0.4 + 0.3 * gy, 0.5 - 0.2 * gx], axis=-1).astype(np.float32)


def layout_of(shape, channels: int, side: int) -> str:
    shape = list(shape)
    if shape == [1, channels, side, side]:
        return "nchw"
    if shape == [1, side, side, channels]:
        return "nhwc"
    raise RuntimeError(f"unexpected tensor shape {shape}, expected {channels} x {side}^2")


def to_model(x: np.ndarray, layout: str) -> np.ndarray:
    """HWC -> the model's layout with a batch of one."""
    return (x.transpose(2, 0, 1) if layout == "nchw" else x)[None].astype(np.float32)


def from_model(y: np.ndarray, layout: str) -> np.ndarray:
    return y[0].transpose(1, 2, 0) if layout == "nchw" else y[0]


def run(it, x: np.ndarray) -> np.ndarray:
    inp = it.get_input_details()[0]
    out = it.get_output_details()[0]
    it.set_tensor(inp["index"], x)
    it.invoke()
    return it.get_tensor(out["index"])


def psnr(a: np.ndarray, b: np.ndarray) -> float:
    mse = float(np.mean((a - b) ** 2))
    return 99.0 if mse == 0 else 10 * np.log10(1.0 / mse)


def check_restore(path: Path, tile: int, scale: int, signed: bool, task: str) -> str:
    """Loads a tile model with the app's runtime and checks shape and, for denoise, quality."""
    it = interpreter(path)
    inl = layout_of(it.get_input_details()[0]["shape"], 3, tile)
    outl = layout_of(it.get_output_details()[0]["shape"], 3, tile * scale)
    enc = (lambda v: v * 2 - 1) if signed else (lambda v: v)
    dec = (lambda v: (v + 1) / 2) if signed else (lambda v: v)
    clean = photo(tile)
    out = np.clip(dec(from_model(run(it, to_model(enc(clean), inl)), outl)), 0, 1)
    if not np.isfinite(out).all():
        raise RuntimeError("output has NaN or infinity")
    if task == "denoise":
        drift = float(np.mean(np.abs(out - clean)))
        rng = np.random.default_rng(11)
        noisy = np.clip(clean + rng.normal(0, 0.04, clean.shape).astype(np.float32), 0, 1)
        den = np.clip(dec(from_model(run(it, to_model(enc(noisy), inl)), outl)), 0, 1)
        gain = psnr(den, clean) - psnr(noisy, clean)
        print(f"    clean tile drift {drift:.4f}, denoise gain {gain:.1f} dB")
        if drift > 0.02:
            raise RuntimeError(f"changes a clean tile too much ({drift:.3f})")
        if gain < 3.0:
            raise RuntimeError(f"removes too little noise ({gain:.1f} dB)")
        return f"drift {drift:.4f}, gain {gain:.1f} dB"
    return f"{inl} in, {outl} out"


def check_eraser(path: Path) -> str:
    """MI-GAN's input is concat(mask - 0.5, rgb * mask) with rgb in -1..1 and mask 1 = keep."""
    it = interpreter(path)
    inl = layout_of(it.get_input_details()[0]["shape"], 4, 512)
    outl = layout_of(it.get_output_details()[0]["shape"], 3, 512)
    results = []
    for name, img, limit in [("gradient", gradient(512), 0.05), ("photo", photo(512), 0.2)]:
        keep = np.ones((512, 512, 1), np.float32)
        keep[196:316, 196:316] = 0
        rgb = img * 2 - 1
        x = np.concatenate([keep - 0.5, rgb * keep], axis=-1)
        y = from_model(run(it, to_model(x, inl)), outl)
        if not np.isfinite(y).all():
            raise RuntimeError("output has NaN or infinity")
        filled = np.clip((y + 1) / 2, 0, 1)
        err = float(np.mean(np.abs(filled[196:316, 196:316] - img[196:316, 196:316])))
        print(f"    {name}: hole error {err:.4f}")
        if err > limit:
            raise RuntimeError(f"fills the {name} hole badly ({err:.3f})")
        results.append(f"{name} {err:.3f}")
    return ", ".join(results)


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)
    WORK.mkdir(parents=True, exist_ok=True)
    print(f"Runtime {RUNTIME}")
    candidates: dict[str, dict] = {}

    # Models convert.py made: check each loads and runs with the app's runtime.
    v1 = json.loads((OUT / "manifest.json").read_text()) if (OUT / "manifest.json").exists() else {"models": []}
    for e in v1["models"]:
        print(f"Model {e['id']} (converted)")
        try:
            note = check_restore(OUT / Path(e["url"]).name, e["tile"], 2 if "2x" in e["task"] else 1, False, e["task"])
            candidates[e["id"]] = dict(e, range="unit", runtime=RUNTIME)
            print(f"  passed: {note}")
        except Exception as ex:  # noqa: BLE001 - one model must not stop the others
            print(f"  left out: {ex}")

    for m in PREBUILT:
        print(f"Model {m['id']} (prebuilt)")
        try:
            path = fetch(m["url"], WORK / f"{m['id']}.tflite")
            digest = sha256(path)
            if digest != m["sha256"] or path.stat().st_size != m["size"]:
                raise RuntimeError(f"file changed upstream: sha256 {digest}, {path.stat().st_size} bytes")
            if m["task"] == "inpaint":
                note = check_eraser(path)
            else:
                note = check_restore(path, m["tile"], m["scale"], m["range"] == "signed", m["task"])
            shutil.copy(path, OUT / f"{m['id']}.tflite")
            candidates[m["id"]] = {
                "id": m["id"], "task": m["task"], "name": m["name"], "version": "1",
                "url": f"{RELEASE}/{m['id']}.tflite", "sha256": digest, "sizeBytes": m["size"],
                "licence": m["licence"], "source": m["source"], "tile": m["tile"], "pad": m["pad"],
                "minRamMb": 6144, "msPerTileGpu": m["msPerTileGpu"], "range": m["range"], "runtime": RUNTIME,
            }
            print(f"  passed: {note}")
        except Exception as ex:  # noqa: BLE001
            print(f"  left out: {ex}")

    entries = []
    for task, order in PREFERENCE.items():
        chosen = next((candidates[i] for i in order if i in candidates), None)
        print(f"{task}: {chosen['id'] if chosen else 'none'}")
        if chosen:
            entries.append(chosen)
    (OUT / "manifest-v2.json").write_text(json.dumps({"schema": 2, "models": entries}, indent=2))
    # What passed is still published, so one failing model doesn't hold back the others; the
    # workflow fails afterwards on missing.txt so the gap is seen.
    missing = [t for t in PREFERENCE if not any(e["task"] == t for e in entries)]
    (OUT / "missing.txt").write_text("\n".join(missing))
    if missing:
        print(f"No model passed for: {', '.join(missing)}")
    return 0 if entries else 1


if __name__ == "__main__":
    sys.exit(main())
