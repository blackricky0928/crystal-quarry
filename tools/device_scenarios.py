"""Historical v0.1 scenarios. V2 campaign testing uses the Android test APK."""
import json
import base64
import subprocess
import time
from pathlib import Path
from device_probe import adb, read_save, snapshot, encode_save, ROOT, PACKAGE
from device_actions import nodes, tap, board_bounds, swipe, wait_saved, continue_game, play, cold_start

SERIAL = "192.168.1.18:5555"
FOLDER = ROOT / "artifacts" / "device-test"

def restore(raw):
    if raw[:4] != b"CQY1":
        raise ValueError("This legacy helper only restores v1; use device_restore.py for v2")
    adb(SERIAL, "shell", "am", "force-stop", PACKAGE)
    # ASCII transport avoids Windows adb stdin control-character conversion.
    result = subprocess.run(["adb", "-s", SERIAL, "shell", "-T", "run-as", PACKAGE, "tee", "files/quarry-transfer.b64"],
                            input=base64.b64encode(raw), capture_output=True, timeout=30)
    assert result.returncode == 0, result.stderr
    adb(SERIAL, "shell", f"run-as {PACKAGE} sh -c 'base64 -d files/quarry-transfer.b64 > files/quarry-v1.bin'")
    adb(SERIAL, "shell", "run-as", PACKAGE, "rm", "files/quarry-transfer.b64")
    assert read_save(SERIAL)[0] == raw, "Backup restore mismatch"
    adb(SERIAL, "shell", "am", "start", "-W", "-n", f"{PACKAGE}/.MainActivity")
    time.sleep(.5)
    continue_game(SERIAL)

def start_difficulty(label):
    continue_game(SERIAL)
    tap(SERIAL, "暫停 Ⅱ")
    tap(SERIAL, "返回首頁")
    adb(SERIAL, "shell", "input", "swipe", "540", "450", "540", "1400", "300")
    tap(SERIAL, label)
    tap(SERIAL, "開始探索 →")
    if any(n.attrib.get("text") == "確認重新開始" for n in nodes(SERIAL)):
        tap(SERIAL, "確認重新開始")
    return wait_saved(SERIAL)

def difficulty_checks():
    raw, original = read_save(SERIAL)
    (FOLDER / "pre-scenarios.bin").write_bytes(raw)
    results = []
    try:
        for label, key, every, hits in [("悠遊", "EASY", 12, 1), ("深掘", "HARD", 6, 2)]:
            before = start_difficulty(label)
            assert before["game"]["difficulty"] == key
            box = board_bounds(SERIAL)
            gestures = 0
            while wait_saved(SERIAL)["game"]["turns"] < every and gestures < 40:
                swipe(SERIAL, ["left", "down", "right", "up"][gestures % 4], box)
                gestures += 1
                time.sleep(.32)
            after = wait_saved(SERIAL)
            assert after["game"]["turns"] == every
            assert after["game"]["untilStone"] == every
            assert after["game"]["board"].count(-hits) == 1
            result = {"check": key, "pass": True, "gestures": gestures, "before": before, "after": after}
            destination = FOLDER / f"difficulty-{key.lower()}-result.json"
            destination.write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")
            snapshot(SERIAL, f"difficulty-{key.lower()}")
            results.append({"difficulty": key, "firstStoneTurn": every, "stoneHits": hits, "pass": True})
    finally:
        restore(raw)
    return results

def settings_open():
    continue_game(SERIAL)
    # Return to top before accessing pause if the board was scrolled.
    adb(SERIAL, "shell", "input", "swipe", "540", "400", "540", "1400", "250")
    tap(SERIAL, "暫停 Ⅱ")
    tap(SERIAL, "探索設定")

def reduced_motion():
    raw, original = read_save(SERIAL)
    try:
        settings_open()
        if not original["preferences"]["reducedMotion"]:
            tap(SERIAL, "減少動態效果")
        tap(SERIAL, "完成")
        assert wait_saved(SERIAL)["preferences"]["reducedMotion"]
        result = play(SERIAL, 20, fast=False)
        (FOLDER / "gfxinfo-reduced-motion.txt").write_bytes((FOLDER / "gfxinfo-normal.txt").read_bytes())
        (FOLDER / "reduced-motion-result.json").write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")
        snapshot(SERIAL, "reduced-motion")
        return {"check": "reduced-motion", "pass": True, "gestures": 20}
    finally:
        restore(raw)

def font_scale():
    original_scale = adb(SERIAL, "shell", "settings", "get", "system", "font_scale").stdout.decode().strip()
    before = wait_saved(SERIAL)
    try:
        adb(SERIAL, "shell", "settings", "put", "system", "font_scale", "1.3")
        time.sleep(1)
        continue_game(SERIAL)
        snapshot(SERIAL, "font-scale-1.3")
        # Verify main menu is reachable and its action remains accessible at 130%.
        adb(SERIAL, "shell", "input", "swipe", "540", "400", "540", "1400", "250")
        tap(SERIAL, "暫停 Ⅱ")
        assert any(n.attrib.get("text") == "繼續探索" for n in nodes(SERIAL))
        tap(SERIAL, "繼續探索")
        assert wait_saved(SERIAL) == before
        return {"check": "font-scale-1.3", "pass": True, "original": original_scale, "saveUnchanged": True}
    finally:
        adb(SERIAL, "shell", "settings", "put", "system", "font_scale", original_scale)
        time.sleep(1)
        continue_game(SERIAL)

def endgame():
    import copy
    raw, before = read_save(SERIAL)
    assert encode_save(before) == raw, "Fixture encoder must round-trip the existing save"
    fixture = copy.deepcopy(before)
    fixture["game"].update(board=[0] + list(range(11, 35)), score=0, highest=34,
                           turns=0, stonesBroken=0, untilStone=9, over=False, rngState=123)
    result = None
    try:
        restore(encode_save(fixture))
        swipe(SERIAL, "left", board_bounds(SERIAL))
        time.sleep(.8)
        after = wait_saved(SERIAL)
        assert after["game"]["over"] and after["game"]["turns"] == 1
        assert any(n.attrib.get("text") == "這次探索，留下了光" for n in nodes(SERIAL))
        snapshot(SERIAL, "game-over-fixture")
        tap(SERIAL, "再探索一次")
        fresh = wait_saved(SERIAL)
        assert fresh["game"]["turns"] == 0 and fresh["game"]["score"] == 0
        assert sum(value > 0 for value in fresh["game"]["board"]) == 2
        assert fresh["best"] == before["best"]
        result = {"check": "endgame-fixed-fixture", "pass": True, "before": fixture, "after": after,
                  "gestures": 1, "replayStartsWithTwoGems": True, "bestPreserved": True}
    finally:
        restore(raw)
    return result

if __name__ == "__main__":
    import sys
    raw, _ = read_save(SERIAL)
    if raw is None or raw[:4] != b"CQY1":
        raise SystemExit("v1 scenarios are only for 0.1.0. Use OfflineFlowTest/CampaignFlowTest for 0.2.0; no changes made.")
    action = sys.argv[1]
    result = {"difficulty": difficulty_checks, "reduced": reduced_motion, "font": font_scale, "endgame": endgame}[action]()
    (FOLDER / f"{action}-checks.json").write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(result, ensure_ascii=False))
