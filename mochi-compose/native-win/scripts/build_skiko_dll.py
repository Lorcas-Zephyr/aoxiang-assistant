#!/usr/bin/env python3
# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0
"""
Self-builds Skiko for Kotlin/Native Windows (mingwX64) from upstream sources:
  - JetBrains/skiko @ v0.150.2 (Apache-2.0)
  - JetBrains/skia  @ m150-a3f509bf52 Windows Release x64 static archives (BSD-3-Clause)
  - C-ABI DLL + GNU import library isolation pattern adapted with attribution from
    bitsycore/skiko (Route 1a, Apache-2.0) and bitsycore/compose-desktop-native (MIT).

Outputs under native-win/skiko/build/:
  - upstream/kotlin/{commonMain,nativeJsMain,nativeMain} : upstream Kotlin sources (patched for LLP64)
  - native-dist/skiko-windows-x64.dll                    : self-built C-ABI Skia+Skiko DLL (D3D12 + GL + CPU)
  - native-dist/libskiko-windows-x64.dll.a               : GNU import library embedded into mingwX64 klib
  - native-dist/icudtl.dat                               : Skia ICU data table
"""

from __future__ import annotations

import concurrent.futures
import hashlib
import os
import re
import shutil
import subprocess
import sys
import tarfile
import urllib.request
import zipfile
from pathlib import Path

SKIKO_TAG = "v0.150.2"
SKIA_TAG = "m150-a3f509bf52"
XWIN_VERSION = "0.10.0"

# Pinned downloads. After bumping a version above, update the checksum from the new file.
SHA256 = {
    "xwin": "96e83665ef5c1406aabd0be603a8d08e67e604f36fda630b6807ee948a614e26",
    "skia": "b7891ecc225d7d7e890e42e92b9c7f959529db469f6a052fa95def5d92e2d5b6",
    "skiko": "71ea91b6957d61ac812c9c1322439ffb13b7d367db303c756511a3c6eb31cdba",
}
MIN_FREE_GB = 3.0

SCRIPT_DIR = Path(__file__).resolve().parent
NATIVE_WIN_DIR = SCRIPT_DIR.parent
CACHE_DIR = NATIVE_WIN_DIR / ".cache"
SKIKO_BUILD_DIR = NATIVE_WIN_DIR / "skiko" / "build"
UPSTREAM_KT_DIR = SKIKO_BUILD_DIR / "upstream" / "kotlin"
UPSTREAM_CPP_DIR = SKIKO_BUILD_DIR / "upstream" / "cpp"
DIST_DIR = SKIKO_BUILD_DIR / "native-dist"
OWN_CPP_DIR = NATIVE_WIN_DIR / "skiko" / "src" / "cpp"


def dll_fingerprint() -> str:
    """Changes whenever this script or our own C++ changes, so an outdated DLL is never reused."""
    digest = hashlib.sha256()
    for path in [Path(__file__), *sorted(OWN_CPP_DIR.rglob("*"))]:
        if path.is_file():
            digest.update(path.read_bytes().replace(b"\r\n", b"\n"))
    return digest.hexdigest()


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
    req = urllib.request.Request(url, headers={"User-Agent": "mochi-native-win-builder/1.0"})
    with urllib.request.urlopen(req, timeout=180) as resp, open(tmp, "wb") as out:
        shutil.copyfileobj(resp, out, length=1024 * 1024)
    with open(tmp, "rb") as downloaded:
        actual = hashlib.file_digest(downloaded, "sha256").hexdigest()
    if actual != sha256:
        tmp.unlink()
        raise RuntimeError(f"Checksum mismatch for {url}: expected {sha256}, got {actual}")
    tmp.replace(dest)


def find_llvm_bin() -> Path:
    """Locate Android NDK LLVM bin directory and ensure lld-link.exe wrapper exists."""
    sdk_root = os.environ.get("ANDROID_SDK_ROOT") or os.environ.get("ANDROID_HOME")
    if not sdk_root:
        sdk_root = str(Path.home() / "AppData" / "Local" / "Android" / "Sdk")
    ndk_root = Path(sdk_root) / "ndk"
    candidates = sorted(ndk_root.glob("*/toolchains/llvm/prebuilt/windows-x86_64/bin"), reverse=True)
    if not candidates:
        raise RuntimeError(f"No Android NDK LLVM toolchain found under {ndk_root}")
    ndk_bin = candidates[0]
    for tool in ("clang-cl.exe", "ld.lld.exe", "llvm-readobj.exe", "llvm-dlltool.exe"):
        if not (ndk_bin / tool).is_file():
            raise RuntimeError(f"Missing {tool} in {ndk_bin}")

    shim_dir = CACHE_DIR / "llvm-shim"
    shim_dir.mkdir(parents=True, exist_ok=True)
    lld_link = shim_dir / "lld-link.exe"
    ld_lld = ndk_bin / "ld.lld.exe"
    if not lld_link.is_file() or lld_link.stat().st_size != ld_lld.stat().st_size:
        shutil.copy2(ld_lld, lld_link)
    return ndk_bin


def ensure_xwin_sdk() -> Path:
    # Only a finished SDK gets this name, so an interrupted run is never mistaken for a usable one.
    sdk_dir = CACHE_DIR / "windows-sdk"
    if sdk_dir.is_dir():
        return sdk_dir

    check_disk_space("before xwin")
    xwin_dir = CACHE_DIR / "xwin-bin"
    xwin_exe = xwin_dir / f"xwin-{XWIN_VERSION}-x86_64-pc-windows-msvc" / "xwin.exe"
    if not xwin_exe.is_file():
        archive = CACHE_DIR / f"xwin-{XWIN_VERSION}.tar.gz"
        url = (
            f"https://github.com/Jake-Shadle/xwin/releases/download/{XWIN_VERSION}/"
            f"xwin-{XWIN_VERSION}-x86_64-pc-windows-msvc.tar.gz"
        )
        download_file(url, archive, SHA256["xwin"])
        xwin_dir.mkdir(parents=True, exist_ok=True)
        with tarfile.open(archive, "r:gz") as tf:
            tf.extractall(xwin_dir, filter="data")
        archive.unlink(missing_ok=True)

    xwin_cache = CACHE_DIR / "xwin-tmp"
    partial_dir = CACHE_DIR / "windows-sdk.partial"
    shutil.rmtree(partial_dir, ignore_errors=True)
    cmd = [
        str(xwin_exe),
        "--accept-license",
        "--http-retry",
        "3",
        "--cache-dir",
        str(xwin_cache),
        "--arch",
        "x86_64",
        "splat",
        # The default layout needs a symlink, which Windows refuses without admin rights or developer mode.
        "--use-winsysroot-style",
        "--preserve-ms-arch-notation",
        "--disable-symlinks",
        "--output",
        str(partial_dir),
    ]
    print("[xwin] Downloading minimal MSVC CRT + Windows SDK headers & import libs...")
    try:
        subprocess.run(cmd, check=True)
    finally:
        shutil.rmtree(xwin_cache, ignore_errors=True)
    partial_dir.replace(sdk_dir)
    check_disk_space("after xwin")
    return sdk_dir


def ensure_skia() -> Path:
    skia_dir = CACHE_DIR / f"skia-{SKIA_TAG}"
    lib_dir = skia_dir / "out" / "Release-windows-x64"
    if (lib_dir / "skia.lib").is_file():
        return skia_dir

    check_disk_space("before skia download")
    zip_name = f"Skia-{SKIA_TAG}-windows-Release-x64.zip"
    zip_path = CACHE_DIR / zip_name
    url = f"https://github.com/JetBrains/skia/releases/download/{SKIA_TAG}/{zip_name}"
    if not zip_path.is_file():
        download_file(url, zip_path, SHA256["skia"])

    if skia_dir.exists():
        shutil.rmtree(skia_dir)
    skia_dir.mkdir(parents=True, exist_ok=True)
    print(f"[skia] Extracting {zip_name}...")
    with zipfile.ZipFile(zip_path, "r") as zf:
        zf.extractall(skia_dir)
    zip_path.unlink(missing_ok=True)

    # Standardize lib*.lib names without 'lib' prefix (matching SkikoProjectContext.kt)
    for lib_file in lib_dir.glob("lib*.lib"):
        stripped = lib_dir / lib_file.name[3:]
        if not stripped.exists():
            shutil.copy2(lib_file, stripped)

    check_disk_space("after skia extract")
    return skia_dir


def ensure_skiko_sources() -> Path:
    src_root = CACHE_DIR / f"skiko-{SKIKO_TAG}"
    marker = src_root / "skiko" / "src" / "commonMain" / "kotlin" / "org" / "jetbrains" / "skia" / "Canvas.kt"
    if marker.is_file():
        return src_root / "skiko" / "src"

    tar_path = CACHE_DIR / f"skiko-{SKIKO_TAG}.tar.gz"
    url = f"https://github.com/JetBrains/skiko/archive/refs/tags/{SKIKO_TAG}.tar.gz"
    download_file(url, tar_path, SHA256["skiko"])

    if src_root.exists():
        shutil.rmtree(src_root)
    src_root.mkdir(parents=True, exist_ok=True)

    wanted_prefixes = (
        "skiko/src/commonMain/",
        "skiko/src/nativeJsMain/",
        "skiko/src/nativeMain/",
        "skiko/src/linuxMain/",
    )
    print(f"[skiko] Extracting {SKIKO_TAG} sources...")
    with tarfile.open(tar_path, "r:gz") as tf:
        for member in tf.getmembers():
            parts = member.name.split("/", 1)
            if len(parts) < 2:
                continue
            rel = parts[1]
            if any(rel.startswith(p) for p in wanted_prefixes):
                target = src_root / rel
                if member.isdir():
                    target.mkdir(parents=True, exist_ok=True)
                elif member.isfile():
                    target.parent.mkdir(parents=True, exist_ok=True)
                    with tf.extractfile(member) as src_f, open(target, "wb") as dst_f:
                        shutil.copyfileobj(src_f, dst_f)
    tar_path.unlink(missing_ok=True)
    return src_root / "skiko" / "src"


def replace_in_cpp(path: Path, *edits: tuple[str, str]) -> None:
    text = path.read_text(encoding="utf-8")
    for original, replacement in edits:
        if text.count(original) != 1:
            raise RuntimeError(f"Could not find {original!r} in {path.name}")
        text = text.replace(original, replacement)
    path.write_text(text, encoding="utf-8")


def prepare_patched_skiko_tree(raw_src: Path) -> None:
    """Sync upstream Kotlin & C++ files into build/upstream and apply mingwX64 patches."""
    if UPSTREAM_KT_DIR.exists():
        shutil.rmtree(UPSTREAM_KT_DIR)
    if UPSTREAM_CPP_DIR.exists():
        shutil.rmtree(UPSTREAM_CPP_DIR)

    for ss in ("commonMain", "nativeJsMain", "nativeMain"):
        src_kt = raw_src / ss / "kotlin"
        if src_kt.is_dir():
            shutil.copytree(src_kt, UPSTREAM_KT_DIR / ss)

    shutil.copytree(raw_src / "commonMain" / "cpp" / "common", UPSTREAM_CPP_DIR / "common")
    shutil.copytree(raw_src / "nativeJsMain" / "cpp", UPSTREAM_CPP_DIR / "nativeJs")

    # Patch 1: common.h — export flat extern "C" symbols from skiko-windows-x64.dll
    # Reference: bitsycore/skiko Route 1a (Apache-2.0)
    common_h = UPSTREAM_CPP_DIR / "nativeJs" / "common.h"
    text = common_h.read_text(encoding="utf-8")
    target_macro = '#define SKIKO_EXPORT extern "C"'
    patched_macro = (
        '#ifdef SKIKO_WINDOWS_DLL\n'
        '#define SKIKO_EXPORT extern "C" __declspec(dllexport)\n'
        '#else\n'
        '#define SKIKO_EXPORT extern "C"\n'
        '#endif'
    )
    if "SKIKO_WINDOWS_DLL" not in text:
        if target_macro not in text:
            raise RuntimeError("Could not find SKIKO_EXPORT macro in nativeJsMain/cpp/common.h")
        # Replace only the non-WASM fallback branch
        idx = text.rfind(target_macro)
        text = text[:idx] + patched_macro + text[idx + len(target_macro):]
        common_h.write_text(text, encoding="utf-8")

    # Patch 2: our own C++ — text that stays steady while its layer moves or scales (MochiMovingText.h)
    # and compiled GPU programs kept on disk (MochiShaderCache.h)
    shutil.copytree(OWN_CPP_DIR, UPSTREAM_CPP_DIR / "nativeJs", dirs_exist_ok=True)
    replace_in_cpp(
        UPSTREAM_CPP_DIR / "nativeJs" / "paragraph" / "Paragraph.cc",
        ('#include "common.h"\n', '#include "common.h"\n#include "MochiMovingText.h"\n'),
        ("    instance->paint(canvas, x, y);\n", "    MochiMovingText::Draw(instance, canvas, x, y);\n"),
    )
    replace_in_cpp(
        UPSTREAM_CPP_DIR / "nativeJs" / "DirectContext.cc",
        ('#include "common.h"\n', '#include "common.h"\n#include "MochiShaderCache.h"\n'),
        (
            "    return static_cast<KNativePointer>(GrDirectContexts::MakeGL().release());\n",
            "    GrContextOptions options;\n"
            "    options.fPersistentCache = MochiShaderCache::Get();\n"
            "    return static_cast<KNativePointer>(GrDirectContexts::MakeGL(options).release());\n",
        ),
    )

    # Patch 3: Resources.native.kt — ftell returns 32-bit long (Int) on Windows LLP64
    res_kt = UPSTREAM_KT_DIR / "nativeMain" / "org" / "jetbrains" / "skiko" / "Resources.native.kt"
    if res_kt.is_file():
        rtext = res_kt.read_text(encoding="utf-8")
        rtext = rtext.replace("if (size == 0L)", "if (size.toLong() == 0L)")
        res_kt.write_text(rtext, encoding="utf-8")

    # Generate org.jetbrains.skiko.Version
    ver_kt = UPSTREAM_KT_DIR / "commonMain" / "org" / "jetbrains" / "skiko" / "Version.kt"
    ver_kt.parent.mkdir(parents=True, exist_ok=True)
    ver_kt.write_text(
        f'package org.jetbrains.skiko\n\n'
        f'object Version {{\n'
        f'    val skiko = "{SKIKO_TAG.lstrip("v")}-mochi-mingw"\n'
        f'    val skia = "{SKIA_TAG}"\n'
        f'}}\n',
        encoding="utf-8",
    )


def single_child(parent: Path) -> Path:
    """The one version directory inside an SDK folder."""
    children = [child for child in parent.iterdir() if child.is_dir()]
    if len(children) != 1:
        raise RuntimeError(f"Expected one version in {parent}, found {[child.name for child in children]}")
    return children[0]


# Skia only uses ICU for line, word and grapheme breaking, bidi and normalization.
# Keep the break iterators (with their dictionaries), normalization data and the bundles
# that resource lookup needs; drop collation, time zones, display names, units and
# charset converters. This cuts icudtl.dat from about 10.5 MB to about 3.5 MB.
ICU_KEEP_TOP = {
    "root.res", "pool.res", "res_index.res", "supplementalData.res", "langInfo.res",
    "metadata.res", "keyTypeData.res", "icuver.res", "icustd.res",
}


def keep_icu_item(name: str) -> bool:
    if name.startswith("brkitr/"):
        return True
    if "/" in name:
        return False
    return name in ICU_KEEP_TOP or name.endswith((".nrm", ".icu"))


def trim_icu_data(source: Path, target: Path) -> None:
    """Rewrites an ICU common data file (header + sorted TOC + 16-byte aligned items) with fewer items."""
    import struct

    data = source.read_bytes()
    header_size = struct.unpack_from("<H", data, 0)[0]
    count = struct.unpack_from("<I", data, header_size)[0]
    entries = [struct.unpack_from("<II", data, header_size + 4 + 8 * i) for i in range(count)]
    names = [data[header_size + n: data.index(b"\0", header_size + n)] for n, _ in entries]
    starts = [header_size + d for _, d in entries] + [len(data)]
    kept = [
        (names[i], data[starts[i]:starts[i + 1]])
        for i in range(count)
        if keep_icu_item(names[i].decode("ascii").split("/", 1)[1])
    ]

    def align(n: int) -> int:
        return (n + 15) & ~15

    toc_names = 4 + 8 * len(kept)
    name_table = b"".join(name + b"\0" for name, _ in kept)
    first_item = align(header_size + toc_names + len(name_table)) - header_size
    out = bytearray(data[:header_size])
    out += struct.pack("<I", len(kept))
    name_offset, item_offset = toc_names, first_item
    for name, item in kept:
        out += struct.pack("<II", name_offset, item_offset)
        name_offset += len(name) + 1
        item_offset += align(len(item))
    out += name_table
    out += bytes(header_size + first_item - len(out))
    for _, item in kept:
        out += item + bytes(align(len(item)) - len(item))
    target.write_bytes(bytes(out))
    print(f"[skiko] icudtl.dat trimmed: {len(data) / 1e6:.1f} MB -> {len(out) / 1e6:.1f} MB ({len(kept)}/{count} items)")


def build_dll_and_import_lib(ndk_bin: Path, xwin_sdk: Path, skia_dir: Path) -> None:
    DIST_DIR.mkdir(parents=True, exist_ok=True)
    dll_path = DIST_DIR / "skiko-windows-x64.dll"
    imp_path = DIST_DIR / "libskiko-windows-x64.dll.a"
    icu_path = DIST_DIR / "icudtl.dat"

    skia_lib_dir = skia_dir / "out" / "Release-windows-x64"
    trim_icu_data(skia_lib_dir / "icudtl.dat", icu_path)

    marker = DIST_DIR / "skiko-windows-x64.fingerprint"
    current = marker.is_file() and marker.read_text(encoding="utf-8") == dll_fingerprint()
    if current and dll_path.is_file() and imp_path.is_file() and dll_path.stat().st_size > 1_000_000:
        print(f"[skiko] Reusing existing {dll_path.name} ({dll_path.stat().st_size / (1024*1024):.2f} MB)")
        return

    clang_cl = ndk_bin / "clang-cl.exe"
    lld_link = CACHE_DIR / "llvm-shim" / "lld-link.exe"
    llvm_readobj = ndk_bin / "llvm-readobj.exe"
    llvm_dlltool = ndk_bin / "llvm-dlltool.exe"

    include_dirs = [
        UPSTREAM_CPP_DIR / "common" / "include",
        UPSTREAM_CPP_DIR / "nativeJs",
        skia_dir,
        skia_dir / "include",
        skia_dir / "include" / "core",
        skia_dir / "include" / "gpu",
        skia_dir / "include" / "effects",
        skia_dir / "include" / "pathops",
        skia_dir / "include" / "utils",
        skia_dir / "include" / "codec",
        skia_dir / "include" / "svg",
        skia_dir / "modules" / "jsonreader",
        skia_dir / "modules" / "skottie" / "include",
        skia_dir / "modules" / "skparagraph" / "include",
        skia_dir / "modules" / "skshaper" / "include",
        skia_dir / "modules" / "skunicode" / "include",
        skia_dir / "modules" / "sksg" / "include",
        skia_dir / "modules" / "svg" / "include",
        skia_dir / "third_party" / "externals" / "harfbuzz" / "src",
        skia_dir / "third_party" / "icu",
        skia_dir / "third_party" / "externals" / "icu" / "source" / "common",
    ]
    crt = single_child(xwin_sdk / "VC" / "Tools" / "MSVC")
    kit_include = single_child(xwin_sdk / "Windows Kits" / "10" / "Include")
    kit_lib = single_child(xwin_sdk / "Windows Kits" / "10" / "Lib")
    sys_include_dirs = [
        crt / "include",
        *(kit_include / name for name in ("ucrt", "shared", "um", "winrt")),
    ]

    defines = [
        "-DNDEBUG",
        "-DSKIKO_WINDOWS_DLL",
        "-DSK_BUILD_FOR_WIN",
        "-D_CRT_SECURE_NO_WARNINGS",
        "-D_HAS_EXCEPTIONS=0",
        "-DWIN32_LEAN_AND_MEAN",
        "-DNOMINMAX",
        "-DSK_ALLOW_STATIC_GLOBAL_INITIALIZERS=1",
        "-DSK_FORCE_DISTANCE_FIELD_TEXT=0",
        "-DSK_GAMMA_APPLY_TO_A8",
        "-DSK_GAMMA_SRGB",
        "-DSK_SCALAR_TO_FLOAT_EXCLUDED",
        "-DSK_SUPPORT_GPU=1",
        "-DSK_GANESH",
        "-DSK_GL",
        "-DSK_DIRECT3D",
        "-DSK_ANGLE",
        "-DSK_SHAPER_HARFBUZZ_AVAILABLE",
        "-DSK_UNICODE_AVAILABLE",
        "-DSK_SHAPER_UNICODE_AVAILABLE",
        "-DSK_SUPPORT_OPENCL=0",
        "-DSK_USING_THIRD_PARTY_ICU",
        "-DU_DISABLE_RENAMING=0",
        "-DU_DISABLE_VERSION_SUFFIX=1",
        "-DU_HAVE_LIB_SUFFIX=1",
        "-DU_LIB_SUFFIX_C_NAME=_skiko",
    ]

    sources = sorted(
        list((UPSTREAM_CPP_DIR / "common").rglob("*.cc"))
        + list((UPSTREAM_CPP_DIR / "common").rglob("*.cpp"))
        + list((UPSTREAM_CPP_DIR / "nativeJs").rglob("*.cc"))
        + list((UPSTREAM_CPP_DIR / "nativeJs").rglob("*.cpp"))
    )

    obj_dir = SKIKO_BUILD_DIR / "objs"
    obj_dir.mkdir(parents=True, exist_ok=True)

    tool_env = os.environ.copy()
    tool_env["PATH"] = f"{ndk_bin}{os.pathsep}{tool_env.get('PATH', '')}"

    common_flags = [
        "--target=x86_64-pc-windows-msvc",
        "/nologo",
        "/c",
        "/O2",
        "/MT",
        "/std:c++20",
        "/EHsc-",
        "-Wno-unused-command-line-argument",
        "-Wno-deprecated-declarations",
    ]
    for inc in sys_include_dirs:
        common_flags.extend(["/imsvc", str(inc)])
    for inc in include_dirs:
        common_flags.append(f"/I{inc}")
    common_flags.extend(defines)

    obj_files: list[Path] = []

    def compile_one(idx_src: tuple[int, Path]) -> Path:
        idx, src = idx_src
        out_obj = obj_dir / f"{idx:03d}_{src.stem}.obj"
        if out_obj.is_file() and out_obj.stat().st_size > 0:
            return out_obj
        cmd = [str(clang_cl), *common_flags, str(src), f"/Fo{out_obj}"]
        res = subprocess.run(cmd, capture_output=True, text=True, env=tool_env)
        if res.returncode != 0:
            raise RuntimeError(f"Failed compiling {src}:\n{res.stdout}\n{res.stderr}")
        return out_obj

    print(f"[skiko] Compiling {len(sources)} C++ bridge files with clang-cl...")
    with concurrent.futures.ThreadPoolExecutor(max_workers=min(8, os.cpu_count() or 4)) as pool:
        for obj in pool.map(compile_one, enumerate(sources)):
            obj_files.append(obj)

    skia_wanted_libs = [
        "skia",
        "skia_ganesh_ext",
        "svg",
        "skparagraph",
        "skshaper",
        "skunicode_core",
        "skunicode_icu",
        "icu",
        "harfbuzz",
        "skresources",
        "png",
        "jpeg",
        "webp",
        "webp_sse41",
        "zlib",
        "expat",
        "skottie",
        "sksg",
        "jsonreader",
        "d3d12allocator",
        "wuffs",
        "piex",
        "dng_sdk",
    ]
    skia_libs: list[str] = []
    for name in skia_wanted_libs:
        p = skia_lib_dir / f"{name}.lib"
        if p.is_file():
            skia_libs.append(str(p))

    lib_paths = [
        crt / "lib" / "x64",
        kit_lib / "ucrt" / "x64",
        kit_lib / "um" / "x64",
    ]
    sys_libs = [
        "Advapi32.lib",
        "gdi32.lib",
        "Dwmapi.lib",
        "ole32.lib",
        "Propsys.lib",
        "shcore.lib",
        "Shlwapi.lib",
        "user32.lib",
        "opengl32.lib",
        "d3d12.lib",
        "d3dcompiler.lib",
        "dxgi.lib",
        "dwrite.lib",
        "usp10.lib",
        "fontsub.lib",
    ]

    rsp_path = SKIKO_BUILD_DIR / "link.rsp"
    link_args = [
        "/NOLOGO",
        "/DLL",
        "/OPT:REF",
        "/OPT:ICF",
        "/ignore:4217",
        f"/OUT:{dll_path}",
        "/EXPORT:uloc_getDefault_skiko",
        "/EXPORT:uloc_toLanguageTag_skiko",
    ]
    for lp in lib_paths:
        if lp.is_dir():
            link_args.append(f"/LIBPATH:{lp}")
    link_args.extend(str(o) for o in obj_files)
    link_args.extend(skia_libs)
    link_args.extend(sys_libs)

    rsp_lines = [f'"{a}"' if " " in a else a for a in link_args]
    rsp_path.write_text("\n".join(rsp_lines), encoding="utf-8")

    print(f"[skiko] Linking {dll_path.name} with lld-link...")
    link_res = subprocess.run([str(lld_link), f"@{rsp_path}"], capture_output=True, text=True, env=tool_env)
    if link_res.returncode != 0:
        raise RuntimeError(f"lld-link failed:\n{link_res.stdout}\n{link_res.stderr}")

    # Clean temporary object files immediately to save disk space
    shutil.rmtree(obj_dir, ignore_errors=True)

    print("[skiko] Extracting COFF export table via llvm-readobj...")
    ro_res = subprocess.run(
        [str(llvm_readobj), "--coff-exports", str(dll_path)],
        capture_output=True,
        text=True,
        check=True,
        env=tool_env,
    )
    exports: list[str] = []
    for line in ro_res.stdout.splitlines():
        m = re.match(r"^\s*Name:\s*(\S+)\s*$", line)
        if m and m.group(1):
            exports.append(m.group(1))
    if not exports:
        raise RuntimeError("No COFF exports found in skiko-windows-x64.dll")

    def_path = DIST_DIR / "skiko-windows-x64.def"
    def_path.write_text(
        f"LIBRARY {dll_path.name}\nEXPORTS\n" + "\n".join(sorted(set(exports))) + "\n",
        encoding="utf-8",
    )

    print(f"[skiko] Generating GNU import library ({len(exports)} symbols) via llvm-dlltool...")
    subprocess.run(
        [
            str(llvm_dlltool),
            "-m",
            "i386:x86-64",
            "-d",
            str(def_path),
            "-D",
            dll_path.name,
            "-l",
            str(imp_path),
        ],
        check=True,
    )

    # Remove intermediate .lib/.exp next to .dll
    for ext in (".lib", ".exp"):
        dll_path.with_suffix(ext).unlink(missing_ok=True)

    marker.write_text(dll_fingerprint(), encoding="utf-8")
    print(
        f"[skiko] Done: {dll_path.name} ({dll_path.stat().st_size / (1024*1024):.2f} MB), "
        f"{imp_path.name} ({imp_path.stat().st_size / 1024:.1f} KB), {len(exports)} exports."
    )
    check_disk_space("after skiko build")


def main() -> None:
    check_disk_space("start")
    ndk_bin = find_llvm_bin()
    xwin_sdk = ensure_xwin_sdk()
    skia_dir = ensure_skia()
    raw_skiko_src = ensure_skiko_sources()
    prepare_patched_skiko_tree(raw_skiko_src)
    build_dll_and_import_lib(ndk_bin, xwin_sdk, skia_dir)


if __name__ == "__main__":
    main()
