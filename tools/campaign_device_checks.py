"""Additional on-device campaign persistence and retry checks after CampaignFlowTest."""
import json
import time
from device_probe import adb, read_save, snapshot, ROOT, PACKAGE, ensure_foreground
from device_actions import nodes, tap, board_bounds, swipe, wait_saved

SERIAL = "192.168.1.18:5555"
FOLDER = ROOT / "artifacts" / "device-test"

def launch():
    adb(SERIAL, "shell", "am", "force-stop", PACKAGE)
    result = adb(SERIAL, "shell", "am", "start", "-W", "-n", f"{PACKAGE}/.MainActivity")
    for _ in range(30):
        if any(n.attrib.get("text", "").startswith("關卡探索") for n in nodes(SERIAL)):
            return result.stdout.decode("utf-8", "replace")
        time.sleep(.2)
    raise AssertionError("Home did not load")

def tap_prefix(prefix):
    for _ in range(6):
        for node in nodes(SERIAL):
            text = node.attrib.get("text", "")
            if text.startswith(prefix):
                tap(SERIAL, text)
                return
        ensure_foreground(SERIAL)
        adb(SERIAL, "shell", "input", "swipe", "540", "1450", "540", "600", "350")
    raise AssertionError(f"Missing action {prefix}")

def main():
    raw, completed = read_save(SERIAL)
    assert completed["completed"] == list(range(1, 11)), "Run CampaignFlowTest first"
    (FOLDER / "final-all-levels-completed.bin").write_bytes(raw)
    (FOLDER / "final-all-levels-completed.json").write_text(json.dumps(completed, ensure_ascii=False, indent=2), encoding="utf-8")
    launch()
    tap_prefix("關卡探索")
    snapshot(SERIAL, "final-level-select")
    tap_prefix("第 5 關 ·")
    initial = wait_saved(SERIAL)
    assert initial["campaign"]["level"]["id"] == 5
    snapshot(SERIAL, "final-level5-start")
    box = board_bounds(SERIAL)
    assert abs((box[2] - box[0]) - (box[3] - box[1])) <= 2, "Board clipped at initial layout"
    for direction in ("left", "down", "right"):
        swipe(SERIAL, direction, box)
        time.sleep(.35)
    before = wait_saved(SERIAL)
    assert before["campaign"]["state"]["turns"] == 3
    assert before["campaign"]["state"]["highest"] < 5
    snapshot(SERIAL, "final-level5-in-progress")
    launch_result = launch()
    assert wait_saved(SERIAL) == before, "Force-stop changed saved data"
    tap_prefix("接續第 5 關")
    assert wait_saved(SERIAL) == before, "Resume changed saved data"
    snapshot(SERIAL, "final-level5-restored")
    tap(SERIAL, "暫停 Ⅱ")
    tap(SERIAL, "重新開始")
    tap(SERIAL, "確認重新開始")
    assert wait_saved(SERIAL) == initial, "Retry did not restore fixed opening"
    snapshot(SERIAL, "final-level5-retry")
    # Horizontal-only play deliberately avoids vertical merges for a deterministic loss.
    box = board_bounds(SERIAL)
    for i in range(50):
        state = wait_saved(SERIAL)
        c = state["campaign"]
        if c["state"]["turns"] >= c["level"]["moveLimit"] or c["state"]["highest"] >= 5 or c["state"]["over"]:
            break
        swipe(SERIAL, "left" if i % 2 == 0 else "right", box)
        time.sleep(.32)
    failed = wait_saved(SERIAL)
    assert failed["campaign"]["state"]["highest"] < 5
    assert failed["campaign"]["state"]["turns"] == failed["campaign"]["level"]["moveLimit"] == 36
    assert any(n.attrib.get("text") == "步數用盡" for n in nodes(SERIAL))
    snapshot(SERIAL, "final-moves-exhausted")
    tap(SERIAL, "重試本關")
    assert wait_saved(SERIAL) == initial
    assert initial["game"] == completed["game"]
    assert initial["best"] == completed["best"]
    assert failed["completed"] == list(range(1, 11))
    report = {"pass": True, "resumedLevel": 5, "resumedTurns": 3,
              "allSavedFieldsEqualAfterForceStop": True, "retryMatchesFixedOpening": True,
              "lossAtMoveLimit": 36, "completedLevelsPreserved": True,
              "endlessAndBestUnchanged": True, "boardFullyVisibleAtStart": True, "launch": launch_result}
    (FOLDER / "final-campaign-extra-checks.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(report, ensure_ascii=False))

if __name__ == "__main__":
    main()
