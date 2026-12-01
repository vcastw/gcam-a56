# Technical analysis — MGC 9.6.080 V42 (scan3d)

This page is for people who like details. For the simple version, read
[How it works](how-it-works.md).

Everything here comes from **static analysis**: we read the app file, we never ran it.
Tools: [REA](https://github.com/morluto/rea) (rea-agents 7.0.0) with
[jadx-headless-mcp](https://github.com/1013503897/jadx-headless-mcp) 0.8.0, plus the small
Python scripts in [`scripts/`](../scripts/). Nothing here has been tested on a phone yet.

Each finding is marked:

- **Seen** — we read it directly in the file.
- **Guess** — our best interpretation, not proven.
- **Unknown** — we could not find out yet.

---

## 1. App identity (Seen)

| Field | Value |
| --- | --- |
| File | `MGC_9.6.080_V42_scan3d.apk` (340,259,123 bytes) |
| SHA-256 | `ca3dd15576431c9272eba93af309f3a640a14c4188c9a5a313e448a2d7c27c4f` |
| Download page | <https://gcambrasil.com.br/samsung/a56/> |
| Package name | `com.samsung.android.scan3d` |
| Version | `9.6.080.695519101.19` (version code `68013614`) |
| Minimum Android | API 30 (Android 11) |
| Target Android | API 35 (Android 15) |
| CPU type | `arm64-v8a` only |
| Signing | APK signature schemes v1, v2 and v3, one signer (certificate SHA-256 `e89ff902…cbbfcbf`). Signatures were **not** cryptographically verified. |
| Code | 15,910 classes in `classes.dex`, `classes2.dex`, `classes3.dex` |
| Components | 14 activities, 7 activity aliases, 19 services, 16 receivers, 7 providers |
| Files inside | 2,659 |

**Why `com.samsung.android.scan3d`** (Guess): One UI gives some of Samsung's own
packages access to every physical camera through the Camera2 API. Normal apps may
see fewer cameras. Using the 3D Scanner package name is very likely how the mod
reaches the wide and macro cameras. Not yet confirmed on an A56.

## 2. The big native libraries (Seen; roles are Guesses)

| Library | Size | Likely role |
| --- | --- | --- |
| `libgcastartup.so` | 150.5 MB | The HDR+ / Night Sight photo pipeline ("the brain") |
| `libhotshot_object_detector_jni.so` | 30.3 MB | Object detection |
| `libsmartcapture_native.so` | 17.1 MB | Smart capture |
| `libsegmentation_predictor_jni.so` | 15.5 MB | Person/background segmentation (Portrait) |
| `libcyclops.so` | 5.9 MB | Post-processing |
| `liblightcycle.so` | 5.5 MB | Panorama / Photo Sphere |
| `libpairipcore.so` | 0.5 MB | Google Play "PairIP" app protection |

The app also carries many on-device AI models (`.tflite`), for example face
restoration, deblur and motion models. Several assets have random 16-letter names
(for example `assets/QrQJbYT787QDr7Co`, 38.8 MB); together with `libpairipcore.so`,
this points to PairIP-protected content (Guess).

## 3. How the mod's knobs work (Seen)

We located the mod's own code by finding which methods load certain text
constants (`scripts/dex_string_users.py`):

| Code | What it does |
| --- | --- |
| `com.a.get_pthcr_addr`, `get_pthcr_addr_denoise`, `get_pthcr_addr_sabre_param` | The **lib patcher**: maps each knob name to an address in `libgcastartup.so` |
| `com.Fd.getHelp` | Help texts shown in the mod's menu |
| `_012.saveSharedPreferences` | Saves the settings file |

How the patcher works:

1. Each knob has a readable name, for example `LumaDenoiseA`. This name is also
   the key in the settings (XML) file.
2. The patcher maps the name to an address, stored as Base64 text. Example:
   `MHgzMkQ1NjY0` decodes to `0x32D5664`.
3. When the knob is applied, the mod writes a new value at that address in the
   loaded library.

We found **53 knobs with addresses**. For each one we opened `libgcastartup.so`
at that address and decoded what is there (`scripts/decode_patch_sites.py`):

| What is at the address | Count | Meaning |
| --- | --- | --- |
| `FMOV` with an immediate constant | 14 | A number baked into an instruction (for example `FMOV S1, #1.0`). The mod changes the number. |
| Constant in `.rodata` | 3 | A plain stored number (shadow brightness 1.67, lighting brightness 1.0, gamma 1.6 as a 64-bit double). |
| Conditional jump / call (`B.cond`, `CBZ`, `TBZ`, `BL`) | 18 | A decision point. The mod rewrites it to force a step on or off. |
| Other instruction | 18 | Unknown — needs a closer look in a disassembler. |

The full list with factory values is in the [knob catalog](knob-catalog.md).

> Important: the addresses are only valid for **this exact file** (the SHA-256 above).
> Another GCam version moves everything around.

## 4. Where settings are saved (Seen)

`_012.saveSharedPreferences(name)` copies the app's whole SharedPreferences file
to:

```
<phone storage>/Download/MGC_CONFIG/9.6.080/<name>
```

So the settings file is the **standard Android SharedPreferences XML** (a `<map>`
with `<string>`, `<boolean>`, `<int>`, `<float>` entries).

- The download page tells users to use `GCam/Configs9`. For **this** version, the
  code uses `Download/MGC_CONFIG/9.6.080/` instead.
- Crash logs go to `/MGC_CRASH_LOG/9.6.080/` (Seen, from a text constant).

**Unknown:** the exact type of each knob's value in the XML (text, float or
true/false). The safest way to learn this is a settings file saved by the app
itself on a real phone. See [Help us](../README.md#help-us).

## 5. Video stabilization IDs (Seen)

The help text for `ses_p_id_*` and the 30/60 fps keys only lists IDs for
Snapdragon chips and for Xiaomi, Redmi, Realme and OnePlus phones. There is no
suggested value for the **Exynos 1580** in the A56. (Guess: the stock value should
be tried first.)

## 6. Limits of this analysis

- The app was **never executed**. Runtime behavior is Unknown.
- Signatures were **not verified**; the SHA-256 only identifies the exact bytes.
- The download page describes the A56 with Android 15 / One UI 7. A phone on
  Android 17 / One UI 9 is **untested**.
- The knob descriptions in the catalog are our interpretation of names and help
  texts; the best values for the A56 can only be found with real photos.

## 7. Next steps

1. Get a "factory" settings file saved by the app on an A56 (fixes the value types).
2. Run `adb shell dumpsys media.camera` on an A56 with One UI 9 to confirm camera
   IDs, Camera2 hardware level and RAW support.
3. Decode the 18 "other instruction" knobs.
4. Write `configs/A56-*.xml` (main 50 MP with OIS, ultrawide 12 MP, front 12 MP)
   and compare photos against the Samsung camera app.
