"""Read-only ADB evidence capture for Crystal Quarry; preserves binary save/screenshot bytes."""
import argparse
import json
import os
import re
import struct
import subprocess
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = "tw.crystalquarry"

def ensure_foreground(serial):
    windows = adb(serial, "shell", "dumpsys", "window", "windows").stdout.decode("utf-8", "replace")
    focus = re.search(r"mCurrentFocus=(.*)", windows)
    if not focus or PACKAGE + "/" not in focus.group(1):
        raise RuntimeError("Device foreground changed; stopping to avoid interacting with another app")

def adb(serial, *args, check=True):
    result = subprocess.run(["adb", "-s", serial, *args], capture_output=True, timeout=45)
    if check and result.returncode:
        raise RuntimeError(result.stderr.decode("utf-8", "replace") + result.stdout.decode("utf-8", "replace"))
    return result

def decode_save(data):
    if not data:
        return None
    if data[:4] == b'CQY2':
        return decode_v2(data)
    assert len(data) >= 43
    assert zlib.crc32(data[:-8]) == struct.unpack(">Q", data[-8:])[0], "Save CRC mismatch"
    offset = 0
    def read(fmt):
        nonlocal offset
        values = struct.unpack_from(">" + fmt, data, offset)
        offset += struct.calcsize(">" + fmt)
        return values[0] if len(values) == 1 else values
    assert read("I") == 0x43515931
    assert read("I") == 1
    preferences = dict(zip(["haptics", "reducedMotion", "arrows"], [read("?"), read("?"), read("?")]))
    best = {}
    for difficulty in ("EASY", "NORMAL", "HARD"):
        present, score = read("?"), read("q")
        if present:
            best[difficulty] = score
    game = None
    if read("?"):
        length = read("H")
        difficulty = data[offset:offset + length].decode("utf-8")
        offset += length
        game = {"difficulty": difficulty, "board": list(read("25i")), "score": read("q"),
                "highest": read("i"), "untilStone": read("i"), "stonesBroken": read("i"),
                "turns": read("i"), "over": read("?"), "rngState": read("q")}
    assert offset == len(data) - 8
    return {"preferences": preferences, "best": best, "game": game}

def decode_v2(data):
    assert zlib.crc32(data[:-8]) == struct.unpack(">Q", data[-8:])[0]
    offset = 0
    def read(fmt):
        nonlocal offset
        values = struct.unpack_from(">" + fmt, data, offset)
        offset += struct.calcsize(">" + fmt)
        return values[0] if len(values) == 1 else list(values)
    def string():
        nonlocal offset
        length = read("H")
        value = data[offset:offset+length].decode("utf-8")
        offset += length
        return value
    assert read("I") == 0x43515932 and read("I") == 2
    length = read("I")
    save = decode_save(data[offset:offset+length])
    offset += length
    save["completed"] = [read("i") for _ in range(read("i"))]
    save["campaign"] = None
    if read("?"):
        level = {"id": read("i"), "version": read("i"), "title": string(), "hint": string(),
                 "goalKind": string(), "target": read("q"), "moveLimit": read("i"),
                 "stoneEvery": read("i"), "stoneHits": read("i"), "initialBoard": read("25i"), "seed": read("q")}
        state = {"board": read("25i"), "score": read("q"), "highest": read("i"), "untilStone": read("i"),
                 "stonesBroken": read("i"), "turns": read("i"), "over": read("?"), "rngState": read("q")}
        save["campaign"] = {"level": level, "state": state}
    assert offset == len(data) - 8
    return save

def encode_save(save):
    payload = bytearray(struct.pack(">II", 0x43515931, 1))
    p = save["preferences"]
    payload.extend(struct.pack(">???", p["haptics"], p["reducedMotion"], p["arrows"]))
    for difficulty in ("EASY", "NORMAL", "HARD"):
        payload.extend(struct.pack(">?q", difficulty in save["best"], save["best"].get(difficulty, 0)))
    game = save.get("game")
    payload.extend(struct.pack(">?", game is not None))
    if game:
        difficulty = game["difficulty"].encode("utf-8")
        payload.extend(struct.pack(">H", len(difficulty)) + difficulty)
        payload.extend(struct.pack(">25i", *game["board"]))
        payload.extend(struct.pack(">qiiii?q", game["score"], game["highest"], game["untilStone"],
                                   game["stonesBroken"], game["turns"], game["over"], game["rngState"]))
    return bytes(payload) + struct.pack(">Q", zlib.crc32(payload))

def read_save(serial):
    # Explicit v1 selection is only for side-by-side benchmarks of the old APK.
    # Its process cannot update the newer v2 file left on disk during a downgrade.
    if os.environ.get("QUARRY_SAVE_VERSION") != "1":
        result = adb(serial, "exec-out", "run-as", PACKAGE, "cat", "files/quarry-v2.bin", check=False)
        if not result.returncode and not result.stdout.startswith((b"cat:", b"run-as:")) and result.stdout:
            return result.stdout, decode_save(result.stdout)
    result = adb(serial, "exec-out", "run-as", PACKAGE, "cat", "files/quarry-v1.bin", check=False)
    if result.returncode or result.stdout.startswith((b"cat:", b"run-as:")):
        return None, None
    return result.stdout, decode_save(result.stdout)

def snapshot(serial, name):
    ensure_foreground(serial)
    folder = ROOT / "artifacts" / "device-test"
    folder.mkdir(parents=True, exist_ok=True)
    image = adb(serial, "exec-out", "screencap", "-p").stdout
    assert image.startswith(b"\x89PNG\r\n\x1a\n"), "Invalid screenshot"
    (folder / f"{name}.png").write_bytes(image)
    raw, save = read_save(serial)
    if raw:
        (folder / f"{name}.bin").write_bytes(raw)
    (folder / f"{name}.json").write_text(json.dumps(save, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps({"snapshot": name, "save": save}, ensure_ascii=False))
    return save

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("name")
    parser.add_argument("--serial", default="192.168.1.18:5555")
    args = parser.parse_args()
    snapshot(args.serial, args.name)
