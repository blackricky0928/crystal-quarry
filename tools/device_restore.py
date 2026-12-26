"""Restore an explicitly selected app-save backup using ASCII-safe ADB transport."""
import argparse
import base64
import subprocess
from pathlib import Path
from device_probe import adb, PACKAGE, decode_save

def restore(serial, source, filename="quarry-v2.bin"):
    assert filename in ("quarry-v1.bin", "quarry-v2.bin")
    raw = Path(source).read_bytes()
    decoded = decode_save(raw)
    adb(serial, "shell", "am", "force-stop", PACKAGE)
    result = subprocess.run(["adb", "-s", serial, "shell", "-T", "run-as", PACKAGE,
                             "tee", "files/quarry-transfer.b64"],
                            input=base64.b64encode(raw), capture_output=True, timeout=45)
    assert result.returncode == 0
    adb(serial, "shell", f"run-as {PACKAGE} sh -c 'base64 -d files/quarry-transfer.b64 > files/{filename}'")
    for item in ("quarry-transfer.b64", filename + ".bak", filename + ".new"):
        adb(serial, "shell", "run-as", PACKAGE, "rm", "-f", "files/" + item)
    assert adb(serial, "exec-out", "run-as", PACKAGE, "cat", "files/" + filename).stdout == raw
    return decoded

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("source")
    parser.add_argument("--serial", default="192.168.1.18:5555")
    parser.add_argument("--filename", choices=["quarry-v1.bin", "quarry-v2.bin"], default="quarry-v2.bin")
    args = parser.parse_args()
    restore(args.serial, args.source, args.filename)
    print("Restored verified save; app remains stopped.")
