# A56Cam — our own camera app

A56Cam is a **new camera app, written from scratch** for the Galaxy A56. It uses the
same *ideas* that make Google Camera good (taking many photos and mixing them), but
**none of Google's or BSG's code, libraries or AI models**. That is why it can be free,
open source, and 100% private.

> **Version 0.1 — first test version.** It builds and passes its tests on a computer,
> but it has **not been tested on a real A56 yet**. Expect bugs. Photo quality is not yet
> at Google Camera's level: Google has spent years tuning theirs. Your test photos are
> what will make it better (see [Help us](../README.md#help-us)).

---

## Privacy: what A56Cam can and cannot do

| | A56Cam | Google Camera mod |
| --- | --- | --- |
| Internet | **Impossible.** The app does not have the internet permission, so Android blocks every connection. | Yes (Google Analytics, crash reports, remote settings) |
| Permissions it asks for | **Camera only** | Camera, microphone, location, files, accounts, NFC and more |
| Location in photos | Never | If allowed |
| Runs in the background | Never | Yes (at startup, after updates) |
| Cloud backup of its settings | Off | — |
| Other companies' code inside | **None** (only Android itself and the Kotlin language) | Many Google libraries |
| App size | **~84 KB** | ~340 MB |

You can check the permission list yourself: on the phone, open
**Settings → Apps → A56Cam → Permissions**. You will only see **Camera**.
On a computer, run `scripts/check-permissions.sh` on the APK.

Photos are saved in **Pictures/A56Cam**. Android lets an app add its own photos there
without asking for storage permission.

---

## How to install

1. Get the file `A56Cam-0.1.0.apk` (from the project's releases, or build it yourself
   — see [Building](#building-it-yourself)).
2. Open it on the phone. If Android asks, allow installing from this source.
3. Tap **Install**, then open **A56Cam** and allow the camera.

A56Cam has its own name inside the phone (`io.github.vcastw.a56cam`), so it can live
next to the Samsung camera, the Google Camera mod and the 3D Scanner app.

## How to use

- **Big white button** = take a photo. **Hold the phone still** until it says *Saved*.
  It takes several photos very fast and then mixes them, which takes a few seconds.
- **Lens buttons** (`0.6x`, `1x`, `2x`, `Selfie`) = choose the camera. The exact
  buttons depend on what the phone lets apps use.
- **⚙ button** = settings (the "knobs"). Every factor knob uses **1.0 = normal**,
  just like the knobs in the Google Camera mod.
- In the dark, it takes more photos automatically (**night mode**). The screen tells you.

---

## How it works (simple version)

When you press the button, A56Cam does this:

1. **Locks** brightness and color, so all the photos look the same.
2. Takes a **burst**: 8 photos (15 in the dark), each about 12 megapixels.
3. **Lines them up.** Your hand moves a tiny bit between photos. The app finds how far
   each small square of each photo moved: first roughly on a tiny version of the
   picture, then more exactly on bigger versions.
4. **Mixes them.** For each square, if it matches the first photo (only grain is
   different), it is mixed in. If something moved there (a person walking, a car), that
   square is left out, so you do not get **ghosts**. Mixing 8 photos makes the grain
   about 2.8 times smaller.
5. **Finishes the photo:** cleans the last bits of grain while keeping edges, softens
   colored speckles, sharpens edges (but not grain), brightens shadows, and sets the
   colors.
6. **Turns** the photo the right way up and **saves** it as a JPEG.

The photos are mixed **while they arrive**, so only two photos need to be in memory at
once.

### Where the ideas come from

| A56Cam part | Inspired by | Public source |
| --- | --- | --- |
| Burst, align, robust merge | Google HDR+ | Hasinoff et al., *"Burst photography for high dynamic range and low-light imaging on mobile cameras"*, SIGGRAPH Asia 2016 |
| More photos in the dark | Google Night Sight | Liba et al., *"Handheld Mobile Photography in Very Low Light"*, SIGGRAPH Asia 2019 |
| Knobs with "1.0 = normal" (grain cleaning, color cleaning, sharpness, shadows, gamma…) | The Google Camera mod's lib patcher | Our own [knob catalog](knob-catalog.md) |

The code itself is our own and much simpler than Google's.

## The knobs

| Knob | What it does | Default |
| --- | --- | --- |
| Photos per burst | More = less grain, but slower | 8 |
| Photos per burst at night | Used when it is dark | 15 |
| Night starts at ISO | Lower = night mode is used more often | 800 |
| Merge strength | Higher = mixes more (cleaner). Lower = fewer ghosts of moving things | 1.0 |
| Grain cleaning | Cleans brightness grain left after mixing | 1.0 |
| Color speckle cleaning | Cleans colored dots | 1.0 |
| Sharpness | How crisp edges look | 1.0 |
| Shadow brightness | How much dark areas are brightened | 1.0 |
| Mid-tones | Above 1 = brighter mid-tones | 1.0 |
| Color strength | 1 = natural | 1.0 |
| JPEG quality | Higher = bigger files, more detail | 95 |
| Phone's own noise reduction | Lets Samsung's filter run on each photo before our mix | Off |

---

## What is missing (roadmap)

- [ ] Test on a real A56 (Android 17 / One UI 9) and fix what breaks.
- [ ] Tap to focus, and exposure (+/-) control.
- [ ] Work from the **RAW** sensor data instead of processed photos (more detail and
      dynamic range — this is what Google Camera does).
- [ ] Better tone mapping for sunsets and backlight (HDR).
- [ ] Super-resolution zoom (mixing shifted photos to get more detail when zooming).
- [ ] Portrait mode (background blur).
- [ ] Video.
- [ ] Faster processing on the graphics chip (GPU).
- [ ] Save photo info (EXIF: date, ISO, exposure).
- [ ] Import/export knob settings as a file.

## Building it yourself

You need Java 17 or newer and the Android SDK (`ANDROID_HOME` set). From the project folder:

```bash
./gradlew testDebugUnitTest assembleRelease
```

```bash
scripts/check-permissions.sh app/build/outputs/apk/release/app-release.apk
```

The APK is in `app/build/outputs/apk/release/`. For now it is signed with a
development key, which is fine for installing on your own phone.

## Code map

| Folder | What is inside |
| --- | --- |
| `app/src/main/java/.../pipeline/` | The photo "brain": align, merge, finish, rotate. Pure Kotlin, tested on a computer. |
| `app/src/main/java/.../camera/` | Talking to the phone's cameras (Camera2). |
| `app/src/main/java/.../storage/` | Saving JPEG photos. |
| `app/src/main/java/.../ui/` | The camera screen and the settings screen. |
| `app/src/test/` | Tests with fake noisy photos: alignment, noise drop, no ghosts, tone curve, rotation. |
