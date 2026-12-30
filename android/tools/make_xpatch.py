#!/usr/bin/env python3
"""make_xpatch.py NEW.apk NEW_TAG OUT_DIR OLD_TAG=OLD.apk ...

Writes Xcluice Play smart updates: one gzip XPATCH01 file per old build plus delta-manifest.json.
Uses bsdiff's matching with XPATCH01's ADD/INSERT ops, and re-applies every patch before publishing."""
import bsdiff4.core, gzip, hashlib, json, os, struct, sys

sha = lambda b: hashlib.sha256(b).hexdigest()


def build(old, new):
    ctrl, diff, extra = bsdiff4.core.diff(old, new)

    def num(b):  # bsdiff offtin: little-endian, sign in the top bit
        v = int.from_bytes(b, "little")
        return -(v & (2**63 - 1)) if v >> 63 else v

    control = [tuple(num(ctrl[i + k:i + k + 8]) for k in (0, 8, 16)) for i in range(0, len(ctrl), 24)]
    out = bytearray(b"XPATCH01" + struct.pack(">Q", len(new)))
    o = d = e = 0
    for add, ins, seek in control:
        if add:
            out += struct.pack(">BQI", 2, o, add) + diff[d:d + add]
            d += add
            o += add
        if ins:
            out += struct.pack(">BI", 3, ins) + extra[e:e + ins]
            e += ins
        o += seek
    out.append(0)
    return gzip.compress(bytes(out), 9, mtime=0)


def apply(old, patch):
    raw = gzip.decompress(patch)
    size = struct.unpack(">Q", raw[8:16])[0]
    i, out = 16, bytearray()
    while raw[i]:
        op = raw[i]
        i += 1
        if op == 2:
            pos, n = struct.unpack_from(">QI", raw, i)
            i += 12
            out += bytes((a + b) & 255 for a, b in zip(old[pos:pos + n], raw[i:i + n]))
        else:
            n = struct.unpack_from(">I", raw, i)[0]
            i += 4
            out += raw[i:i + n]
        i += n
    assert len(out) == size
    return bytes(out)


def main():
    new_path, tag, out_dir, *olds = sys.argv[1:]
    new = open(new_path, "rb").read()
    patches = []
    for item in olds:
        old_tag, path = item.split("=", 1)
        old = open(path, "rb").read()
        patch = build(old, new)
        assert apply(old, patch) == new, "patch verification failed"
        name = f"Xcluice-from-{old_tag.rsplit('-', 1)[-1]}.xpatch"
        with open(os.path.join(out_dir, name), "wb") as f:
            f.write(patch)
        patches.append({"fromTag": old_tag, "fromSha256": sha(old), "patchFile": name,
                        "patchSize": len(patch), "patchSha256": sha(patch)})
        print(f"{name}: {len(patch)} bytes, saves {100 - 100 * len(patch) / len(new):.1f}%")
    with open(os.path.join(out_dir, "delta-manifest.json"), "w") as f:
        json.dump({"format": "XPATCH01", "versionTag": tag, "toSha256": sha(new),
                   "fullSize": len(new), "patches": patches}, f, indent=2)


if __name__ == "__main__":
    main()
