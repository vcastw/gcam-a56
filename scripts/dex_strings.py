"""Dump the string_ids table of one or more DEX files (MUTF-8 decoded), one per line.

Usage: python3 -I dex_strings.py out.txt a.dex [b.dex ...]
Reads only the string table; never loads or executes code.
"""
import struct
import sys


def uleb(buf, off):
    result = shift = 0
    while True:
        b = buf[off]
        off += 1
        result |= (b & 0x7F) << shift
        if b < 0x80:
            return result, off
        shift += 7


def dex_strings(path):
    data = open(path, "rb").read()
    if data[:4] != b"dex\n":
        raise ValueError(f"{path}: not a DEX file")
    size, ids_off = struct.unpack_from("<II", data, 0x38)
    for i in range(size):
        (str_off,) = struct.unpack_from("<I", data, ids_off + 4 * i)
        _, p = uleb(data, str_off)
        end = data.index(b"\x00", p)
        yield data[p:end].decode("utf-8", errors="replace")


def main():
    out, *dexes = sys.argv[1:]
    seen = set()
    with open(out, "w", encoding="utf-8") as f:
        for d in dexes:
            for s in dex_strings(d):
                if s not in seen:
                    seen.add(s)
                    f.write(s.replace("\n", "\\n") + "\n")
    print(f"{len(seen)} unique strings -> {out}")


if __name__ == "__main__":
    main()
