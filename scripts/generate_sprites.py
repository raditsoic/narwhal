#!/usr/bin/env python3
"""
Narwhal Pixel Sprite & Aseprite Generator
=========================================

Generates spec-compliant binary `.aseprite` files (Aseprite `.ase` binary format
with 128-byte header, sRGB color profile chunk 0x2007, palette chunk 0x2019,
named layer chunks 0x2004, and zlib-compressed RGBA cel chunks 0x2005), plus:
  - Lossless nearest-neighbor PNGs (1x, 4x, 8x, and 192px/512px Android launcher icons)
  - Crisp pixel SVGs (`shape-rendering="crispEdges"`, run-length merged `<rect>`s)
  - A multi-theme `preview-sheet.png` on Polar Night (#000000), Deep Sea (#0B1220),
    and Iceberg (#F3F6FA)

Zero third-party dependencies (pure Python 3 standard library).
"""

from __future__ import annotations

import os
import struct
import zlib
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, List, Sequence, Tuple

RGBA = Tuple[int, int, int, int]

# ---------------------------------------------------------------------------
# Color Palettes (from DESIGN.md)
# ---------------------------------------------------------------------------

def hex_rgba(h: str, a: int = 255) -> RGBA:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


THEMES = {
    "polar_night": {
        "name": "POLAR NIGHT",
        "bg": hex_rgba("#000000"),
        "surface": hex_rgba("#0D1117"),
        "divider": hex_rgba("#21262D"),
        "ink": hex_rgba("#F0F6FC"),
        "muted": hex_rgba("#8B949E"),
        "accent": hex_rgba("#5EEAD4"),
        "tusk": hex_rgba("#E2C799"),
    },
    "deep_sea": {
        "name": "DEEP SEA",
        "bg": hex_rgba("#0B1220"),
        "surface": hex_rgba("#131E32"),
        "divider": hex_rgba("#1F304D"),
        "ink": hex_rgba("#E6EDF5"),
        "muted": hex_rgba("#8B9EB7"),
        "accent": hex_rgba("#38BDF8"),
        "tusk": hex_rgba("#F5C77E"),
    },
    "iceberg": {
        "name": "ICEBERG",
        "bg": hex_rgba("#F3F6FA"),
        "surface": hex_rgba("#FFFFFF"),
        "divider": hex_rgba("#DCE4EE"),
        "ink": hex_rgba("#0F1B2D"),
        "muted": hex_rgba("#5C6F89"),
        "accent": hex_rgba("#0284C7"),
        "tusk": hex_rgba("#D97706"),
    },
}

# Shared palette embedded into every .aseprite file so the owner has all
# Narwhal DESIGN.md swatches immediately available in Aseprite.
ASEPRITE_PALETTE: List[RGBA] = [
    (0, 0, 0, 0),            # 0: Transparent
    hex_rgba("#000000"),     # 1: Polar Night BG (True Black)
    hex_rgba("#0D1117"),     # 2: Polar Night Surface / Eye Ink
    hex_rgba("#21262D"),     # 3: Polar Night Divider
    hex_rgba("#8B949E"),     # 4: Polar Night Muted
    hex_rgba("#F0F6FC"),     # 5: Polar Night Ink (Crisp White)
    hex_rgba("#5EEAD4"),     # 6: Aurora Teal (Primary Body / Accent)
    hex_rgba("#2DD4BF"),     # 7: Aurora Teal Mid-Shadow (Fin / Lower Body)
    hex_rgba("#14857A"),     # 8: Arctic Teal Deep Outline
    hex_rgba("#99F6E4"),     # 9: Aurora Teal Soft Highlight
    hex_rgba("#E2C799"),     # 10: Muted Tusk (Primary Tusk)
    hex_rgba("#F5E6C8"),     # 11: Tusk Spiral Highlight
    hex_rgba("#B09260"),     # 12: Tusk Spiral Groove
    hex_rgba("#0B1220"),     # 13: Deep Sea BG
    hex_rgba("#38BDF8"),     # 14: Deep Sea Glacier Cyan
    hex_rgba("#F5C77E"),     # 15: Deep Sea Ivory Tusk
    hex_rgba("#F3F6FA"),     # 16: Iceberg BG
    hex_rgba("#0F1B2D"),     # 17: Iceberg Ink Navy
    hex_rgba("#0284C7"),     # 18: Iceberg Fjord Blue
    hex_rgba("#D97706"),     # 19: Iceberg Warm Amber
]

# Character -> RGBA lookup for ASCII art sprite definitions
PALETTE_MAP: Dict[str, RGBA] = {
    ".": (0, 0, 0, 0),          # Transparent
    "O": hex_rgba("#14857A"),   # Deep Arctic Teal outline
    "T": hex_rgba("#5EEAD4"),   # Aurora Teal primary body
    "M": hex_rgba("#2DD4BF"),   # Mid Teal shadow / flipper
    "H": hex_rgba("#99F6E4"),   # Soft Teal dorsal highlight
    "W": hex_rgba("#F0F6FC"),   # Crisp White belly / catchlight / cloud
    "E": hex_rgba("#0D1117"),   # Charcoal eye pupil
    "K": hex_rgba("#E2C799"),   # Muted Tusk base
    "L": hex_rgba("#F5E6C8"),   # Tusk spiral highlight
    "D": hex_rgba("#B09260"),   # Tusk spiral groove
    "G": hex_rgba("#8B949E"),   # Muted cloud shadow
    "S": hex_rgba("#21262D"),   # Subtle dark accent
}


# ---------------------------------------------------------------------------
# Sprite Definitions
# ---------------------------------------------------------------------------

@dataclass
class SpriteLayer:
    name: str
    grid: List[str]


@dataclass
class SpriteDef:
    name: str
    width: int
    height: int
    layers: List[SpriteLayer]
    is_mono_capable: bool = False


def parse_grid(grid: Sequence[str], width: int, height: int,
               cmap: Dict[str, RGBA] = PALETTE_MAP) -> List[List[RGBA]]:
    assert len(grid) == height, f"Expected {height} rows, got {len(grid)}"
    pixels: List[List[RGBA]] = []
    for y, row in enumerate(grid):
        assert len(row) == width, f"Row {y}: expected {width} cols, got {len(row)} ({row!r})"
        pixels.append([cmap[ch] for ch in row])
    return pixels


def alpha_over(dst: RGBA, src: RGBA) -> RGBA:
    sa = src[3] / 255.0
    if sa == 0.0:
        return dst
    if sa == 1.0 or dst[3] == 0:
        return src
    da = dst[3] / 255.0
    out_a = sa + da * (1.0 - sa)
    r = int(round((src[0] * sa + dst[0] * da * (1.0 - sa)) / out_a))
    g = int(round((src[1] * sa + dst[1] * da * (1.0 - sa)) / out_a))
    b = int(round((src[2] * sa + dst[2] * da * (1.0 - sa)) / out_a))
    return (r, g, b, int(round(out_a * 255)))


def composite_sprite(sprite: SpriteDef, cmap: Dict[str, RGBA] = PALETTE_MAP) -> List[List[RGBA]]:
    canvas: List[List[RGBA]] = [
        [(0, 0, 0, 0) for _ in range(sprite.width)] for _ in range(sprite.height)
    ]
    for layer in sprite.layers:
        lp = parse_grid(layer.grid, sprite.width, sprite.height, cmap)
        for y in range(sprite.height):
            for x in range(sprite.width):
                if lp[y][x][3] > 0:
                    canvas[y][x] = alpha_over(canvas[y][x], lp[y][x])
    return canvas


def to_monochrome(pixels: List[List[RGBA]], color: RGBA) -> List[List[RGBA]]:
    return [
        [color if px[3] > 0 else (0, 0, 0, 0) for px in row]
        for row in pixels
    ]


# ---------------------------------------------------------------------------
# 1. Narwhal Logo (32x32) - Split into Body, Tusk, and Details layers
# ---------------------------------------------------------------------------
# Legend:
#   . transparent | O deep teal outline | T aurora teal | H light teal highlight
#   M mid teal shadow/fin | W crisp white belly/eye highlight | E charcoal eye
#   K muted tusk | L light tusk spiral | D dark tusk groove

NARWHAL_LOGO_BODY = [
    "................................",  # 00
    "................................",  # 01
    "................................",  # 02
    "................................",  # 03
    "................................",  # 04
    "................................",  # 05
    "................................",  # 06
    "................................",  # 07
    "................................",  # 08
    "................................",  # 09
    "................................",  # 10
    ".....OOO........................",  # 11
    "....OTTO...OOOOOOOOO............",  # 12
    ".OO.OTTTO.OOHHHTTTTTOO..........",  # 13
    "OTTOOTTO.OOHHTTTTTTTTTO.........",  # 14
    ".OTTTTTO.OTTTTTTTTTTTTTO........",  # 15
    "..OTTTTOOTTTTTTTTTTTTTTTO.......",  # 16
    "...OOTTTTTTTTTTTTTTTTTTTTO......",  # 17
    "....OTTTTTTTTTTTTTTTTTTTTO......",  # 18
    ".....OOTTTTTTTTMMMMMTTTTTO......",  # 19
    ".......OOTTTMMWWWWWWWWMMO.......",  # 20
    ".........OOMMWWWWWWWWWWOO.......",  # 21
    "...........OMMMOOOOOOOO.........",  # 22
    "..........OMMO..................",  # 23
    "...........OO...................",  # 24
    "................................",  # 25
    "................................",  # 26
    "................................",  # 27
    "................................",  # 28
    "................................",  # 29
    "................................",  # 30
    "................................",  # 31
]

NARWHAL_LOGO_TUSK = [
    "................................",  # 00
    "................................",  # 01
    "................................",  # 02
    "................................",  # 03
    "................................",  # 04
    "................................",  # 05
    "................................",  # 06
    "................................",  # 07
    "................................",  # 08
    "................................",  # 09
    "................................",  # 10
    "................................",  # 11
    "...............................L",  # 12
    "............................LKD.",  # 13
    ".........................LKDK...",  # 14
    ".......................LKDK.....",  # 15
    "......................KDK.......",  # 16
    "................................",  # 17
    "................................",  # 18
    "................................",  # 19
    "................................",  # 20
    "................................",  # 21
    "................................",  # 22
    "................................",  # 23
    "................................",  # 24
    "................................",  # 25
    "................................",  # 26
    "................................",  # 27
    "................................",  # 28
    "................................",  # 29
    "................................",  # 30
    "................................",  # 31
]

NARWHAL_LOGO_DETAILS = [
    "................................",  # 00
    "................................",  # 01
    "................................",  # 02
    "................................",  # 03
    "................................",  # 04
    "................................",  # 05
    "................................",  # 06
    "................................",  # 07
    "................................",  # 08
    "................................",  # 09
    "................................",  # 10
    "................................",  # 11
    "................................",  # 12
    "................................",  # 13
    "..............W..H..............",  # 14
    "............H...................",  # 15
    "................................",  # 16
    "..................WE............",  # 17
    "..................EE............",  # 18
    "......................OO........",  # 19
    "................................",  # 20
    "................................",  # 21
    "................................",  # 22
    "................................",  # 23
    "................................",  # 24
    "................................",  # 25
    "................................",  # 26
    "................................",  # 27
    "................................",  # 28
    "................................",  # 29
    "................................",  # 30
    "................................",  # 31
]

# ---------------------------------------------------------------------------
# 2. Narwhal Mark (16x16) - Compact Header Mascot
# ---------------------------------------------------------------------------

NARWHAL_MARK_BODY = [
    "................",  # 00
    "................",  # 01
    "................",  # 02
    "................",  # 03
    "................",  # 04
    "..O...OOOOO.....",  # 05
    "O.TO.OTTTTTO....",  # 06
    "OTTOOTTTTTTTO...",  # 07
    ".OTTTTTTTTTTTO..",  # 08
    "..OOTTTTTTTTTO..",  # 09
    "....OTMWWWWWTO..",  # 10
    ".....OOMOOOOO...",  # 11
    "......OO........",  # 12
    "................",  # 13
    "................",  # 14
    "................",  # 15
]

NARWHAL_MARK_TUSK = [
    "................",  # 00
    "................",  # 01
    "................",  # 02
    "................",  # 03
    "................",  # 04
    "...............L",  # 05
    ".............LKD",  # 06
    "...........LKD..",  # 07
    "..........KD....",  # 08
    "................",  # 09
    "................",  # 10
    "................",  # 11
    "................",  # 12
    "................",  # 13
    "................",  # 14
    "................",  # 15
]

NARWHAL_MARK_DETAILS = [
    "................",  # 00
    "................",  # 01
    "................",  # 02
    "................",  # 03
    "................",  # 04
    "................",  # 05
    "................",  # 06
    "................",  # 07
    "........WE......",  # 08
    ".........E......",  # 09
    "................",  # 10
    "................",  # 11
    "................",  # 12
    "................",  # 13
    "................",  # 14
    "................",  # 15
]

# ---------------------------------------------------------------------------
# 3. 4A Bottom Tab Icons (16x16)
# ---------------------------------------------------------------------------

# tab-today: Arctic horizon + rising polar sun
TAB_TODAY_GRID = [
    "................",  # 00
    "................",  # 01
    ".......KK.......",  # 02
    ".......KK.......",  # 03
    "...K........K...",  # 04
    "....K......K....",  # 05
    "......KKKK......",  # 06
    ".....K....K.....",  # 07
    "..K..K....K..K..",  # 08
    ".....K....K.....",  # 09
    "................",  # 10
    ".TTTTTTTTTTTTTT.",  # 11
    "................",  # 12
    "....TTTTTTTT....",  # 13
    "................",  # 14
    "................",  # 15
]

# tab-read: Minimal open book / page with crisp text lines
TAB_READ_GRID = [
    "................",  # 00
    "................",  # 01
    "................",  # 02
    "..TTTTT..TTTTT..",  # 03
    ".T.....TT.....T.",  # 04
    ".T.KKK.TT.KKK.T.",  # 05
    ".T.....TT.....T.",  # 06
    ".T.WWW.TT.WWW.T.",  # 07
    ".T.....TT.....T.",  # 08
    ".T.WW..TT.WW..T.",  # 09
    ".T.....TT.....T.",  # 10
    ".T.....TT.....T.",  # 11
    "..TTTTT..TTTTT..",  # 12
    ".......TT.......",  # 13
    "................",  # 14
    "................",  # 15
]

# tab-spend: Minimal serrated receipt with line items & amount dots
TAB_SPEND_GRID = [
    "................",  # 00
    "..TTTTTTTTTTT...",  # 01
    "..T.........T...",  # 02
    "..T.KKKKKKK.T...",  # 03
    "..T.........T...",  # 04
    "..T.WWWW..K.T...",  # 05
    "..T.........T...",  # 06
    "..T.WWWWW.K.T...",  # 07
    "..T.........T...",  # 08
    "..T.WWW...K.T...",  # 09
    "..T.........T...",  # 10
    "..T.TTTTTTT.T...",  # 11
    "..T.........T...",  # 12
    "..T.T.T.T.T.T...",  # 13
    "...T.T.T.T.T....",  # 14
    "................",  # 15
]

# tab-custom: Minimal 2x2 module grid with tusk-accented + slot
TAB_CUSTOM_GRID = [
    "................",  # 00
    "................",  # 01
    "..TTTTT..TTTTT..",  # 02
    "..T...T..T...T..",  # 03
    "..T...T..T...T..",  # 04
    "..T...T..T...T..",  # 05
    "..TTTTT..TTTTT..",  # 06
    "................",  # 07
    "................",  # 08
    "..TTTTT....K....",  # 09
    "..T...T....K....",  # 10
    "..T...T..KKKKK..",  # 11
    "..T...T....K....",  # 12
    "..TTTTT....K....",  # 13
    "................",  # 14
    "................",  # 15
]

# ---------------------------------------------------------------------------
# 4. Bonus Status Sprite (16x16): weather-rain
# ---------------------------------------------------------------------------

WEATHER_RAIN_GRID = [
    "................",  # 00
    "................",  # 01
    "......GGGG......",  # 02
    ".....GWWWWG.....",  # 03
    "...GGW....WG....",  # 04
    "..GWW.......GG..",  # 05
    ".GW..........WG.",  # 06
    ".G.GGGGGGGGGG.G.",  # 07
    "..GGGGGGGGGGGG..",  # 08
    "................",  # 09
    "....T...T...T...",  # 10
    "...T...T...T....",  # 11
    "................",  # 12
    "..T...T...T.....",  # 13
    ".T...T...T......",  # 14
    "................",  # 15
]


SPRITES: List[SpriteDef] = [
    SpriteDef(
        name="narwhal-logo",
        width=32,
        height=32,
        layers=[
            SpriteLayer("Body", NARWHAL_LOGO_BODY),
            SpriteLayer("Tusk", NARWHAL_LOGO_TUSK),
            SpriteLayer("Details", NARWHAL_LOGO_DETAILS),
        ],
    ),
    SpriteDef(
        name="narwhal-mark",
        width=16,
        height=16,
        layers=[
            SpriteLayer("Body", NARWHAL_MARK_BODY),
            SpriteLayer("Tusk", NARWHAL_MARK_TUSK),
            SpriteLayer("Details", NARWHAL_MARK_DETAILS),
        ],
    ),
    SpriteDef(
        name="tab-today",
        width=16,
        height=16,
        layers=[SpriteLayer("Icon", TAB_TODAY_GRID)],
        is_mono_capable=True,
    ),
    SpriteDef(
        name="tab-read",
        width=16,
        height=16,
        layers=[SpriteLayer("Icon", TAB_READ_GRID)],
        is_mono_capable=True,
    ),
    SpriteDef(
        name="tab-spend",
        width=16,
        height=16,
        layers=[SpriteLayer("Icon", TAB_SPEND_GRID)],
        is_mono_capable=True,
    ),
    SpriteDef(
        name="tab-custom",
        width=16,
        height=16,
        layers=[SpriteLayer("Icon", TAB_CUSTOM_GRID)],
        is_mono_capable=True,
    ),
    SpriteDef(
        name="weather-rain",
        width=16,
        height=16,
        layers=[SpriteLayer("Weather", WEATHER_RAIN_GRID)],
    ),
]


# ---------------------------------------------------------------------------
# Spec-Compliant Binary `.aseprite` Writer & Validator
# ---------------------------------------------------------------------------

def _ase_string(text: str) -> bytes:
    raw = text.encode("utf-8")
    return struct.pack("<H", len(raw)) + raw


def _ase_chunk(chunk_type: int, payload: bytes) -> bytes:
    return struct.pack("<IH", 6 + len(payload), chunk_type) + payload


def build_aseprite_bytes(sprite: SpriteDef, palette: Sequence[RGBA] = ASEPRITE_PALETTE) -> bytes:
    chunks: List[bytes] = []

    # 1. Color Profile Chunk (0x2007): sRGB (type=1, flags=0, fixed_gamma=0, reserved=8B)
    color_profile_payload = struct.pack("<HHI8s", 1, 0, 0, b"\x00" * 8)
    chunks.append(_ase_chunk(0x2007, color_profile_payload))

    # 2. Palette Chunk (0x2019)
    n_colors = len(palette)
    pal_parts = [struct.pack("<III8s", n_colors, 0, n_colors - 1, b"\x00" * 8)]
    for r, g, b, a in palette:
        pal_parts.append(struct.pack("<HBBBB", 0, r, g, b, a))
    chunks.append(_ase_chunk(0x2019, b"".join(pal_parts)))

    # 3. Layer Chunks (0x2004) + Cel Chunks (0x2005)
    for idx, layer in enumerate(sprite.layers):
        # Layer flags: 1 (visible) | 2 (editable) = 3
        layer_payload = (
            struct.pack("<HHHHHHB3s", 3, 0, 0, 0, 0, 0, 255, b"\x00\x00\x00")
            + _ase_string(layer.name)
        )
        chunks.append(_ase_chunk(0x2004, layer_payload))

        # Cel chunk: type=2 (Compressed Image), RGBA 32bpp
        pixels = parse_grid(layer.grid, sprite.width, sprite.height)
        raw_rgba = bytearray()
        for row in pixels:
            for r, g, b, a in row:
                raw_rgba.extend((r, g, b, a))
        compressed = zlib.compress(bytes(raw_rgba), level=9)
        cel_payload = (
            struct.pack("<HhhBHh5sHH", idx, 0, 0, 255, 2, 0, b"\x00" * 5, sprite.width, sprite.height)
            + compressed
        )
        chunks.append(_ase_chunk(0x2005, cel_payload))

    # Frame Header (16 bytes)
    chunks_blob = b"".join(chunks)
    frame_size = 16 + len(chunks_blob)
    num_chunks = len(chunks)
    frame_header = struct.pack(
        "<IHHH2sI",
        frame_size,
        0xF1FA,
        num_chunks if num_chunks < 0xFFFF else 0xFFFF,
        100,
        b"\x00\x00",
        num_chunks,
    )
    frame_blob = frame_header + chunks_blob

    # File Header (128 bytes)
    total_size = 128 + len(frame_blob)
    header = struct.pack(
        "<IHHHHHIHII B3s H BB hh HH 84s".replace(" ", ""),
        total_size,
        0xA5E0,           # magic number
        1,                # frames
        sprite.width,
        sprite.height,
        32,               # 32 bpp RGBA
        1,                # flags: layer opacity valid
        100,              # speed (deprecated)
        0,                # reserved
        0,                # reserved
        0,                # transparent color index
        b"\x00\x00\x00",  # ignore
        n_colors,         # palette color count
        1,                # pixel width
        1,                # pixel height
        0,                # grid X
        0,                # grid Y
        16,               # grid width
        16,               # grid height
        b"\x00" * 84,     # future
    )
    assert len(header) == 128, f"Header must be 128 bytes, got {len(header)}"
    return header + frame_blob


def validate_aseprite_file(path: Path, expected_w: int, expected_h: int, expected_layers: int) -> None:
    data = path.read_bytes()
    assert len(data) >= 128 + 16, f"{path.name}: file too short ({len(data)} bytes)"

    (
        file_size, magic, frames, width, height, bpp, flags,
        _speed, _r1, _r2, _trans, _ign, n_colors, pw, ph, gx, gy, gw, gh
    ) = struct.unpack_from("<IHHHHHIHIIB3sHBBhhHH", data, 0)

    assert file_size == len(data), f"{path.name}: header size {file_size} != actual {len(data)}"
    assert magic == 0xA5E0, f"{path.name}: bad file magic 0x{magic:04X}"
    assert frames == 1, f"{path.name}: expected 1 frame, got {frames}"
    assert (width, height) == (expected_w, expected_h), f"{path.name}: dims {(width, height)}"
    assert bpp == 32, f"{path.name}: expected 32bpp, got {bpp}"
    assert n_colors == len(ASEPRITE_PALETTE), f"{path.name}: palette count mismatch"

    # Frame 0 header
    offset = 128
    frame_bytes, frame_magic, old_chunks, _dur, _res, new_chunks = struct.unpack_from("<IHHH2sI", data, offset)
    assert frame_magic == 0xF1FA, f"{path.name}: bad frame magic 0x{frame_magic:04X}"
    assert offset + frame_bytes == len(data), f"{path.name}: frame size mismatch"
    n_chunks = new_chunks if new_chunks else old_chunks
    offset += 16

    layers_found = 0
    cels_found = 0
    palette_found = False

    for _ in range(n_chunks):
        chunk_size, chunk_type = struct.unpack_from("<IH", data, offset)
        payload = data[offset + 6 : offset + chunk_size]
        offset += chunk_size

        if chunk_type == 0x2019:
            pal_size, first_idx, last_idx = struct.unpack_from("<III", payload, 0)
            assert pal_size == len(ASEPRITE_PALETTE)
            assert first_idx == 0 and last_idx == pal_size - 1
            palette_found = True
        elif chunk_type == 0x2004:
            layers_found += 1
        elif chunk_type == 0x2005:
            layer_idx, cx, cy, op, cel_type, z_idx = struct.unpack_from("<HhhBHh", payload, 0)
            assert cel_type == 2, f"{path.name}: expected compressed cel (2), got {cel_type}"
            cw, ch = struct.unpack_from("<HH", payload, 16)
            assert (cw, ch) == (expected_w, expected_h)
            raw = zlib.decompress(payload[20:])
            assert len(raw) == cw * ch * 4, f"{path.name}: cel raw len {len(raw)} != {cw * ch * 4}"
            cels_found += 1

    assert palette_found, f"{path.name}: missing palette chunk"
    assert layers_found == expected_layers, f"{path.name}: expected {expected_layers} layers, got {layers_found}"
    assert cels_found == expected_layers, f"{path.name}: expected {expected_layers} cels, got {cels_found}"
    assert offset == len(data), f"{path.name}: trailing bytes after chunks"


# ---------------------------------------------------------------------------
# Pure-Python Lossless RGBA PNG Writer & Nearest-Neighbor Scaler
# ---------------------------------------------------------------------------

def _png_chunk(tag: bytes, data: bytes) -> bytes:
    return (
        struct.pack(">I", len(data))
        + tag
        + data
        + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    )


def write_png(path: Path, pixels: List[List[RGBA]]) -> None:
    height = len(pixels)
    width = len(pixels[0])
    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)  # 8-bit RGBA

    raw = bytearray()
    for row in pixels:
        raw.append(0)  # filter type 0 (None)
        for r, g, b, a in row:
            raw.extend((r, g, b, a))

    idat = zlib.compress(bytes(raw), level=9)
    png_bytes = (
        b"\x89PNG\r\n\x1a\n"
        + _png_chunk(b"IHDR", ihdr)
        + _png_chunk(b"IDAT", idat)
        + _png_chunk(b"IEND", b"")
    )
    path.write_bytes(png_bytes)


def scale_nearest(pixels: List[List[RGBA]], factor: int) -> List[List[RGBA]]:
    if factor == 1:
        return [list(row) for row in pixels]
    out: List[List[RGBA]] = []
    for row in pixels:
        scaled_row: List[RGBA] = []
        for px in row:
            scaled_row.extend([px] * factor)
        for _ in range(factor):
            out.append(list(scaled_row))
    return out


def make_canvas(width: int, height: int, fill: RGBA) -> List[List[RGBA]]:
    return [[fill for _ in range(width)] for _ in range(height)]


def blit(dst: List[List[RGBA]], src: List[List[RGBA]], ox: int, oy: int) -> None:
    dh = len(dst)
    dw = len(dst[0])
    for y, row in enumerate(src):
        dy = oy + y
        if 0 <= dy < dh:
            for x, px in enumerate(row):
                dx = ox + x
                if 0 <= dx < dw and px[3] > 0:
                    dst[dy][dx] = alpha_over(dst[dy][dx], px)


def draw_rect_border(canvas: List[List[RGBA]], x: int, y: int, w: int, h: int, color: RGBA, thickness: int = 1) -> None:
    for t in range(thickness):
        for i in range(x + t, x + w - t):
            canvas[y + t][i] = color
            canvas[y + h - 1 - t][i] = color
        for j in range(y + t, y + h - t):
            canvas[j][x + t] = color
            canvas[j][x + w - 1 - t] = color


def build_launcher_icon(logo_pixels: List[List[RGBA]], size: int) -> List[List[RGBA]]:
    """
    Build a crisp Android launcher icon (192x192 or 512x512) on Polar Night
    dark ground (#000000 outer with #0D1117 inner tile & subtle #21262D hairline).
    """
    bg = THEMES["polar_night"]["bg"]
    surface = THEMES["polar_night"]["surface"]
    divider = THEMES["polar_night"]["divider"]

    canvas = make_canvas(size, size, bg)
    pad = size // 16
    tile = size - 2 * pad
    # Fill charcoal inner square with subtle 1-unit pixel border
    for y in range(pad, pad + tile):
        for x in range(pad, pad + tile):
            canvas[y][x] = surface
    border_w = max(2, size // 128)
    draw_rect_border(canvas, pad, pad, tile, tile, divider, thickness=border_w)

    # Scale 32x32 narwhal mascot cleanly with integer nearest-neighbor factor
    # 512 -> 12x (384px centered), 192 -> 5x (160px centered)
    scale = 12 if size == 512 else max(1, (tile - pad) // 32)
    scaled = scale_nearest(logo_pixels, scale)
    sw, sh = len(scaled[0]), len(scaled)
    ox = (size - sw) // 2
    oy = (size - sh) // 2
    blit(canvas, scaled, ox, oy)
    return canvas


# ---------------------------------------------------------------------------
# Crisp Pixel SVG Exporter (shape-rendering="crispEdges", horizontal RLE)
# ---------------------------------------------------------------------------

def write_crisp_svg(path: Path, pixels: List[List[RGBA]]) -> None:
    h = len(pixels)
    w = len(pixels[0])
    rects: List[str] = []
    for y, row in enumerate(pixels):
        x = 0
        while x < w:
            px = row[x]
            if px[3] == 0:
                x += 1
                continue
            run = 1
            while x + run < w and row[x + run] == px:
                run += 1
            color = f"#{px[0]:02X}{px[1]:02X}{px[2]:02X}"
            if px[3] < 255:
                opacity = f' fill-opacity="{px[3] / 255:.3f}"'
            else:
                opacity = ""
            rects.append(f'  <rect x="{x}" y="{y}" width="{run}" height="1" fill="{color}"{opacity}/>')
            x += run

    svg = (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" '
        f'width="{w}" height="{h}" shape-rendering="crispEdges">\n'
        + "\n".join(rects)
        + "\n</svg>\n"
    )
    path.write_text(svg, encoding="utf-8")


# ---------------------------------------------------------------------------
# Tiny 5x7 Pixel Bitmap Font (for preview-sheet.png labels)
# ---------------------------------------------------------------------------

FONT_5X7: Dict[str, List[str]] = {
    "A": [".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "B": ["####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."],
    "C": [".####", "#....", "#....", "#....", "#....", "#....", ".####"],
    "D": ["####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."],
    "E": ["#####", "#....", "#....", "####.", "#....", "#....", "#####"],
    "F": ["#####", "#....", "#....", "####.", "#....", "#....", "#...."],
    "G": [".####", "#....", "#....", "#..##", "#...#", "#...#", ".###."],
    "H": ["#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "I": [".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###."],
    "J": ["..###", "...#.", "...#.", "...#.", "#..#.", "#..#.", ".##.."],
    "K": ["#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"],
    "L": ["#....", "#....", "#....", "#....", "#....", "#....", "#####"],
    "M": ["#...#", "##.##", "#.#.#", "#...#", "#...#", "#...#", "#...#"],
    "N": ["#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"],
    "O": [".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "P": ["####.", "#...#", "#...#", "####.", "#....", "#....", "#...."],
    "Q": [".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#"],
    "R": ["####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"],
    "S": [".####", "#....", "#....", ".###.", "....#", "....#", "####."],
    "T": ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."],
    "U": ["#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "V": ["#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."],
    "W": ["#...#", "#...#", "#...#", "#...#", "#.#.#", "##.##", "#...#"],
    "X": ["#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#"],
    "Y": ["#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#.."],
    "Z": ["#####", "....#", "...#.", "..#..", ".#...", "#....", "#####"],
    "0": [".###.", "#..##", "#.#.#", "#.#.#", "##..#", "#...#", ".###."],
    "1": ["..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."],
    "2": [".###.", "#...#", "....#", "..##.", ".#...", "#....", "#####"],
    "3": ["####.", "....#", "....#", ".###.", "....#", "....#", "####."],
    "4": ["#...#", "#...#", "#...#", "#####", "....#", "....#", "....#"],
    "5": ["#####", "#....", "####.", "....#", "....#", "#...#", ".###."],
    "6": [".###.", "#....", "####.", "#...#", "#...#", "#...#", ".###."],
    "7": ["#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."],
    "8": [".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."],
    "9": [".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##.."],
    "-": [".....", ".....", ".....", "#####", ".....", ".....", "....."],
    "_": [".....", ".....", ".....", ".....", ".....", ".....", "#####"],
    "(": ["..#..", ".#...", "#....", "#....", "#....", ".#...", "..#.."],
    ")": ["..#..", "...#.", "....#", "....#", "....#", "...#.", "..#.."],
    "#": [".#.#.", "#####", ".#.#.", ".#.#.", "#####", ".#.#.", "....."],
    "/": ["....#", "...#.", "...#.", "..#..", ".#...", ".#...", "#...."],
    " ": [".....", ".....", ".....", ".....", ".....", ".....", "....."],
}


def draw_text(canvas: List[List[RGBA]], x: int, y: int, text: str, color: RGBA, scale: int = 2) -> None:
    cx = x
    for ch in text.upper():
        glyph = FONT_5X7.get(ch, FONT_5X7[" "])
        for gy, row in enumerate(glyph):
            for gx, bit in enumerate(row):
                if bit == "#":
                    for sy in range(scale):
                        for sx in range(scale):
                            py = y + gy * scale + sy
                            px = cx + gx * scale + sx
                            if 0 <= py < len(canvas) and 0 <= px < len(canvas[0]):
                                canvas[py][px] = color
        cx += 6 * scale


# ---------------------------------------------------------------------------
# Preview Sheet Generator (8x zoom on Polar Night, Deep Sea, Iceberg)
# ---------------------------------------------------------------------------

def build_preview_sheet(rendered: Dict[str, List[List[RGBA]]]) -> List[List[RGBA]]:
    """
    Show all sprites at 8x zoom across three theme bands:
    Polar Night (#000000), Deep Sea (#0B1220), and Iceberg (#F3F6FA).
    """
    zoom = 8
    items = [
        ("NARWHAL-LOGO", "narwhal-logo"),
        ("MARK", "narwhal-mark"),
        ("TODAY", "tab-today"),
        ("READ", "tab-read"),
        ("SPEND", "tab-spend"),
        ("CUSTOM", "tab-custom"),
        ("RAIN", "weather-rain"),
    ]

    pad_x = 32
    gap_x = 28
    # Compute total width: 32*8 (256) + 6 * 16*8 (128) + gaps + padding
    slots_w = []
    for _label, key in items:
        w = len(rendered[key][0]) * zoom
        slots_w.append(w)

    sheet_w = pad_x * 2 + sum(slots_w) + gap_x * (len(items) - 1)
    band_h = 330  # header (40) + 256 sprite area + label (34)
    sheet_h = band_h * 3
    canvas = make_canvas(sheet_w, sheet_h, THEMES["polar_night"]["bg"])

    theme_order = ["polar_night", "deep_sea", "iceberg"]
    for bi, tkey in enumerate(theme_order):
        theme = THEMES[tkey]
        by = bi * band_h
        # Fill band background
        for y in range(by, by + band_h):
            for x in range(sheet_w):
                canvas[y][x] = theme["bg"]

        # Top divider line between bands
        if bi > 0:
            for x in range(sheet_w):
                canvas[by][x] = theme["divider"]
                canvas[by + 1][x] = theme["divider"]

        # Theme title
        hex_str = "#{:02X}{:02X}{:02X}".format(*theme["bg"][:3])
        draw_text(canvas, pad_x, by + 16, f"{theme['name']}  ({hex_str})  8X", theme["ink"], scale=2)

        # Draw each sprite at 8x centered vertically in the 256px sprite area
        cx = pad_x
        sprite_area_y = by + 44
        sprite_area_h = 256
        for (label, key), sw in zip(items, slots_w):
            pix = rendered[key]
            # On Iceberg light theme, tint mono-style crisp white details so preview shows
            # true visibility; keep narwhal-logo & narwhal-mark exact as exported!
            scaled = scale_nearest(pix, zoom)
            sh = len(scaled)
            oy = sprite_area_y + (sprite_area_h - sh) // 2
            # Subtle surface frame behind each sprite cell
            frame_pad = 8
            fx = cx - frame_pad
            fy = oy - frame_pad
            fw = sw + frame_pad * 2
            fh = sh + frame_pad * 2
            for y in range(max(by + 36, fy), min(by + band_h - 28, fy + fh)):
                for x in range(max(0, fx), min(sheet_w, fx + fw)):
                    canvas[y][x] = theme["surface"]
            draw_rect_border(
                canvas,
                max(0, fx),
                max(by + 36, fy),
                min(fw, sheet_w - max(0, fx)),
                min(fh, by + band_h - 28 - max(by + 36, fy)),
                theme["divider"],
                thickness=1,
            )

            blit(canvas, scaled, cx, oy)

            # Label centered beneath slot
            lw = len(label) * 6 * 2 - 2
            lx = cx + max(0, (sw - lw) // 2)
            draw_text(canvas, lx, by + band_h - 24, label, theme["muted"], scale=2)

            cx += sw + gap_x

    return canvas


# ---------------------------------------------------------------------------
# Main Export Pipeline
# ---------------------------------------------------------------------------

def main() -> None:
    repo_root = Path(__file__).resolve().parent.parent
    out_dir = repo_root / "assets" / "sprites"
    out_dir.mkdir(parents=True, exist_ok=True)

    rendered_map: Dict[str, List[List[RGBA]]] = {}
    generated_files: List[Path] = []

    for sprite in SPRITES:
        # 1. Spec-compliant binary .aseprite
        ase_path = out_dir / f"{sprite.name}.aseprite"
        ase_bytes = build_aseprite_bytes(sprite)
        ase_path.write_bytes(ase_bytes)
        validate_aseprite_file(ase_path, sprite.width, sprite.height, len(sprite.layers))
        generated_files.append(ase_path)

        # 2. Composite RGBA pixels
        pixels = composite_sprite(sprite)
        rendered_map[sprite.name] = pixels

        # 3. Lossless PNG exports (1x, 4x, 8x)
        for scale in (1, 4, 8):
            png_path = out_dir / f"{sprite.name}-{scale}x.png"
            write_png(png_path, scale_nearest(pixels, scale))
            generated_files.append(png_path)

        # 4. Crisp pixel SVG
        svg_path = out_dir / f"{sprite.name}.svg"
        write_crisp_svg(svg_path, pixels)
        generated_files.append(svg_path)

        # 5. Monochrome template exports for 4A bottom tab icons
        if sprite.is_mono_capable:
            mono_pixels = to_monochrome(pixels, THEMES["polar_night"]["ink"])
            for scale in (1, 4, 8):
                mpng = out_dir / f"{sprite.name}-mono-{scale}x.png"
                write_png(mpng, scale_nearest(mono_pixels, scale))
                generated_files.append(mpng)
            msvg = out_dir / f"{sprite.name}-mono.svg"
            write_crisp_svg(msvg, mono_pixels)
            generated_files.append(msvg)

    # 6. Android Launcher Icons (192x192 & 512x512 on Polar Night dark ground)
    for size in (192, 512):
        icon_path = out_dir / f"narwhal-logo-{size}.png"
        write_png(icon_path, build_launcher_icon(rendered_map["narwhal-logo"], size))
        generated_files.append(icon_path)

    # 7. Multi-theme Preview Sheet (8x zoom)
    preview_path = out_dir / "preview-sheet.png"
    write_png(preview_path, build_preview_sheet(rendered_map))
    generated_files.append(preview_path)

    print(f"Generated and validated {len(generated_files)} files in {out_dir}")
    for sprite in SPRITES:
        ase_path = out_dir / f"{sprite.name}.aseprite"
        print(f"  [OK] {ase_path.name} ({ase_path.stat().st_size} bytes, {sprite.width}x{sprite.height}, {len(sprite.layers)} layer(s))")


if __name__ == "__main__":
    main()
