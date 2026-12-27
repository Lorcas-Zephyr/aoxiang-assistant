#!/usr/bin/env python3
# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0
"""
Syncs upstream shared Kotlin sources from JetBrains/compose-multiplatform-core @ v1.12.2
(Apache-2.0) into each self-built mingwX64 module's gitignored build/upstream/ directory.
All Windows/mingwX64 platform actuals and Win32 host code are self-developed and checked into
native-win/<module>/src/mingwX64Main/kotlin.
"""

from __future__ import annotations

import hashlib
import shutil
import tarfile
import urllib.request
from pathlib import Path

from cmp_patches import apply_patches

CMP_CORE_TAG = "v1.12.2"
# After bumping the tag, update the checksum from the new archive.
CMP_CORE_SHA256 = "dc5e99a96869cc1561e72543aa1877593cc96c74ab196f10d64d910691fdc215"
MIN_FREE_GB = 3.0

SCRIPT_DIR = Path(__file__).resolve().parent
NATIVE_WIN_DIR = SCRIPT_DIR.parent
CACHE_DIR = NATIVE_WIN_DIR / ".cache"

# Mapping: local module dir -> (upstream relative module dir, tuple of upstream sourceSets to sync)
MODULES: dict[str, tuple[str, tuple[str, ...]]] = {
    "compose-ui-geometry": (
        "compose/ui/ui-geometry",
        ("commonMain",),
    ),
    "compose-ui-unit": (
        "compose/ui/ui-unit",
        ("commonMain", "nonAndroidMain", "nonJvmMain"),
    ),
    "compose-ui-util": (
        "compose/ui/ui-util",
        ("commonMain", "nonJvmMain"),
    ),
    "compose-ui-graphics": (
        "compose/ui/ui-graphics",
        ("commonMain", "nonJvmMain", "skikoMain", "skikoExcludingWebMain", "nativeMain"),
    ),
    "compose-ui-text": (
        "compose/ui/ui-text",
        ("commonMain", "nonJvmMain", "skikoMain", "nativeMain"),
    ),
    "compose-animation-core": (
        "compose/animation/animation-core",
        ("commonMain", "nonJvmMain"),
    ),
    "compose-animation": (
        "compose/animation/animation",
        ("commonMain", "nonAndroidMain", "nonJvmMain"),
    ),
    "compose-ui": (
        "compose/ui/ui",
        ("commonMain", "nonJvmMain", "skikoMain", "nativeMain"),
    ),
    "compose-ui-backhandler": (
        "compose/ui/ui-backhandler",
        ("commonMain", "jbMain"),
    ),
    "compose-foundation-layout": (
        "compose/foundation/foundation-layout",
        ("commonMain", "nonJvmMain", "skikoMain"),
    ),
    "compose-foundation": (
        "compose/foundation/foundation",
        ("commonMain", "nonJvmMain", "skikoMain", "nativeMain"),
    ),
}


def check_disk_space(stage: str) -> None:
    usage = shutil.disk_usage(NATIVE_WIN_DIR.anchor)
    free_gb = usage.free / (1024 ** 3)
    print(f"[disk] {stage}: {free_gb:.2f} GB free on {NATIVE_WIN_DIR.anchor}")
    if free_gb < MIN_FREE_GB:
        raise RuntimeError(
            f"Free space on {NATIVE_WIN_DIR.anchor} dropped to {free_gb:.2f} GB (< {MIN_FREE_GB} GB limit). Stopping."
        )


def download_file(url: str, dest: Path, sha256: str) -> None:
    dest.parent.mkdir(parents=True, exist_ok=True)
    tmp = dest.with_suffix(dest.suffix + ".part")
    print(f"[download] {url} -> {dest.name}")
    req = urllib.request.Request(url, headers={"User-Agent": "mochi-native-win-sync/1.0"})
    with urllib.request.urlopen(req, timeout=240) as resp, open(tmp, "wb") as out:
        shutil.copyfileobj(resp, out, length=1024 * 1024)
    with open(tmp, "rb") as downloaded:
        actual = hashlib.file_digest(downloaded, "sha256").hexdigest()
    if actual != sha256:
        tmp.unlink()
        raise RuntimeError(f"Checksum mismatch for {url}: expected {sha256}, got {actual}")
    tmp.replace(dest)


def ensure_upstream_cache() -> Path:
    cache_root = CACHE_DIR / f"cmp-core-{CMP_CORE_TAG}"
    marker = cache_root / "compose" / "ui" / "ui" / "src" / "commonMain"
    if marker.is_dir():
        return cache_root

    check_disk_space("before cmp-core download")
    tar_path = CACHE_DIR / f"cmp-core-{CMP_CORE_TAG}.tar.gz"
    url = f"https://github.com/JetBrains/compose-multiplatform-core/archive/refs/tags/{CMP_CORE_TAG}.tar.gz"
    if not tar_path.is_file():
        download_file(url, tar_path, CMP_CORE_SHA256)

    wanted_prefixes: list[str] = []
    for upstream_mod, source_sets in MODULES.values():
        for ss in source_sets:
            wanted_prefixes.append(f"{upstream_mod}/src/{ss}/")

    if cache_root.exists():
        shutil.rmtree(cache_root)
    cache_root.mkdir(parents=True, exist_ok=True)

    print(f"[cmp-core] Extracting {len(MODULES)} modules from {CMP_CORE_TAG}...")
    with tarfile.open(tar_path, "r:gz") as tf:
        for member in tf.getmembers():
            parts = member.name.split("/", 1)
            if len(parts) < 2:
                continue
            rel = parts[1]
            if any(rel.startswith(p) for p in wanted_prefixes) and rel.endswith(".kt"):
                target = cache_root / rel
                target.parent.mkdir(parents=True, exist_ok=True)
                with tf.extractfile(member) as src_f, open(target, "wb") as dst_f:
                    shutil.copyfileobj(src_f, dst_f)

    tar_path.unlink(missing_ok=True)
    check_disk_space("after cmp-core extract")
    return cache_root


def sync_modules(cache_root: Path) -> None:
    for local_mod, (upstream_mod, source_sets) in MODULES.items():
        dst_base = NATIVE_WIN_DIR / local_mod / "build" / "upstream"
        marker = dst_base / f".synced-{CMP_CORE_TAG}"
        if marker.is_file():
            continue
        if dst_base.exists():
            shutil.rmtree(dst_base)
        count = 0
        for ss in source_sets:
            src_dir = cache_root / upstream_mod / "src" / ss / "kotlin"
            if src_dir.is_dir():
                dst_dir = dst_base / ss / "kotlin"
                shutil.copytree(src_dir, dst_dir)
                count += sum(1 for _ in dst_dir.rglob("*.kt"))
        dst_base.mkdir(parents=True, exist_ok=True)
        marker.write_text(CMP_CORE_TAG, encoding="utf-8")
        print(f"[cmp-core] Synced {local_mod}: {count} .kt files ({', '.join(source_sets)})")


def main() -> None:
    check_disk_space("start")
    cache_root = ensure_upstream_cache()
    sync_modules(cache_root)
    apply_patches(NATIVE_WIN_DIR)


if __name__ == "__main__":
    main()
