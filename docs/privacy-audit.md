# Privacy audit — is the app spying on me?

**Short answer:** we did not find any spy code from the mod's author (BSG) or from
unknown companies. We did find the normal **Google telemetry** that the real Google
Camera has. All of it needs the internet, so you can switch all of it off by
**blocking the app's internet** (see [What you can do](#what-you-can-do)). The camera
works fine offline.

How we checked: we read the app file without running it (see
[technical analysis](technical-analysis.md)). We listed every internet address, every
background part, and every permission. Labels used below:
**Seen** = read directly in the file. **Guess** = our interpretation.

---

## 1. Words first

- **Telemetry** = the app sending reports about how you use it (which buttons, crashes,
  speed) back to its maker. It is not your photos, but it is still data about you.
- **Permission** = something the app must ask Android before using (camera, location…).
- **Background service** = a part of the app that can run when you are not looking at it.

## 2. Internet addresses found in the app (Seen)

We searched all the code and all 22 native libraries for web addresses.

| Address | What it is |
| --- | --- |
| `ssl.google-analytics.com`, `www.google-analytics.com` | **Google Analytics** (usage statistics). Telemetry. |
| `play.google.com` | Google Play links (app page, updates). |
| `support.google.com`, `goo.gl`, `goo.gle` | Help pages and short links. |
| `www.gstatic.com`, `fonts.gstatic.com` | Google files and fonts. |
| `ns.adobe.com`, `iptc.org`, `purl.org`, `www.w3.org`, … | **Not real connections.** These are names written *inside* photo files (photo metadata standards). |
| `www.tensorflow.org`, `android.googlesource.com`, `github.com` | **Not real connections.** Text left inside code libraries (comments, error messages). |

**No address belonging to BSG, to a Brazilian site, to ad networks, or to unknown
servers was found.** (Seen, within the text we could read. Code can also build an
address piece by piece; we cannot fully rule that out by reading alone.)

## 3. Telemetry and "phone home" parts (Seen; roles are Guesses from names)

| Part inside the app | What it does |
| --- | --- |
| `com.google.android.gms.analytics.*` (3 parts, **enabled**) | Google Analytics: sends usage statistics. |
| `primes` (`LifeboatReceiver`, Clearcut transmitter) | Google "Primes": sends speed and memory reports. |
| `SilentFeedbackService` | Sends crash reports to Google without asking. |
| `phenotype.*` (3 parts) | Downloads settings from Google's servers that can turn features on/off remotely. |
| `sideline.*` (`SidelineInstallerService`, job and receiver) + permission `INSTALL_PACKAGE_UPDATES` | Downloads and installs extra pieces. Runs again after updates and reboots. |
| `MetricsProvider`, `DebugContentProvider`, `DbDebugDumper` | Debug and metrics data. Marked "exported", so other apps on the phone can ask for it. |
| Survey and "update available" timers (`pref_last_*_survey_*`, `pref_last_available_update_*`) | Shows Google surveys and update reminders. |

All of these need the **internet** to send anything out.

## 4. Permissions the app asks for

You can say **No** to many of these in **Settings → Apps → (the app) → Permissions**.

| Permission | Needed for photos? | What happens if you say No |
| --- | --- | --- |
| Camera | **Yes** | The app cannot work. |
| Microphone | Only for video sound | Videos have no sound. |
| Photos and videos / Files | **Yes** (to save and show photos) | Photos may not save or show in the gallery. |
| Location (precise and approximate) | **No** | Photos will not have the place where they were taken. |
| Notifications | No | You do not get its notifications. |
| Nearby devices (NFC) | No | Nothing important for photos. |
| Internet, network state, Wi-Fi state | **No** | Cannot be switched off in Settings — use a firewall app (below). |
| Accounts (`USE_CREDENTIALS`), Google services (`READ_GSERVICES`), sync | No | Not shown as a switch in Settings. |
| Install package updates | No | Not shown as a switch. Blocked if internet is blocked. |
| Run at startup (`RECEIVE_BOOT_COMPLETED`) | No | Not shown as a switch. |

## 5. Things that look scary but are normal (Seen)

- **List of chat apps** (WhatsApp, Instagram, Telegram, …) inside the code: this is
  the list for the **Share** button, so the app can show those apps first. It does not
  read your chats.
- **`librampatcher.so` and `com.RamPatcher`**: this is how the mod turns its knobs
  (it changes numbers in the photo brain while the app runs). See [How it works](how-it-works.md).
- **`libpairipcore.so` / `com.pairip.*`**: Google's app protection (**PairIP**). It
  checks that the app was not changed.

## 6. Why we do not ship a "cleaned" version of the app

We thought about making our own copy of the app with the telemetry parts cut out.
We decided **not** to, because:

1. **The app protects itself.** PairIP includes a signature check
   (`com.pairip.SignatureCheck`). A changed app must be signed again with a new key,
   so the check will very likely stop it from starting. Getting around that would mean
   breaking a protection system, and this project does not do that.
2. **It is not ours to share.** The app belongs to Google, and the mod to BSG. This
   project only shares its own work.
3. **Blocking internet is stronger anyway.** Cutting out parts only removes what we
   found. Blocking the internet stops **everything**, even things we could not see.
   And you can **check** it yourself, because the firewall app shows every attempt.

## What you can do

These steps take about 5 minutes and do not change the app at all.

1. **Install a firewall app** that works without root. Two good, free, open-source
   choices: **RethinkDNS** or **NetGuard** (both in the Play Store).
2. In the firewall, **block both Wi-Fi and mobile data** for the camera app. Inside your
   phone it is named **3D Scanner** or `com.samsung.android.scan3d`.
3. In **Settings → Apps → (the app) → Permissions**, set **Location** to **Don't allow**.
   Also say No to **Notifications** and **Nearby devices**.
4. Do **not** sign in to any Google account inside the app.
5. **Check it:** use the camera for a day, then open the firewall's **log**. Every
   time the app tried to go online, you will see it there, blocked. Please share
   what you see in an [issue](https://github.com/vcastw/gcam-a56/issues). That turns
   our "Guess" into "Seen".

What still works offline: photos, Night Sight, portrait, video, and loading settings
(XML) files. What stops working: Google Lens style online features, help pages,
surveys, and update checks. The photo processing is done on your phone either way.

## Limits

- We only **read** the file. We did not watch it run, so this is not proof of what it
  does at runtime. The firewall log (step 5) is the way to check that.
- An app can hide addresses by building them from pieces. We found no sign of that,
  but reading alone cannot fully rule it out. Blocking the internet covers this case too.
