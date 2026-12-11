<p align="center">
  <img src="docs/logo.png" alt="MEGA Untis" width="140"/>
</p>

<h1 align="center">MEGA Untis</h1>

<p align="center">
  <b>🇬🇧 English</b> · <a href="README.de.md">🇩🇪 Deutsch</a>
</p>

<p align="center">
  <b>Your timetable, homework, exams and grades – beautiful, fast and clear.</b><br/>
  An Android app (with a Wear OS watch app) for WebUntis.
</p>

<p align="center">
  <a href="../../releases/latest"><img src="https://img.shields.io/github/v/release/consti75/BetterUntis?label=Latest%20version&style=for-the-badge&color=7C3AED" alt="Latest version"/></a>
  <img src="https://img.shields.io/badge/Android-6%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 6+"/>
  <img src="https://img.shields.io/badge/Wear%20OS-watch%20app-4285F4?style=for-the-badge&logo=wearos&logoColor=white" alt="Wear OS"/>
  <img src="https://img.shields.io/badge/License-GPLv3-blue?style=for-the-badge" alt="GPLv3"/>
  <a href="https://ko-fi.com/consti75"><img src="https://img.shields.io/badge/Support-Ko--fi-FF5E5B?style=for-the-badge&logo=kofi&logoColor=white" alt="Support on Ko-fi"/></a>
</p>

> **Based on [BetterUntis](https://github.com/SapuSeven/BetterUntis) by [SapuSeven](https://github.com/SapuSeven).**
> MEGA Untis is a fork of BetterUntis and, like the original, is licensed under the
> [GNU General Public License v3.0](LICENSE). Many thanks to SapuSeven and all
> BetterUntis contributors!
>
> This is a private project and is not affiliated with Untis GmbH or the original
> BetterUntis project. Please do **not** report issues with this app to the original project.

## Screenshots

<p align="center">
  <img src="docs/screenshots/en-1-timetable.png" width="200" alt=""/>
  <img src="docs/screenshots/en-2-homework.png" width="200" alt=""/>
  <img src="docs/screenshots/en-3-exams.png" width="200" alt=""/>
  <img src="docs/screenshots/en-4-grades.png" width="200" alt=""/>
</p>
<p align="center">
  <img src="docs/screenshots/en-5-absences.png" width="200" alt=""/>
  <img src="docs/screenshots/en-6-more.png" width="200" alt=""/>
  <img src="docs/screenshots/en-7-dark.png" width="200" alt=""/>
</p>
<p align="center"><sub>All screenshots come from the built-in demo mode – invented school, invented student, no real data.</sub></p>

## Features

### 📅 Timetable
- Modern design with a floating glass bar, week view and zoom
- **Glass look everywhere** (experimental): frosted glass cards with a light edge on vivid colour glows in the tone of your theme – across the whole app, light and dark
- **Adjustable glass look:** match the app theme, match the timetable, colourful, own colours or plain – plus colour strength, opacity, blur, light edge and tinted glass, with live preview (ideas from the glass menus in Morphe for YouTube/YouTube Music)
- **Pop-ups and pickers in the new design:** with the glass look every pop-up becomes a glass pane with a blurred background (Android 12+); the class/teacher/room picker has a search field, tiles and lists timetables you can't open separately with a lock
- **Clearer settings:** design settings split into sub-pages (Glass look, Lesson colours, Background & holidays, Size & font), all groups shown as cards
- **Now / Next lesson** as boxes at the top (or highlighted in the timetable – switchable), with a small **"12 min left" / "in 5 min"**
- **Own notes per lesson:** tap a lesson → "My note", optionally with a reminder the evening before, in the morning or shortly before the lesson; lessons with a note get a small yellow mark
- **Holiday countdown:** "Christmas holidays in 9 school days", during holidays "school starts again in 5 days"
- Substitutions, room changes, cancellations, missing teachers and exams highlighted in colour
- Lesson details with lesson topic, homework and clickable links
- Custom colours and images per subject, colour presets ("per subject" / "single colour" / **"transparent"**)
- **Big colour picker:** 20 hues with 9 shades each or any colour from the full spectrum; 15 subject palettes (e.g. Forest, Rainbow, Night, Retro)
- **See-through colours:** presets "Glass light", "Glass dark", "Pastel transparent", "Neon transparent" and an opacity slider for subject and status colours
- **Hide subjects** you don't take (e.g. another religion or language)
- Holidays and days of absence highlighted in the timetable
- Real-time mode: get a notification as soon as your timetable changes – optionally **on Wi-Fi only**
- **Alerts for new messages, homework and exams:** the app checks in the background (every 30 minutes to 4 hours, only with internet) and only reports what is new
- **Wake-up alarm** before the first lesson that actually takes place (if the 1st lesson is cancelled, it rings later)
- Home screen **widgets**

### 🏠 Homework
- Sorted by due date, with subject and teacher
- **Check off** homework yourself (stored only on your phone)
- Small house icon on lessons with homework (colour adjustable)
- Reminders, e.g. 1 day before at 6 pm

### 📝 Exams & grades
- All exams with a countdown – **entered by the teacher** or **added by yourself**
- Enter **grades** per subject: oral, vocabulary test, short test, presentation, written exam
- Main and minor subjects are detected (main subject 50/50, minor subject 70 % oral / 30 % written)
- Average per subject, distribution, expected report grade and overall average
- **Grade calculator "What do I need?":** choose your target grade and see which grade you need in the next test – plus "what if" for every grade
- Separate **exam reminders**, switchable independently of homework reminders

### 🛏️ Absences
- All absences of the school year: excused, unexcused, pending
- Late arrivals in **minutes** and converted into lessons (45 minutes)
- **Teacher lateness:** tap "Teacher is here now" during the lesson – the app counts the minutes and shows the average per teacher. Notification at the start of **every lesson** or only for **chosen teachers** (Settings → Notifications) – with the watch app also **on your watch**: short vibration, tap "Here now", done
- **Totals by reason** (e.g. illness, doctor's appointment)
- **Statistics** (under "More"): for the last month, since the half-year or the whole school year – e.g. "German teacher was absent for 10 of 40 lessons", who covered most, cancellations per subject

### ⌚ Watch app (Wear OS)
- Today's timetable, next lesson as a tile and complication
- Homework synced from your phone
- **Teacher lateness:** the question "Is the teacher here yet?" arrives on the watch with a short vibration – tapping "Here now" saves the minutes on your phone

### ⚙️ More
- Search in settings
- **Short introduction** on first start (can be opened again under Settings → Info)
- **Tidy notifications page:** overview at the top (allowed? what is on?), then clear sections for news, changes, reminders, alarm, teacher and breaks
- Multiple profiles, login with username/password or **QR code**
- **Demo mode:** tap "Try the demo" on the login screen to try the app with an invented school – no WebUntis account and no internet needed
- Find free rooms, read and write messages – open **attachments**, view images directly, save and share them
- **Backup:** export/import settings, colours, subject images, grades, own exams and checked-off homework (no passwords), optionally automatically every week
- **Transfer a profile via QR code** to another device
- **Updates inside the app** (once a day, can be switched off) – or via Obtainium
- **What's new?** After an update the app shows all changes since your last version once – including every version you skipped. The full version history is in Settings → Info
- **Export logs** for troubleshooting (passwords and tokens are removed)
- **Choose your app icon** (like Firefox): the MEGA logo in 21 variants – Featured (Glass, Neon, Pixelated, Minimalist, Starry night, Rainbow, Flame), Solid colour and Gradients – plus the classic icons
- German and English, light, dark and OLED black themes

## Installation

1. Open **[Releases](../../releases/latest)**.
2. Download the file `MEGA-Untis-….apk` from the latest release
   (for the watch: `MEGA-Untis-Uhr-….apk`).
3. Open the APK on your phone and install it (you may need to allow "install unknown
   apps" for your browser or file manager).

**Automatic updates:** the app looks for new versions on GitHub once a day (switchable under
Settings → About → “Check for updates automatically”) and installs them on request. Alternatively
you can let [Obtainium](https://github.com/ImranR98/Obtainium) keep MEGA Untis up to date:

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22de.consti75.stundenplan%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fconsti75%2FBetterUntis%22%2C%22author%22%3A%22consti75%22%2C%22name%22%3A%22MEGA%20Untis%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22%5EMEGA-Untis-%5B0-9%5D%5C%22%7D%22%7D"><img src="docs/badge_obtainium.png" alt="Get it on Obtainium" height="56"/></a>

New versions can be installed directly over the old one. The app uses the package ID
`de.consti75.stundenplan`, so it can be installed **alongside** the original BetterUntis.

### Versions

There are two kinds of versions:

- **Stable versions** (e.g. 2.8.0) – tested, marked as the latest release. Only these are offered by
  the in-app update check and by Obtainium.
- **Test versions** (e.g. 2.7.1, marked as “Pre-release” and “(Test)”) – new features that are still
  being tested. They are **not** offered automatically. Testers can switch them on under
  Settings → About → “Offer test versions”, or download them manually from the releases.

## ☕ Support

MEGA Untis is free and has no ads. If you like the app, you can support its development
with a small donation:

<a href="https://ko-fi.com/consti75"><img src="https://ko-fi.com/img/githubbutton_sm.svg" alt="Support me on Ko-fi"/></a>

## Build

Every push to GitHub automatically runs the **"APK bauen"** workflow
(`.github/workflows/build.yml`). It creates a signed release APK and publishes it as a
GitHub release (the 10 newest builds are kept).

### Required repository secrets

Under *Settings → Secrets and variables → Actions → New repository secret*:

| Name                | Content                                                     |
|---------------------|-------------------------------------------------------------|
| `KEYSTORE_BASE64`   | The signing keystore (PKCS12), Base64-encoded               |
| `KEYSTORE_PASSWORD` | Keystore password (also used for the key)                   |
| `KEY_ALIAS`         | *optional*, default: `megauntis`                            |
| `KEY_PASSWORD`      | *optional*, default: same as `KEYSTORE_PASSWORD`            |
| `SENTRY_DSN`        | *optional*, your own Sentry server for crash reports        |

Without these secrets the APK is only signed with a test key.

Locally (with Android SDK, JDK 17+):

```bash
./gradlew assembleFossRelease
```

## License

Copyright © SapuSeven and BetterUntis contributors (original code),
and MEGA Untis contributors (changes in this fork).

This program is free software: you can redistribute it and/or modify it under the terms
of the GNU General Public License, version 3, as published by the Free Software
Foundation. See the [LICENSE](LICENSE) file for the full license text.
