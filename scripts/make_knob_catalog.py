"""Write docs/knob-catalog.md from the output of decode_patch_sites.py.

Usage: python3 -I make_knob_catalog.py evidence/patch_sites.json docs/knob-catalog.md

The descriptions below are ours. They are inferred from each knob's name and from
the mod's own help texts. They have NOT been confirmed with photos yet.
"""
import json
import sys

# GlobalGammaCorrection is stored as a 64-bit double in .rodata. Its 8 bytes
# (9a9999999999f93f) read as 1.6; the 4-byte view from the decoder is misleading.
OVERRIDES = {"GlobalGammaCorrection": {"kind": "data (double)", "value": 1.6}}

GROUPS = [
    ("Noise removal and sharpness",
     "Noise is the grainy \"sand\" you see in dark photos. These knobs decide how much "
     "of it to clean, and how sharp edges look. More cleaning = smoother but less detail.",
     {
         "LumaStrengthFactor": "How hard to clean grain in the light/dark (brightness) part of the photo.",
         "ChromaStrengthFactor": "How hard to clean colored speckles.",
         "LumaRevertFactor": "After cleaning, how much of the original detail to bring back.",
         "LumaOutlierThresholdFactor": "How different a dot must be before it counts as noise.",
         "SharpenStrengthFactor": "How sharp the edges get at the end.",
         "DehazeStrengthFactor": "How much fog/haze to remove (makes far things clearer).",
         "LumaDenoiseA": "Part A of the brightness-cleaning recipe.",
         "LumaDenoiseB": "Part B of the brightness-cleaning recipe.",
         "LumaDenoiseMultiplier": "Turns the whole brightness cleaning up or down.",
         "RejectedDenoiseMultiplier": "Extra cleaning for moving parts that could not be mixed.",
     }),
    ("The sensor's noise profile",
     "Every camera sensor makes its own kind of grain. These knobs describe that grain, "
     "so the app knows what to remove. This is where a phone-specific setup matters most.",
     {
         "LumaOffset": "Starting point of the brightness-grain profile.",
         "LumaScale": "How fast brightness grain grows when light is low.",
         "ChromaOffset": "Starting point of the color-grain profile.",
         "ChromaScale": "How fast color grain grows when light is low.",
         "LutNoiseA": "Part A of the noise lookup table.",
         "LutNoiseB": "Part B of the noise lookup table.",
         "LutNoiseFix": "Correction for the noise lookup table.",
         "ShotNoiseFactor": "How much grain comes from light itself (\"shot noise\").",
         "user_nm_pthcr_key": "Spot used when you load your own noise profile.",
     }),
    ("Brightness and tones",
     "How bright the photo looks, especially in shadows.",
     {
         "GlobalShadowBrightness": "How bright dark areas (shadows) become.",
         "GlobalLightingBrightness": "Overall brightness.",
         "GlobalGammaCorrection": "The brightness curve (changes mid-tones).",
         "BrightnessIntensity": "Final brightness boost.",
     }),
    ("Super Res Zoom (Sabre) and movement",
     "Sabre is Google's trick to get more detail by mixing photos that are shifted by your "
     "hand's tiny shakes. These knobs tune it and how it handles moving things.",
     {
         "DetailSabre": "How much fine detail Sabre keeps.",
         "FixDenoiseSabre": "Cleaning fix used inside Sabre.",
         "DenoiseGradientThresholdSabre": "Edge limit for Sabre's cleaning.",
         "SabreParamBetterColor": "Color tweak in Sabre.",
         "SabreParamBrigthtness": "Brightness tweak in Sabre.",
         "EnablePhotometricCorrection": "Makes all burst photos match in brightness before mixing.",
         "ExtraMotionRobustnessMotionThreshold_": "When to treat something as \"moving\" (avoids ghosts).",
         "MotionRobustnessBoostVarianceThreshold_": "When to be extra careful with moving things.",
     }),
    ("The photo burst (HDR+ and ZSL)",
     "HDR+ takes many fast photos and mixes them. These switches decide which photos are "
     "kept or thrown away. ZSL (\"zero shutter lag\") means photos are already being taken "
     "before you press the button, so there is no delay.",
     {
         "AllowFramestobeAdded1": "Lets more photos join the burst (part 1).",
         "AllowFramestobeAdded2": "Lets more photos join the burst (part 2).",
         "DisableCheckPayloadBaseFrameSize": "Skips a size check on the main photo of the burst.",
         "DisableDiscardDissimilarFrames": "Keeps photos even if they look too different from the main one.",
         "DisableDroppingUnderOverexposedFrame": "Keeps photos that are too dark or too bright.",
         "DisableDroppingWithLowScore": "Keeps photos that got a low quality score.",
         "DisableDroppingWithTETMismatch": "Keeps photos whose exposure does not match.",
         "UnlimitedZSLPayload": "Removes the limit on how many ZSL photos are used.",
         "SkipMetadataCheck": "Skips checking the camera's information tags.",
     }),
    ("Bright areas and lens flare",
     "Bright areas are the sky, lamps, the sun. Flare is the glow or ghost spots from strong light.",
     {
         "DisablePreservingHighlights_": "Turns off bright-area protection (spot 0).",
         "DisablePreservingHighlights1_": "Turns off bright-area protection (spot 1).",
         "DisablePreservingHighlights2_": "Turns off bright-area protection (spot 2).",
         "DisablePreservingHighlights3_": "Turns off bright-area protection (spot 3).",
         "DisableStrayLightSubtraction_": "Turns off flare removal (spot 0).",
         "DisableStrayLightSubtraction1_": "Turns off flare removal (spot 1).",
         "DisableStrayLightSubtraction2_": "Turns off flare removal (spot 2).",
         "HighLightFix1": "Bright-area fix (spot 1).",
         "HighLightFix2": "Bright-area fix (spot 2).",
         "HighLightFixZsl": "Bright-area fix for ZSL photos.",
     }),
    ("Portrait mode",
     "Portrait mode blurs the background behind a person.",
     {
         "ApplyPortraitMatting": "Cuts the person out from the background more carefully.",
         "PortraitRelightingOption": "Adds soft light on the face.",
         "PortraitUseOpenclDepth": "Uses the graphics chip to measure distance (depth).",
     }),
]

KIND_SIMPLE = [
    ("FMOV", "Number knob"),
    ("data", "Number knob"),
    ("B.cond", "On/Off switch"),
    ("CBZ", "On/Off switch"),
    ("TBZ", "On/Off switch"),
    ("BL", "On/Off switch"),
]


def simple_kind(kind):
    for prefix, label in KIND_SIMPLE:
        if kind.startswith(prefix):
            return label
    return "Not decoded yet"


def fmt(value):
    return "—" if value is None else f"{value:g}"


def main():
    rows_path, out_path = sys.argv[1:]
    rows = json.load(open(rows_path))
    for name, patch in OVERRIDES.items():
        rows[name].update(patch)
    listed = {k for _, _, d in GROUPS for k in d}
    missing = set(rows) ^ listed
    if missing:
        raise SystemExit(f"catalog and data disagree on: {sorted(missing)}")

    out = [
        "# Knob catalog — MGC 9.6.080 V42",
        "",
        "This page lists **every knob** the BSG mod can turn inside the camera's photo brain",
        "(`libgcastartup.so`). Not sure what a knob is? Read [How it works](how-it-works.md) first.",
        "",
        "## How to read the tables",
        "",
        "| Column | Meaning |",
        "| --- | --- |",
        "| **Name** | The knob's name. This is the name used in the settings (XML) file. |",
        "| **What it does** | Our simple explanation. It is a best guess from the name and the mod's help text; not yet tested with photos. |",
        "| **Kind** | *Number knob* = you set a number. *On/Off switch* = it turns a step on or off. *Not decoded yet* = we know where it is, not yet how it works. |",
        "| **Factory value** | The number Google put there. `1` usually means \"normal\". `—` means it is a switch or not decoded yet. |",
        "| **Spot** | The exact place (address) inside the brain file. Only for nerds. |",
        "",
        "> These spots are only right for this exact app file",
        "> (fingerprint `ca3dd155…7c27c4f`). A different version of the app has different spots.",
        "",
        f"Total: **{len(rows)} knobs**. Made by `scripts/make_knob_catalog.py`.",
        "",
    ]
    for title, intro, descs in GROUPS:
        out += [f"## {title}", "", intro, "",
                "| Name | What it does | Kind | Factory value | Spot |",
                "| --- | --- | --- | --- | --- |"]
        for name, text in descs.items():
            r = rows[name]
            out.append(f"| `{name}` | {text} | {simple_kind(r['kind'])} | {fmt(r['value'])} "
                       f"| `{r['address']}` ({r['kind']}) |")
        out.append("")
    out += [
        "## Other settings with help text",
        "",
        "These are in the mod's menu but are not \"spots\" in the brain file:",
        "",
        "- `OverrideSharpenMaxDetail`, `OverrideSharpenPolysharpAlpha`, `OverrideSharpenPolysharpD`,",
        "  `OverrideSharpenPolysharpSigma`: fine control of the sharpening curve.",
        "- `ses_p_id_*`, `ses_30fps_id_key`, `ses_60fps_id_key`: video stabilization IDs. The mod only",
        "  suggests values for Snapdragon, Xiaomi, Realme and OnePlus phones — **none for the Exynos chip** in the A56.",
        "- `lens_wl_key` / `lens_bl_key`: lists of cameras (lenses) to allow or hide.",
        "",
    ]
    with open(out_path, "w", encoding="utf-8") as f:
        f.write("\n".join(out))
    print(f"{len(rows)} knobs -> {out_path}")


if __name__ == "__main__":
    main()
