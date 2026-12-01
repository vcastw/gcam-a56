# For developers: repeat our research

You can check every number in this project on your own computer. You need your
own copy of the app file; it is **not** in this repository.

## What you need

- Linux or macOS with Python 3, Node.js 22+ and Java 21.
- [REA](https://github.com/morluto/rea): `npm install --global rea-agents`
- For REA's Android code tools, the
  [jadx-headless-mcp 0.8.0](https://github.com/1013503897/jadx-headless-mcp/releases/tag/v0.8.0)
  JAR (SHA-256 `4b9a01c23845c123c217840182d2b5f2c26a7ca20dec3d08810b310fc80a2372`),
  set in `REA_JADX_MCP_JAR`.
- The app: `MGC_9.6.080_V42_scan3d.apk` from <https://gcambrasil.com.br/samsung/a56/>,
  SHA-256 `ca3dd15576431c9272eba93af309f3a640a14c4188c9a5a313e448a2d7c27c4f`.

Put the APK in `apk/`. The folders `apk/`, `extract/`, `tools/` and `evidence/` are
in `.gitignore`, so nothing from the app gets committed by mistake.

## Steps

Check the file fingerprint:

```bash
sha256sum apk/MGC_9.6.080_V42_scan3d.apk
```

Read the app's "ID card" (manifest, version, permissions):

```bash
rea inspect-android-package "$PWD/apk/MGC_9.6.080_V42_scan3d.apk" --json
```

Dump the code's text constants and the `pref_`/`lib_` keys:

```bash
scripts/extract_keys.sh "$PWD/apk/MGC_9.6.080_V42_scan3d.apk"
```

Find which methods use a text constant (this is how we found the mod's patcher):

```bash
python3 -I scripts/dex_string_users.py mgc_config_key LumaDenoiseA -- extract/classes*.dex
```

Read the patcher's knob table (decompiles one method with REA):

```bash
rea inspect-android-method "$PWD/apk/MGC_9.6.080_V42_scan3d.apk" com.a get_pthcr_addr --detail complete --json > evidence/m_com.a_get_pthcr_addr.json
```

Do the same for `get_pthcr_addr_denoise` and `get_pthcr_addr_sabre_param`, build
`evidence/catalog_raw.json` (knob name → decoded address, plus the 4 bytes found
there), then decode each address and rebuild the catalog page:

```bash
python3 -I scripts/decode_patch_sites.py extract/lib/arm64-v8a/libgcastartup.so evidence/catalog_raw.json evidence/patch_sites.json
```

```bash
python3 -I scripts/make_knob_catalog.py evidence/patch_sites.json docs/knob-catalog.md
```

## Scripts

| Script | What it does |
| --- | --- |
| `scripts/dex_strings.py` | Lists every text constant in DEX files. |
| `scripts/extract_keys.sh` | Checks the APK fingerprint, pulls out the DEX files and lists the `pref_`/`lib_` keys. |
| `scripts/dex_string_users.py` | Shows which class and method load a given text constant. |
| `scripts/decode_patch_sites.py` | Decodes the ARM64 instruction or data at each patcher address. |
| `scripts/make_knob_catalog.py` | Writes `docs/knob-catalog.md`. |

All scripts only **read** files. None of them runs the app.

## Rules for contributions

- Never commit the APK, DEX files, `.so` libraries, AI models or decompiled code.
- Mark claims as Seen / Guess / Unknown, like in the [technical analysis](technical-analysis.md).
- Settings files must say which app version (and SHA-256) they were made for.
