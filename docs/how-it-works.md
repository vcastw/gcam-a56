# How it works (simple explanation)

No hard words here. If you see a word in **bold**, it is explained right there.

---

## 1. What happens when you take a photo

Imagine you want to take a picture of your room at night. It is dark, so the
camera has a problem: if it waits a long time to catch light, the picture gets
blurry (your hand shakes). If it is fast, the picture is dark and full of little
colored dots called **noise** (it looks like sand on the photo).

Google Camera uses a smart trick called **HDR+**:

1. When you press the button, it does not take **one** photo. It takes a quick
   **burst** of many photos (like 8 or 15), each one very fast.
2. It lines them all up perfectly, like stacking sheets of paper.
3. It mixes them together. The real picture is the same in every photo, but the
   noise is different each time, so mixing makes the noise go away.
4. Then it brightens the dark parts, keeps the bright sky from turning all white,
   fixes the colors, and makes edges sharp.

The result: a clean, bright photo, even at night. **Night Sight** is the same
idea with even more photos and more time.

## 2. Where the "math" lives

Inside the app there is one big file that does all of this math. It is called
`libgcastartup.so` and it is about **150 MB** — bigger than most whole apps!
Think of it as the app's **brain for photos**.

## 3. What the mod (BSG) adds

Google made that brain for Pixel phones. It has numbers built in, like
"remove this much noise" or "make shadows this bright". Those numbers are right
for a Pixel camera, but not always right for a Samsung camera.

The BSG mod adds a menu with **knobs**. Each knob is linked to one exact spot
inside the brain file. When you turn a knob, the mod **changes the number at that
spot**, so the brain does the math a little differently.

There are two kinds of knobs:

| Kind | Like… | Example |
| --- | --- | --- |
| **Number knob** | the volume on a radio | "How much noise to remove: 1.0" → you can make it 0.8 (keep more detail) or 1.5 (smoother) |
| **On/Off switch** | a light switch | "Throw away blurry photos from the burst: ON/OFF" |

We found **53 knobs** and wrote them all down, with their factory value, in the
[knob catalog](knob-catalog.md).

## 4. What a settings file (XML) is

Turning 53 knobs by hand is a lot of work. So the app can **save** all knob
positions into one file, and **load** them later. That file is the **XML** (or
**config**). It is just a text list, like:

```
noise removal  = 1.2
shadow brightness = 1.8
throw away blurry photos = OFF
```

(The real file uses computer-style names, but that is the idea.)

If someone finds great knob positions for the Galaxy A56, they can share the XML,
and everyone with an A56 gets the same great photos in 10 seconds.

**We found where this app keeps those files:** `Download/MGC_CONFIG/9.6.080/` on
your phone.

## 5. Why the app is called "3D Scanner" inside your phone

Samsung phones have several cameras (main, wide, selfie, macro). Samsung only
lets **some of its own apps** use all of them. Normal apps may only see one or two.

The mod uses the inside name of Samsung's **3D Scanner** app
(`com.samsung.android.scan3d`). The phone thinks it is a Samsung app, so it shows
it all cameras. That is why you cannot have the real 3D Scanner installed at the
same time: two apps cannot share the same name.

## 6. How we found all this (without breaking anything)

We used a tool called **REA** ("Reverse Engineer Anything"). **Reverse
engineering** means looking at something that is already built to understand how
it works — like opening a toy to see the gears, but without breaking it.

We **never ran** the app on our computer. We only **read** it:

1. We listed every file inside the app (it is really a zip file with ~2,600 files).
2. We read its "ID card" (the **manifest**): its name, version, and what it asks
   permission for.
3. We searched its code for the menu knobs and found the list that links each
   knob to a spot in the brain file.
4. We opened the brain file at each spot and read the number that is there from
   the factory.

Every step is written down in the [technical analysis](technical-analysis.md), so
anyone can check our work.

## 7. What is still unknown

- We have not tested this app on Android 17 yet.
- For 18 of the 53 knobs, we know **where** they are but not yet exactly **what number**
  they hold (they are written in a more complicated way).
- The best knob positions for the A56 must be found with **real photos**. Reading
  code tells us what each knob does, but only testing tells us which positions look best.
