#!/usr/bin/env python3
"""Helper for CI: appends a patch entry or writes patch-manifest.json for XPT1 delta updates."""
import hashlib
import json
import os
import sys


def sha256_file(path: str) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def main() -> int:
    cmd = sys.argv[1]
    if cmd == "add":
        old_path, patch_path, prev_build, entries_path = sys.argv[2:6]
        entries = json.load(open(entries_path)) if os.path.exists(entries_path) else []
        entries.append({
            "fromBuild": int(prev_build),
            "fromSha256": sha256_file(old_path),
            "file": os.path.basename(patch_path),
            "size": os.path.getsize(patch_path),
            "sha256": sha256_file(patch_path),
        })
        with open(entries_path, "w") as f:
            json.dump(entries, f)
    elif cmd == "write":
        cur_build, apk_path, entries_path, out_path = sys.argv[2:6]
        entries = json.load(open(entries_path)) if os.path.exists(entries_path) else []
        manifest = {
            "format": "XPT1",
            "toBuild": int(cur_build),
            "toSha256": sha256_file(apk_path),
            "fullSize": os.path.getsize(apk_path),
            "patches": entries,
        }
        with open(out_path, "w") as f:
            json.dump(manifest, f, indent=2)
        print(json.dumps(manifest, indent=2))
    else:
        raise ValueError(f"Unknown command: {cmd}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
