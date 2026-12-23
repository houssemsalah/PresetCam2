"""Writes manifest-v3.json: the published manifest-v2.json with the native Real-ESRGAN models.

The 2x entry becomes realesr-x2plus and a 4x entry (realesr-x4plus) is added. Every other model is
kept as published. Each new model is loaded with the app's own LiteRT runtime (1.4.0) and run on
one tile first, so a model the phone couldn't load never reaches the manifest.

Usage: python manifest_v3.py OUT_DIR
"""

from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np
import requests

OUT = Path(sys.argv[1] if len(sys.argv) > 1 else "out")
RELEASE = "https://github.com/houssemsalah/PresetCam2/releases/download/models"
NEW = ["realesr-x2plus", "realesr-x4plus"]
MIN_RAM_MB = {"realesr-x2plus": 6144, "realesr-x4plus": 8192}


def runs_on_app_runtime(path: Path, tile: int, scale: int) -> None:
    from ai_edge_litert.interpreter import Interpreter

    it = Interpreter(model_path=str(path), num_threads=2)
    it.allocate_tensors()
    inp, out = it.get_input_details()[0], it.get_output_details()[0]
    it.set_tensor(inp["index"], np.random.default_rng(1).random((1, tile, tile, 3), dtype=np.float32))
    it.invoke()
    got = it.get_tensor(out["index"])
    if got.shape != (1, tile * scale, tile * scale, 3) or not np.isfinite(got).all():
        raise SystemExit(f"{path.name} does not run on LiteRT 1.4.0: {got.shape}")


def main() -> int:
    published = requests.get(f"{RELEASE}/manifest-v2.json", timeout=60)
    published.raise_for_status()
    manifest = published.json()
    entries = []
    for model_id in NEW:
        info = json.loads((OUT / f"{model_id}.json").read_text())
        scale = 2 if info["task"] == "super_resolution_2x" else 4
        runs_on_app_runtime(OUT / info["file"], info["tile"], scale)
        entries.append({
            "id": model_id, "task": info["task"], "name": info["name"], "version": "1",
            "url": f"{RELEASE}/{info['file']}", "sha256": info["sha256"], "sizeBytes": info["sizeBytes"],
            "licence": info["licence"], "source": info["source"], "tile": info["tile"], "pad": info["pad"],
            "minRamMb": MIN_RAM_MB[model_id], "range": "unit", "runtime": "litert-1.4.0",
        })
    tasks = {e["task"] for e in entries}
    models = []
    for m in manifest["models"]:
        if m["task"] in tasks:
            if m["task"] == "super_resolution_2x":
                models += entries
            continue
        models.append(m)
    for e in entries:
        if e not in models:
            models.append(e)
    manifest["models"] = models
    (OUT / "manifest-v3.json").write_text(json.dumps(manifest, indent=2) + "\n")
    print("manifest-v3.json:", [m["id"] for m in models])
    return 0


if __name__ == "__main__":
    sys.exit(main())
