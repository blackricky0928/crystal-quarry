"""UI-driven physical-device checks. Does not toggle Wi-Fi or change system volume."""
import argparse
import json
import re
import time
import xml.etree.ElementTree as ET
from pathlib import Path
from device_probe import adb, snapshot, read_save, ROOT, PACKAGE, ensure_foreground

def nodes(serial):
    ensure_foreground(serial)
    adb(serial, "shell", "uiautomator", "dump", "/sdcard/quarry-window.xml")
    data = adb(serial, "exec-out", "cat", "/sdcard/quarry-window.xml").stdout
    result = list(ET.fromstring(data).iter("node"))
    if not any(n.attrib.get("package") == PACKAGE for n in result):
        raise RuntimeError("Expected game UI not found; stopping device interaction")
    return result

def bounds(node):
    return list(map(int, re.findall(r"\d+", node.attrib["bounds"])))

def tap(serial, label, scroll=True):
    for attempt in range(6 if scroll else 1):
        matches = [node for node in nodes(serial) if " ".join(node.attrib.get("text", "").split()) == " ".join(label.split())
                   or " ".join(node.attrib.get("content-desc", "").split()) == " ".join(label.split())]
        matches.sort(key=lambda n: (n.attrib.get("checkable") == "true", bool(n.attrib.get("content-desc"))), reverse=True)
        for node in matches:
                x1, y1, x2, y2 = bounds(node)
                if x2 > x1 and y2 > y1:
                    adb(serial, "shell", "input", "tap", str((x1+x2)//2), str((y1+y2)//2))
                    time.sleep(.5)
                    return
        if scroll:
            adb(serial, "shell", "input", "swipe", "540", "1450", "540", "600", "350")
    raise AssertionError(f"UI item not found: {label}")

def board_bounds(serial):
    for node in nodes(serial):
        if node.attrib.get("content-desc", "").startswith("5乘5棋盤"):
            return bounds(node)
    raise AssertionError("Board not visible")

def swipe(serial, direction, box):
    ensure_foreground(serial)
    x1, y1, x2, y2 = box
    cx, cy = (x1+x2)//2, (y1+y2)//2
    dx, dy = (x2-x1)//3, (y2-y1)//3
    positions = {"left": (cx+dx,cy,cx-dx,cy), "right": (cx-dx,cy,cx+dx,cy),
                 "up": (cx,cy+dy,cx,cy-dy), "down": (cx,cy-dy,cx,cy+dy)}
    adb(serial, "shell", "input", "swipe", *map(str, positions[direction]), "100")

def wait_saved(serial, timeout=6):
    last = None
    for _ in range(int(timeout/.2)):
        raw, state = read_save(serial)
        if raw == last and state:
            return state
        last = raw
        time.sleep(.2)
    raise AssertionError("No stable save")

def continue_game(serial):
    for attempt in range(6):
        current = nodes(serial)
        for node in current:
            if node.attrib.get('text') == '繼續探索':
                tap(serial, '繼續探索')
                return
        if any(n.attrib.get('content-desc', '').startswith('5乘5棋盤') for n in current):
            return
        for node in current:
            if node.attrib.get('text', '').startswith('繼續探索'):
                tap(serial, node.attrib['text'])
                return
        adb(serial, 'shell', 'input', 'swipe', '540', '1450', '540', '600', '350')
    raise AssertionError('No resume action')

def cold_start(serial):
    before = wait_saved(serial)
    snapshot(serial, "before-cold-start")
    adb(serial, "shell", "am", "force-stop", PACKAGE)
    start = adb(serial, "shell", "am", "start", "-W", "-n", f"{PACKAGE}/.MainActivity").stdout.decode()
    time.sleep(.8)
    after = wait_saved(serial)
    assert before == after, "Save changed after force-stop/relaunch"
    continue_game(serial)
    assert wait_saved(serial) == before, "Resume changed stored game"
    snapshot(serial, "cold-start-restored")
    return {"check": "cold-start", "pass": True, "turns": before["game"]["turns"], "launch": start}

def play(serial, count, fast=False):
    continue_game(serial)
    box = board_bounds(serial)
    before = wait_saved(serial)
    adb(serial, "shell", "dumpsys", "gfxinfo", PACKAGE, "reset")
    for index in range(count):
        swipe(serial, ["left","down","right","up"][index % 4], box)
        if not fast:
            time.sleep(.32)
    time.sleep(1)
    after = wait_saved(serial)
    assert after["game"]["turns"] > before["game"]["turns"], "Moves were not applied"
    assert after["game"]["score"] >= before["game"]["score"]
    perf = adb(serial, "shell", "dumpsys", "gfxinfo", PACKAGE, "framestats").stdout
    suffix = "fast" if fast else "normal"
    folder = ROOT / "artifacts" / "device-test"
    (folder / f"gfxinfo-{suffix}.txt").write_bytes(perf)
    snapshot(serial, f"after-{suffix}-moves")
    return {"check": f"{suffix}-moves", "pass": True, "gestures": count, "before": before, "after": after}

if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("action", choices=["cold-start", "normal", "fast", "inspect"])
    p.add_argument("--serial", default="192.168.1.18:5555")
    a = p.parse_args()
    if a.action == "inspect":
        result = [{k:n.attrib.get(k, "") for k in ["text", "content-desc", "bounds", "checked"]} for n in nodes(a.serial)
                  if n.attrib.get("text") or n.attrib.get("content-desc")]
    elif a.action == "cold-start":
        result = cold_start(a.serial)
    else:
        result = play(a.serial, 20 if a.action == "normal" else 24, a.action == "fast")
    destination = ROOT / "artifacts" / "device-test" / f"{a.action}-result.json"
    destination.write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(result, ensure_ascii=False))
