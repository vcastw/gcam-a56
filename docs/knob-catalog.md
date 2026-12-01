# Knob catalog — MGC 9.6.080 V42

This page lists **every knob** the BSG mod can turn inside the camera's photo brain
(`libgcastartup.so`). Not sure what a knob is? Read [How it works](how-it-works.md) first.

## How to read the tables

| Column | Meaning |
| --- | --- |
| **Name** | The knob's name. This is the name used in the settings (XML) file. |
| **What it does** | Our simple explanation. It is a best guess from the name and the mod's help text; not yet tested with photos. |
| **Kind** | *Number knob* = you set a number. *On/Off switch* = it turns a step on or off. *Not decoded yet* = we know where it is, not yet how it works. |
| **Factory value** | The number Google put there. `1` usually means "normal". `—` means it is a switch or not decoded yet. |
| **Spot** | The exact place (address) inside the brain file. Only for nerds. |

> These spots are only right for this exact app file
> (fingerprint `ca3dd155…7c27c4f`). A different version of the app has different spots.

Total: **53 knobs**. Made by `scripts/make_knob_catalog.py`.

## Noise removal and sharpness

Noise is the grainy "sand" you see in dark photos. These knobs decide how much of it to clean, and how sharp edges look. More cleaning = smoother but less detail.

| Name | What it does | Kind | Factory value | Spot |
| --- | --- | --- | --- | --- |
| `LumaStrengthFactor` | How hard to clean grain in the light/dark (brightness) part of the photo. | Number knob | 1 | `0x33E4AA8` (FMOV V0.4S, #imm) |
| `ChromaStrengthFactor` | How hard to clean colored speckles. | Number knob | 1 | `0x33E4C70` (FMOV V0.4S, #imm) |
| `LumaRevertFactor` | After cleaning, how much of the original detail to bring back. | Number knob | 1 | `0x33E4BD8` (FMOV V0.4S, #imm) |
| `LumaOutlierThresholdFactor` | How different a dot must be before it counts as noise. | Number knob | 1 | `0x33E4B40` (FMOV V0.4S, #imm) |
| `SharpenStrengthFactor` | How sharp the edges get at the end. | Number knob | 1 | `0x33E4690` (FMOV V0.2S, #imm) |
| `DehazeStrengthFactor` | How much fog/haze to remove (makes far things clearer). | Not decoded yet | — | `0x33E4E2C` (other instruction) |
| `LumaDenoiseA` | Part A of the brightness-cleaning recipe. | Number knob | 1 | `0x5E9DFE4` (FMOV S1, #imm) |
| `LumaDenoiseB` | Part B of the brightness-cleaning recipe. | Number knob | -1 | `0x5E9DFEC` (FMOV S2, #imm) |
| `LumaDenoiseMultiplier` | Turns the whole brightness cleaning up or down. | Not decoded yet | — | `0x5E9E060` (other instruction) |
| `RejectedDenoiseMultiplier` | Extra cleaning for moving parts that could not be mixed. | Not decoded yet | — | `0x3622DDC` (other instruction) |

## The sensor's noise profile

Every camera sensor makes its own kind of grain. These knobs describe that grain, so the app knows what to remove. This is where a phone-specific setup matters most.

| Name | What it does | Kind | Factory value | Spot |
| --- | --- | --- | --- | --- |
| `LumaOffset` | Starting point of the brightness-grain profile. | Number knob | 1 | `0x5E97948` (FMOV S0, #imm) |
| `LumaScale` | How fast brightness grain grows when light is low. | Number knob | 1 | `0x5E97AD4` (FMOV S1, #imm) |
| `ChromaOffset` | Starting point of the color-grain profile. | Number knob | 1 | `0x5E98068` (FMOV S1, #imm) |
| `ChromaScale` | How fast color grain grows when light is low. | Number knob | 1 | `0x5E99478` (FMOV S1, #imm) |
| `LutNoiseA` | Part A of the noise lookup table. | Number knob | 0.5 | `0x5E4942C` (FMOV S9, #imm) |
| `LutNoiseB` | Part B of the noise lookup table. | Number knob | -2 | `0x5E49430` (FMOV S10, #imm) |
| `LutNoiseFix` | Correction for the noise lookup table. | Not decoded yet | — | `0x5E49468` (other instruction) |
| `ShotNoiseFactor` | How much grain comes from light itself ("shot noise"). | Not decoded yet | — | `0x5E995CC` (other instruction) |
| `user_nm_pthcr_key` | Spot used when you load your own noise profile. | Not decoded yet | — | `0x32D5664` (other instruction) |

## Brightness and tones

How bright the photo looks, especially in shadows.

| Name | What it does | Kind | Factory value | Spot |
| --- | --- | --- | --- | --- |
| `GlobalShadowBrightness` | How bright dark areas (shadows) become. | Number knob | 1.67 | `0x06ADF5C` (data (float)) |
| `GlobalLightingBrightness` | Overall brightness. | Number knob | 1 | `0x06ADF58` (data (float)) |
| `GlobalGammaCorrection` | The brightness curve (changes mid-tones). | Number knob | 1.6 | `0x06AE8C8` (data (double)) |
| `BrightnessIntensity` | Final brightness boost. | Number knob | 1 | `0x5A9F9B8` (FMOV V1.4S, #imm) |

## Super Res Zoom (Sabre) and movement

Sabre is Google's trick to get more detail by mixing photos that are shifted by your hand's tiny shakes. These knobs tune it and how it handles moving things.

| Name | What it does | Kind | Factory value | Spot |
| --- | --- | --- | --- | --- |
| `DetailSabre` | How much fine detail Sabre keeps. | Not decoded yet | — | `0x30C4068` (other instruction) |
| `FixDenoiseSabre` | Cleaning fix used inside Sabre. | Not decoded yet | — | `0x2C0C884` (other instruction) |
| `DenoiseGradientThresholdSabre` | Edge limit for Sabre's cleaning. | Not decoded yet | — | `0x2C0C65C` (other instruction) |
| `SabreParamBetterColor` | Color tweak in Sabre. | Not decoded yet | — | `0x4A4DBF8` (other instruction) |
| `SabreParamBrigthtness` | Brightness tweak in Sabre. | Not decoded yet | — | `0x30C3F20` (other instruction) |
| `EnablePhotometricCorrection` | Makes all burst photos match in brightness before mixing. | Not decoded yet | — | `0x2C0C958` (other instruction) |
| `ExtraMotionRobustnessMotionThreshold_` | When to treat something as "moving" (avoids ghosts). | Not decoded yet | — | `0x2C0C910` (other instruction) |
| `MotionRobustnessBoostVarianceThreshold_` | When to be extra careful with moving things. | Not decoded yet | — | `0x2C0C8F8` (other instruction) |

## The photo burst (HDR+ and ZSL)

HDR+ takes many fast photos and mixes them. These switches decide which photos are kept or thrown away. ZSL ("zero shutter lag") means photos are already being taken before you press the button, so there is no delay.

| Name | What it does | Kind | Factory value | Spot |
| --- | --- | --- | --- | --- |
| `AllowFramestobeAdded1` | Lets more photos join the burst (part 1). | On/Off switch | — | `0x32D3F30` (B.cond (conditional jump)) |
| `AllowFramestobeAdded2` | Lets more photos join the burst (part 2). | On/Off switch | — | `0x32D3F44` (B.cond (conditional jump)) |
| `DisableCheckPayloadBaseFrameSize` | Skips a size check on the main photo of the burst. | On/Off switch | — | `0x32FDE18` (TBZ/TBNZ (jump on bit)) |
| `DisableDiscardDissimilarFrames` | Keeps photos even if they look too different from the main one. | On/Off switch | — | `0x32FDE24` (CBZ/CBNZ (jump if zero)) |
| `DisableDroppingUnderOverexposedFrame` | Keeps photos that are too dark or too bright. | On/Off switch | — | `0x33063B4` (CBZ/CBNZ (jump if zero)) |
| `DisableDroppingWithLowScore` | Keeps photos that got a low quality score. | On/Off switch | — | `0x32FE104` (BL (function call)) |
| `DisableDroppingWithTETMismatch` | Keeps photos whose exposure does not match. | On/Off switch | — | `0x32FDE40` (BL (function call)) |
| `UnlimitedZSLPayload` | Removes the limit on how many ZSL photos are used. | Not decoded yet | — | `0x32FE0B8` (other instruction) |
| `SkipMetadataCheck` | Skips checking the camera's information tags. | Not decoded yet | — | `0x32D47A0` (other instruction) |

## Bright areas and lens flare

Bright areas are the sky, lamps, the sun. Flare is the glow or ghost spots from strong light.

| Name | What it does | Kind | Factory value | Spot |
| --- | --- | --- | --- | --- |
| `DisablePreservingHighlights_` | Turns off bright-area protection (spot 0). | On/Off switch | — | `0x4E111F4` (B.cond (conditional jump)) |
| `DisablePreservingHighlights1_` | Turns off bright-area protection (spot 1). | On/Off switch | — | `0x4E11218` (B.cond (conditional jump)) |
| `DisablePreservingHighlights2_` | Turns off bright-area protection (spot 2). | On/Off switch | — | `0x5A87E64` (B.cond (conditional jump)) |
| `DisablePreservingHighlights3_` | Turns off bright-area protection (spot 3). | On/Off switch | — | `0x5A87E88` (B.cond (conditional jump)) |
| `DisableStrayLightSubtraction_` | Turns off flare removal (spot 0). | On/Off switch | — | `0x46E9BA0` (B.cond (conditional jump)) |
| `DisableStrayLightSubtraction1_` | Turns off flare removal (spot 1). | On/Off switch | — | `0x46ECAAC` (B.cond (conditional jump)) |
| `DisableStrayLightSubtraction2_` | Turns off flare removal (spot 2). | On/Off switch | — | `0x4B93F50` (B.cond (conditional jump)) |
| `HighLightFix1` | Bright-area fix (spot 1). | On/Off switch | — | `0x5A89C9C` (TBZ/TBNZ (jump on bit)) |
| `HighLightFix2` | Bright-area fix (spot 2). | On/Off switch | — | `0x32D47AC` (TBZ/TBNZ (jump on bit)) |
| `HighLightFixZsl` | Bright-area fix for ZSL photos. | On/Off switch | — | `0x32D3E90` (TBZ/TBNZ (jump on bit)) |

## Portrait mode

Portrait mode blurs the background behind a person.

| Name | What it does | Kind | Factory value | Spot |
| --- | --- | --- | --- | --- |
| `ApplyPortraitMatting` | Cuts the person out from the background more carefully. | Not decoded yet | — | `0x32B29BC` (other instruction) |
| `PortraitRelightingOption` | Adds soft light on the face. | On/Off switch | — | `0x32B2968` (CBZ/CBNZ (jump if zero)) |
| `PortraitUseOpenclDepth` | Uses the graphics chip to measure distance (depth). | Not decoded yet | — | `0x32B29F4` (other instruction) |

## Other settings with help text

These are in the mod's menu but are not "spots" in the brain file:

- `OverrideSharpenMaxDetail`, `OverrideSharpenPolysharpAlpha`, `OverrideSharpenPolysharpD`,
  `OverrideSharpenPolysharpSigma`: fine control of the sharpening curve.
- `ses_p_id_*`, `ses_30fps_id_key`, `ses_60fps_id_key`: video stabilization IDs. The mod only
  suggests values for Snapdragon, Xiaomi, Realme and OnePlus phones — **none for the Exynos chip** in the A56.
- `lens_wl_key` / `lens_bl_key`: lists of cameras (lenses) to allow or hide.
