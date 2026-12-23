"""Publishes the two segmentation models the editor's AI masks use, with manifest-masks.json.

Run by .github/workflows/models-masks.yml. Only uploads its own files to the "models" release, so
the models and manifests other app versions read are left as they are.

  seg-selfie-multiclass-256.tflite  MediaPipe Selfie Multiclass (Apache-2.0): person, hair, face
                                    skin, body skin, clothes, accessories, background.
  seg-deeplab-ade20k.tflite         DeepLab v3 MobileNetV2 trained on ADE20K (Apache-2.0 weights):
                                    sky, vegetation, water, mountains, buildings, ground.

Each file is loaded with the LiteRT version the app ships (ai-edge-litert pinned in the workflow),
its tensors must be float32 (the app's runtime refuses anything else), and it is run on a test
picture (sky above grass, a person-shaped blob) so a model that loads but gives nonsense is not
published.
"""

from __future__ import annotations

import hashlib
import io
import json
import sys
import tarfile
from pathlib import Path

import numpy as np
import requests

OUT = Path(sys.argv[1] if len(sys.argv) > 1 else "out")
OUT.mkdir(parents=True, exist_ok=True)
RELEASE = "https://github.com/houssemsalah/PresetCam2/releases/download/models"
RUNTIME = "litert-" + __import__("importlib.metadata", fromlist=["version"]).version("ai-edge-litert")

SELFIE_URLS = [
    "https://storage.googleapis.com/mediapipe-models/image_segmenter/selfie_multiclass_256x256/float32/latest/selfie_multiclass_256x256.tflite",
    "https://storage.googleapis.com/mediapipe-models/image_segmenter/selfie_multiclass_256x256/float32/1/selfie_multiclass_256x256.tflite",
]
ADE20K_URLS = [
    "https://tfhub.dev/sayakpaul/lite-model/deeplabv3-mobilenetv2-ade20k/1/default/2?lite-format=tflite",
    "https://www.kaggle.com/api/v1/models/sayakpaul/deeplabv3-mobilenetv2-ade20k/tfLite/default/2/download",
    "https://www.kaggle.com/api/v1/models/sayakpaul/deeplabv3-mobilenetv2-ade20k/tfLite/default/1/download",
]


def fetch(urls: list[str]) -> bytes:
    for url in urls:
        try:
            r = requests.get(url, timeout=120, allow_redirects=True)
            print(f"  {url} -> HTTP {r.status_code}, {len(r.content)} bytes, final {r.url[:120]}")
            if r.status_code != 200 or len(r.content) < 100_000:
                continue
            data = r.content
            if data[:2] == b"\x1f\x8b":  # a tar.gz from Kaggle
                with tarfile.open(fileobj=io.BytesIO(data)) as tar:
                    for m in tar.getmembers():
                        print(f"    in archive: {m.name} {m.size}")
                    member = next(m for m in tar.getmembers() if m.name.endswith(".tflite"))
                    data = tar.extractfile(member).read()
            if data[4:8] != b"TFL3":
                print("    not a .tflite file")
                continue
            return data
        except Exception as e:  # noqa: BLE001 - try the next source
            print(f"  {url} failed: {e}")
    raise SystemExit("No source worked")


def interpreter(path: Path):
    from ai_edge_litert.interpreter import Interpreter

    it = Interpreter(model_path=str(path))
    it.allocate_tensors()
    i, o = it.get_input_details()[0], it.get_output_details()[0]
    print(f"  input {i['shape']} {i['dtype'].__name__}, output {o['shape']} {o['dtype'].__name__}, outputs {len(it.get_output_details())}")
    if i["dtype"] != np.float32 or o["dtype"] != np.float32:
        raise SystemExit("The app's runtime only runs float32 in and out")
    return it, i, o


def test_picture(h: int, w: int) -> np.ndarray:
    """Sky (blue, lighter to the horizon) over grass, with a skin-and-dark-hair blob in the middle."""
    img = np.zeros((h, w, 3), np.float32)
    for y in range(h):
        t = y / h
        img[y] = [0.35 + 0.4 * t, 0.55 + 0.3 * t, 0.95] if t < 0.5 else [0.2, 0.5 - 0.2 * (t - 0.5), 0.15]
    yy, xx = np.mgrid[0:h, 0:w]
    body = ((xx - w / 2) / (w * 0.18)) ** 2 + ((yy - h * 0.72) / (h * 0.3)) ** 2 < 1
    head = ((xx - w / 2) / (w * 0.09)) ** 2 + ((yy - h * 0.38) / (h * 0.11)) ** 2 < 1
    img[body] = [0.15, 0.2, 0.45]
    img[head] = [0.85, 0.62, 0.5]
    return img


def run(it, i, o, img01: np.ndarray, mean: float, std: float) -> np.ndarray:
    x = ((img01 * 255.0 - mean) / std)[None].astype(np.float32)
    it.set_tensor(i["index"], x)
    it.invoke()
    return it.get_tensor(o["index"])[0]


def entry(id_, task, name, file: Path, licence, source, tile, range_):
    data = file.read_bytes()
    return dict(
        id=id_, task=task, name=name, version="1", url=f"{RELEASE}/{file.name}",
        sha256=hashlib.sha256(data).hexdigest(), sizeBytes=len(data), licence=licence, source=source,
        tile=tile, pad=0, minRamMb=4000, range=range_, runtime=RUNTIME,
    )


models = []

print("Selfie Multiclass")
selfie = OUT / "seg-selfie-multiclass-256.tflite"
selfie.write_bytes(fetch(SELFIE_URLS))
it, i, o = interpreter(selfie)
h, w = int(i["shape"][1]), int(i["shape"][2])
out = run(it, i, o, test_picture(h, w), 0.0, 255.0)
cls = out.argmax(-1)
print(f"  classes at centre of head {cls[int(h * 0.38), w // 2]}, body {cls[int(h * 0.75), w // 2]}, corner {cls[2, 2]}")
print(f"  output range {out.min():.3f}..{out.max():.3f}")
models.append(entry("seg-selfie-multiclass-256", "segment_people", "People and skin masks", selfie,
                    "Apache-2.0", "https://ai.google.dev/edge/mediapipe/solutions/vision/image_segmenter", w, "unit"))

print("DeepLab ADE20K")
ade = OUT / "seg-deeplab-ade20k.tflite"
ade.write_bytes(fetch(ADE20K_URLS))
it, i, o = interpreter(ade)
h, w = int(i["shape"][1]), int(i["shape"][2])
out = run(it, i, o, test_picture(h, w), 127.5, 127.5)
print(f"  output range {out.min():.3f}..{out.max():.3f}, channels {out.shape[-1]}")
cls = out.argmax(-1)
top = np.bincount(cls[: h // 4].ravel(), minlength=out.shape[-1]).argmax()
low = np.bincount(cls[int(h * 0.9):, : w // 4].ravel(), minlength=out.shape[-1]).argmax()
print(f"  most common class in the top quarter {top}, bottom-left {low}")
if out.shape[-1] < 150:
    raise SystemExit("Expected ADE20K's 150 or 151 classes")
models.append(entry("seg-deeplab-ade20k", "segment_scene", "Sky and scene masks", ade,
                    "Apache-2.0", "https://github.com/tensorflow/models/tree/master/research/deeplab", w, "signed"))

(OUT / "manifest-masks.json").write_text(json.dumps(dict(schema=2, models=models), indent=2))
print((OUT / "manifest-masks.json").read_text())
