"""Find which DEX classes/methods load given string constants (const-string).

Usage: python3 -I dex_string_users.py STRING [STRING ...] -- a.dex [b.dex ...]
Prints "class->method: string" for each const-string / const-string/jumbo hit.
Static read of the DEX bytecode only; nothing is loaded or executed.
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


class Dex:
    def __init__(self, path):
        self.d = d = open(path, "rb").read()
        if d[:4] != b"dex\n":
            raise ValueError(f"{path}: not a DEX file")
        (self.str_n, self.str_off, self.type_n, self.type_off, _, _, _, _,
         self.meth_n, self.meth_off, self.cls_n, self.cls_off) = struct.unpack_from("<12I", d, 0x38)

    def string(self, i):
        (off,) = struct.unpack_from("<I", self.d, self.str_off + 4 * i)
        _, p = uleb(self.d, off)
        return self.d[p:self.d.index(b"\x00", p)].decode("utf-8", "replace")

    def type_name(self, i):
        (sidx,) = struct.unpack_from("<I", self.d, self.type_off + 4 * i)
        return self.string(sidx)

    def method_name(self, i):
        _, _, name = struct.unpack_from("<HHI", self.d, self.meth_off + 8 * i)
        return self.string(name)

    def string_index(self, wanted):
        out = {}
        for i in range(self.str_n):
            s = self.string(i)
            if s in wanted:
                out[i] = s
        return out

    def methods(self):
        d = self.d
        for c in range(self.cls_n):
            cls_idx, _, _, _, _, _, data_off, _ = struct.unpack_from("<8I", d, self.cls_off + 32 * c)
            if not data_off:
                continue
            p = data_off
            sf, p = uleb(d, p)
            inf, p = uleb(d, p)
            dm, p = uleb(d, p)
            vm, p = uleb(d, p)
            for _ in range(sf + inf):
                _, p = uleb(d, p)
                _, p = uleb(d, p)
            midx = 0
            for k in range(dm + vm):
                if k == dm:
                    midx = 0
                diff, p = uleb(d, p)
                midx += diff
                _, p = uleb(d, p)
                code_off, p = uleb(d, p)
                if code_off:
                    yield cls_idx, midx, code_off

    def const_strings(self, code_off):
        d = self.d
        (insns_size,) = struct.unpack_from("<I", d, code_off + 12)
        base = code_off + 16
        end = base + insns_size * 2
        p = base
        while p < end:
            op = d[p]
            if op == 0x1A:  # const-string vAA, string@BBBB
                yield struct.unpack_from("<H", d, p + 2)[0]
            elif op == 0x1B:  # const-string/jumbo vAA, string@BBBBBBBB
                yield struct.unpack_from("<I", d, p + 2)[0]
            p += 2  # scan every code unit; false positives filtered by index match


def main():
    args = sys.argv[1:]
    sep = args.index("--")
    wanted, dexes = set(args[:sep]), args[sep + 1:]
    for path in dexes:
        dex = Dex(path)
        idx = dex.string_index(wanted)
        if not idx:
            continue
        for cls_idx, midx, code_off in dex.methods():
            hits = {idx[s] for s in dex.const_strings(code_off) if s in idx}
            for h in sorted(hits):
                print(f"{path.rsplit('/', 1)[-1]} {dex.type_name(cls_idx)}->{dex.method_name(midx)}: {h}")


if __name__ == "__main__":
    main()
