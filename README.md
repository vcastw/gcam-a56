# GCam A56

**The best camera for the Samsung Galaxy A56 (SM-A566E) — free, open source and private.**

This project has two parts:

1. **[A56Cam](docs/a56cam.md)** — our own camera app, written from scratch. It uses the
   ideas that make Google Camera great (many photos mixed into one), with **no internet,
   no tracking, and only the camera permission**. ~84 KB. *Version 0.1: first test version.*
2. **Google Camera (GCam) mod guide** — how to use the BSG GCam mod on the A56, what is
   inside it, and how to make it private.

> **Is it finished?** Not yet. A56Cam works on a computer (all tests pass) but still
> needs testing on a real A56. See [Project status](#project-status).

---

## Part 1 — A56Cam (our app)

| | |
| --- | --- |
| Permissions | **Camera only** (no internet, no location, no accounts) |
| Size | ~84 KB |
| What it does | Takes 8 photos (15 at night), lines them up, mixes them to remove grain, then sharpens, brightens shadows and saves a JPEG |
| Knobs | Grain cleaning, color cleaning, sharpness, shadows, mid-tones, colors, burst size — like the GCam mod, "1.0 = normal" |

**Install:** open `A56Cam-0.1.0.apk` on your phone and tap **Install**. It does not
replace anything: it lives next to your other camera apps.

Everything about it — how it works, the knobs, the roadmap, how to build it:
**[A56Cam guide](docs/a56cam.md)**.

---

## Part 2 — the Google Camera mod

### The idea in one minute

Your phone has a good camera **sensor** (the tiny chip that catches light).
But a photo is not only the sensor. After you press the button, an app does a
lot of math on the picture: it removes grain, makes dark parts brighter, fixes
colors, and makes it sharp.

- The **Samsung camera app** does this math in one way.
- The **Google Camera app** (made for Google Pixel phones) does it in another way.
  Many people like Google's way better, especially at night and against the sun.

Google Camera is not made for Samsung phones, so people in the community make
**modified versions** (called **ports** or **mods**). This project uses one
of them, made by a developer known as **BSG**.

A mod has many knobs you can turn, like the knobs on a radio. A **settings file**
(also called an **XML** or **config**) is a saved list of knob positions. A good
settings file for your exact phone is what makes the photos really good.

**Our goal:** find the best knob positions for the Galaxy A56 and share them
with everyone.

---

### What you need

| Thing | Why |
| --- | --- |
| A Samsung Galaxy A56 5G (SM-A566E) | This project is only tested for this phone. |
| About 350 MB of free space | The app is big. |
| 10 minutes | To install and try it. |

You do **not** need to root your phone. You do **not** need a computer.

---

### How to use it

#### Step 1 — Download the app

1. On your phone, open this page:
   <https://gcambrasil.com.br/samsung/a56/>
2. Find **MGC_9.6.080_V42_scan3d.apk** (BSG GCam 9.6) and tap **Download**.

> **Safety tip (optional, for curious people):** every file has a "fingerprint"
> called a **SHA-256**. If even one tiny piece of the file changes, the
> fingerprint changes too. The file we studied has this fingerprint:
>
> `ca3dd15576431c9272eba93af309f3a640a14c4188c9a5a313e448a2d7c27c4f`
>
> If yours is the same, you have exactly the same file we studied.

#### Step 2 — Install it

1. Open the downloaded file (it ends in `.apk`).
2. Android may say it does not allow apps from "unknown sources".
   Tap **Settings** and turn on **Allow from this source**, then go back.
3. Tap **Install**.

> **Heads-up:** this app pretends to be Samsung's **3D Scanner** app (it uses the
> same name inside the phone). That trick helps it see all of the phone's
> cameras. Because of this, if you already have the real **3D Scanner** app, you
> must uninstall it first. The two cannot live together.

#### Step 3 — Open it and allow access

Open the new camera app. Say **Allow** to the camera, microphone, and photos
questions. Take one test photo.

> **Important:** this version was made for Android 15. The A56 can be on newer
> Android (for example Android 17 with One UI 9). It may work, but this has
> **not been tested yet**. If it closes by itself or shows errors, please tell us
> (see [Help us](#help-us)).

#### Step 4 — Load a settings file (when it is ready)

When the A56 settings file is ready, it will be in the [`configs/`](configs/) folder.
To use it:

1. Download the `.xml` file to your phone.
2. Put it in this folder (use the **My Files** app):
   **`Download/MGC_CONFIG/9.6.080/`**
   (create the folders if they do not exist)
3. Open the camera app, **double-tap the black area next to the shutter button**,
   pick the file, and tap **Restore**.

> Some websites say to use a folder named `GCam/Configs9`. **That is not the right
> folder for this version.** We checked inside the app: version 9.6.080 reads
> and saves settings in `Download/MGC_CONFIG/9.6.080/`.

---

### Privacy: switch off Google's telemetry

We checked the app for spying. **We found no spy code from the mod's author or from
unknown companies.** We did find Google's usual telemetry (usage statistics, crash
reports, remote settings), the same as in the real Google Camera.

All of it needs the internet, and the camera does not need the internet to take
photos. So the simple fix is:

1. Install a free firewall app: **RethinkDNS** or **NetGuard**.
2. Block **Wi-Fi and mobile data** for the camera app (named **3D Scanner** inside your phone).
3. In **Settings → Apps → the app → Permissions**, set **Location** to **Don't allow**.

Full details, and why we do not make a "cleaned" copy of the app:
[Privacy audit](docs/privacy-audit.md).

---

## Project status

| Step | Status |
| --- | --- |
| A56Cam 0.1: our own app, builds and passes all tests | ✅ Done — [A56Cam guide](docs/a56cam.md) |
| A56Cam tested on a real A56 | ⏳ Waiting for a tester |
| Look inside the GCam mod and write down what we found | ✅ Done — [technical analysis](docs/technical-analysis.md) |
| Make a list of every knob the mod can turn | ✅ Done (53 knobs) — [knob catalog](docs/knob-catalog.md) |
| Find where the app saves settings and what the file looks like | ✅ Done |
| Check the app for telemetry and spying | ✅ Done — [privacy audit](docs/privacy-audit.md) |
| Confirm with a firewall log on a real phone that nothing gets out | ⏳ Waiting for a tester |
| Get a "factory" settings file saved by the app on a real A56 | ⏳ Waiting for a tester |
| Make the A56 settings file (main, wide, and selfie cameras) | ⏳ Next |
| Test it with real photos (day, night, people, sunsets) | ⏳ Later |

---

## Help us

**Testing A56Cam (most helpful):**

1. Install A56Cam and take photos of the same scene with A56Cam and with the
   Samsung camera: daylight, indoors, at night, a face, and against the sun.
2. Open an [issue](https://github.com/vcastw/gcam-a56/issues) with the photos and tell us:
   did it open? Did all lens buttons work? How many seconds did a photo take?
   Which Android version do you have?

**Testing the GCam mod:**

1. Install the mod (Steps 1–3 of Part 2).
2. In the mod's settings, **save the config** as `factory` **without changing anything**.
3. Send the file it creates in `Download/MGC_CONFIG/9.6.080/` in an issue.
4. If you use a firewall (see Privacy), share its log of blocked connections.

---

## Learn more

- [A56Cam guide](docs/a56cam.md) — our own private camera app.
- [How it works (simple explanation)](docs/how-it-works.md) — what happens inside the app, with no hard words.
- [Knob catalog](docs/knob-catalog.md) — every setting the mod can change, and what it does.
- [Privacy audit](docs/privacy-audit.md) — what the app sends to the internet, and how to stop it.
- [Technical analysis](docs/technical-analysis.md) — the details, for people who like them.
- [For developers](docs/for-developers.md) — how to repeat our research on your own computer.

---

## What is in this repository (and what is not)

**In it:** our own camera app (A56Cam), explanations, our own small research tools, and (later) GCam settings files.

**Not in it:** the Google Camera app, or any part of it. Google Camera belongs to
Google and the mod belongs to its author (BSG). We only link to where you can
download it. This keeps the project honest and legal.

## License

Everything we wrote here uses the [MIT License](LICENSE): you can use it, copy it,
and change it for free. The Google Camera app and the BSG mod are **not** covered
by this license.
