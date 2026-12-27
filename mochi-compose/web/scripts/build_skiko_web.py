#!/usr/bin/env python3
# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0
"""
Builds the Skia runtime of the web demo (skiko.wasm and skiko.mjs) from the same Skiko release that Compose uses,
with one addition: text that stays steady while its layer moves or scales (MochiMovingText.h, shared with the
native Windows build).

Runs on Linux or macOS with JDK 21 and Emscripten 4.0.7 (`emcc`) on the PATH. The result goes to web/build/skiko.
Without it the web demo uses the published runtime, and small text jitters during page transitions.
"""

import shutil
import subprocess
import sys
import tarfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "native-win/scripts"))

from build_skiko_dll import OWN_CPP_DIR, SHA256, SKIKO_TAG, download_file, replace_in_cpp  # noqa: E402

WORK = ROOT / "web/build/skiko-source"
OUTPUT = ROOT / "web/build/skiko"


def main() -> None:
    archive = ROOT / "web/build/skiko.tar.gz"
    download_file(f"https://github.com/JetBrains/skiko/archive/refs/tags/{SKIKO_TAG}.tar.gz", archive, SHA256["skiko"])
    shutil.rmtree(WORK, ignore_errors=True)
    with tarfile.open(archive, "r:gz") as source:
        source.extractall(WORK, filter="data")
    project = next(WORK.iterdir()) / "skiko"

    bridge = project / "src/nativeJsMain/cpp"
    shutil.copy2(OWN_CPP_DIR / "MochiMovingText.h", bridge)
    replace_in_cpp(
        bridge / "paragraph/Paragraph.cc",
        ('#include "common.h"\n', '#include "common.h"\n#include "MochiMovingText.h"\n'),
        ("    instance->paint(canvas, x, y);\n", "    MochiMovingText::Draw(instance, canvas, x, y);\n"),
    )

    flags = ["-Pskiko.wasm.enabled=true", "-Pskiko.js.enabled=true", "-Pskiko.awt.enabled=false"]
    subprocess.run(["bash", "./gradlew", "--no-daemon", *flags, ":linkWasm"], cwd=project, check=True)

    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name in ("skiko.wasm", "skiko.mjs"):
        built = [path for path in (project / "build").rglob(name) if "link" in str(path).lower()]
        if len(built) != 1:
            raise RuntimeError(f"Expected one {name}, found {built}")
        shutil.copy2(built[0], OUTPUT / name)
        print(f"{name}: {(OUTPUT / name).stat().st_size / 1e6:.2f} MB")


if __name__ == "__main__":
    main()
