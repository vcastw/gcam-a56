"""Classify the ARM64 instruction (or data word) at each BSG patcher address.

Usage: python3 -I decode_patch_sites.py libgcastartup.so catalog_raw.json out.json
Reads bytes only. Decodes FMOV (immediate, scalar and vector) to its constant,
and labels conditional branches / CBZ / TBZ, which the mod flips as on/off toggles.
"""
import json
import struct
import sys


def vfp_expand_imm8(imm8):
    a = (imm8 >> 7) & 1
    b = (imm8 >> 6) & 1
    cd = (imm8 >> 4) & 3
    efgh = imm8 & 0xF
    exp = ((b ^ 1) << 7) | ((0b11111 if b else 0) << 2) | cd
    bits = (a << 31) | (exp << 23) | (efgh << 19)
    return struct.unpack("<f", struct.pack("<I", bits))[0]


def classify(word, section):
    if section == ".rodata":
        return {"kind": "data (float)", "value": round(struct.unpack("<f", struct.pack("<I", word))[0], 6)}
    if word & 0xFF201FE0 == 0x1E201000:  # FMOV Sd/Dd, #imm
        size = "S" if (word >> 22) & 3 == 0 else "D"
        imm8 = (word >> 13) & 0xFF
        return {"kind": f"FMOV {size}{word & 31}, #imm", "value": vfp_expand_imm8(imm8)}
    if word & 0x9FF8FC00 == 0x0F00F400:  # FMOV Vd.T, #imm (vector, single)
        imm8 = (((word >> 16) & 7) << 5) | ((word >> 5) & 31)
        lanes = "4S" if word >> 30 & 1 else "2S"
        return {"kind": f"FMOV V{word & 31}.{lanes}, #imm", "value": vfp_expand_imm8(imm8)}
    if word & 0xFF000010 == 0x54000000:
        return {"kind": "B.cond (conditional jump)", "value": None}
    if word & 0x7E000000 == 0x34000000:
        return {"kind": "CBZ/CBNZ (jump if zero)", "value": None}
    if word & 0x7E000000 == 0x36000000:
        return {"kind": "TBZ/TBNZ (jump on bit)", "value": None}
    if word & 0xFC000000 == 0x94000000:
        return {"kind": "BL (function call)", "value": None}
    return {"kind": "other instruction", "value": None}


def main():
    lib_path, cat_path, out_path = sys.argv[1:]
    cat = json.load(open(cat_path))
    rows = {}
    for name, p in sorted(cat["params"].items()):
        if "raw_hex" not in p:
            continue
        word = struct.unpack("<I", bytes.fromhex(p["raw_hex"]))[0]
        rows[name] = {"address": p["offset"], "section": p["section"], "group": p["src"],
                      **classify(word, p["section"])}
    json.dump(rows, open(out_path, "w"), indent=1, ensure_ascii=False)
    for k, v in rows.items():
        print(f"{k:40s} {v['address']:10s} {v['kind']:30s} {v['value']}")


if __name__ == "__main__":
    main()
