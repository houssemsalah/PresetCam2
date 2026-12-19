"""Writes README.md pages for the UI gallery so GitHub shows every image with the test summary.

Usage: python3 make_index.py <gallery dir> <title line>
"""
import os
import sys

root, title = sys.argv[1], sys.argv[2]
sections = ["screens", "captures", "looks", "retouch-studio", "editor-tools"]
lines = [f"# PresetCam UI gallery", "", title, ""]
for name in sections:
    path = os.path.join(root, name)
    if not os.path.isdir(path):
        continue
    lines.append(f"- [{name}]({name}/README.md)")
    page = [f"# {name}", ""]
    summary = os.path.join(path, "summary.md")
    if os.path.exists(summary):
        with open(summary, encoding="utf-8") as f:
            page += [f.read(), ""]
    for file in sorted(os.listdir(path)):
        if file.endswith(".jpg"):
            page += [f"### {file}", "", f"![{file}]({file})", ""]
        elif file.endswith(".mp4"):
            page += [f"- [{file}]({file})"]
    with open(os.path.join(path, "README.md"), "w", encoding="utf-8") as f:
        f.write("\n".join(page) + "\n")
with open(os.path.join(root, "README.md"), "w", encoding="utf-8") as f:
    f.write("\n".join(lines) + "\n")
