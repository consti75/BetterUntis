<p align="center">
  <img src="docs/logo.png" alt="MEGA Untis" width="120"/>
</p>

<h1 align="center">MEGA Untis</h1>

<p align="center">
  English · <a href="README.de.md">Deutsch</a>
</p>

<p align="center">
  An Android app for WebUntis: timetable, homework, exams and grades in one place.<br/>
  With a watch app for Wear OS.
</p>

<p align="center">
  <a href="../../releases/latest"><img src="https://img.shields.io/github/v/release/consti75/BetterUntis?label=Latest%20version&color=7C3AED" alt="Latest version"/></a>
  <img src="https://img.shields.io/badge/Android-6%2B-3DDC84" alt="Android 6+"/>
  <img src="https://img.shields.io/badge/License-GPLv3-blue" alt="GPLv3"/>
</p>

MEGA Untis is based on [BetterUntis](https://github.com/SapuSeven/BetterUntis) by
[SapuSeven](https://github.com/SapuSeven) and, like the original, is licensed under the
[GPLv3](LICENSE). Thanks to SapuSeven and everyone who worked on BetterUntis.
This project is not affiliated with Untis GmbH or the original project – please don't
report problems with this app there.

## Why this app exists

I always liked the idea behind BetterUntis. Unfortunately it hadn't been updated for a
long time, so at some point I sat down myself to get the app working again. Along the
way I added what I was missing in the regular Untis app – above all, notifications. I
used to have to keep checking whether anything had changed. Now the app tells me by
itself when a lesson is cancelled, a room changes or new homework is there.

I didn't build MEGA Untis to make money; I mostly built it for myself. The app is free
and has no ads. If you'd still like to donate, you're welcome to – but there's no need to.

The code was written with the help of AI. The ideas, the decisions and the testing in
everyday school life are mine.

## Screenshots

<p align="center">
  <img src="docs/screenshots/en-1-timetable.png" width="180" alt=""/>
  <img src="docs/screenshots/en-2-homework.png" width="180" alt=""/>
  <img src="docs/screenshots/en-3-exams.png" width="180" alt=""/>
  <img src="docs/screenshots/en-4-grades.png" width="180" alt=""/>
</p>
<p align="center">
  <img src="docs/screenshots/en-5-absences.png" width="180" alt=""/>
  <img src="docs/screenshots/en-6-more.png" width="180" alt=""/>
  <img src="docs/screenshots/en-7-dark.png" width="180" alt=""/>
</p>
<p align="center"><sub>All screenshots come from the built-in demo mode – an invented school, no real data.</sub></p>

## What the app does

**Timetable**
- Week view; substitutions, room changes, cancellations and exams are marked in colour
- The current and next lesson at the top with the time left, plus a holiday countdown
- Lesson details with topic, homework and links; your own notes for a lesson, with a reminder if you like
- Arrange the lesson details freely with a live preview: drag cards with your finger, make them ⅓, ½, ⅔ or full width and change their size – teacher, class and room are separate cards; one default for all subjects plus your own layout for single subjects; empty cards can be hidden
- Your own colours and pictures per subject, many colour palettes, hide subjects
- Home screen widgets

**Notifications**
- A notification as soon as the timetable changes (optionally only on Wi-Fi)
- Notifications for new messages, homework and exams
- Reminders for homework and exams
- An alarm before the first lesson that actually takes place

**School**
- Homework sorted by due date, to tick off – you can add your own homework too
- Exams with a countdown, including ones you add yourself
- Grades per subject with average, expected report grade and a grade calculator ("What do I need?"); vague grades like "2–3" can be entered too
- Grades split into half-years; earlier half-years and school years stay available
- Points 0–15 instead of grades for the German Oberstufe, switchable per school year
- Recognises the German state of your school and shows its public holidays and report day (all 16 states, can be changed)
- Absences with totals by reason
- Record teachers' lateness and see statistics on cancelled lessons
- Read and write messages (with attachments), find free rooms

Grades, ticked-off and your own homework, your own exams, notes and teacher lateness are not sent to
the school. They stay on your phone and are included in the backup.

**AI on your phone (optional)**
- Spots hints to Teams in lesson, homework and substitution texts and shows a small Teams button right there that opens the subject's channel – per subject: always, only on a hint, or never
- Smart settings search: finds settings even when you use other words (“Best matches”)
- Runs entirely on the device, nothing is sent anywhere; off at first, the models are only downloaded when you switch it on

**Watch app (Wear OS)**
- Today's timetable, next lesson as a tile and complication, homework from the phone
- The teacher-lateness question right on the watch

**Also**
- Several profiles, login with password or QR code, demo mode without a WebUntis account
- Backup to export and import, automatically if you like
- Updates inside the app or via Obtainium; a "What's new?" list after every update
- Bottom bar (and, if you like, the whole app) in Liquid Glass with adjustable refraction, tint and highlights; pages scroll beneath the header and the glass reacts to your finger (Android 13+). After updating, you choose between Liquid Glass and the old design with a preview
- Optional glass look, choosable app icon, light, dark and OLED black
- 13 languages

## Installation

1. Download `MEGA-Untis-….apk` from the [Releases](../../releases/latest) page
   (for the watch: `MEGA-Untis-Uhr-….apk`).
2. Open the file on your phone and install it. You may have to allow
   "install from unknown sources".

The app checks for updates once a day (can be switched off under Settings → About).
Alternatively, [Obtainium](https://github.com/ImranR98/Obtainium) can keep the app up to date:

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22de.consti75.stundenplan%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fconsti75%2FBetterUntis%22%2C%22author%22%3A%22consti75%22%2C%22name%22%3A%22MEGA%20Untis%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22%5EMEGA-Untis-%5B0-9%5D%5C%22%7D%22%7D"><img src="docs/badge_obtainium.png" alt="Get it on Obtainium" height="56"/></a>

The package ID is `de.consti75.stundenplan`, so MEGA Untis can be installed next to the
original BetterUntis.

### Stable and test versions

- Stable versions are tested and marked as "Latest". Only these are offered by the
  in-app update check and Obtainium.
- Test versions are marked as "Pre-release" and contain new features that are still being
  tried out. If you'd like to help test, turn on "Offer test versions" under Settings → About.

## Support

If you like the app and want to give something back:

<a href="https://ko-fi.com/consti75"><img src="https://ko-fi.com/img/githubbutton_sm.svg" alt="Support on Ko-fi"/></a>

## Build

Every push starts the "APK bauen" workflow (`.github/workflows/build.yml`). It builds a
signed APK and publishes it as a GitHub release.

Required repository secrets (*Settings → Secrets and variables → Actions*):

| Name                | Content                                                |
|---------------------|--------------------------------------------------------|
| `KEYSTORE_BASE64`   | Signing keystore (PKCS12), Base64-encoded              |
| `KEYSTORE_PASSWORD` | Keystore password (also used for the key)              |
| `KEY_ALIAS`         | optional, default: `megauntis`                         |
| `KEY_PASSWORD`      | optional, default: same as `KEYSTORE_PASSWORD`         |
| `SENTRY_DSN`        | optional, your own Sentry server for crash reports     |

Without these secrets the APK is only signed with a test key.

Locally (Android SDK, JDK 17+):

```bash
./gradlew assembleFossRelease
```

## License

Copyright © SapuSeven and BetterUntis contributors (original code) and
MEGA Untis contributors (changes in this fork).

This program is free software: you can redistribute it and/or modify it under the terms
of the GNU General Public License, version 3, as published by the Free Software
Foundation. See [LICENSE](LICENSE) for the full text.

The mapping of postcodes and towns to German states comes from
[GeoNames](https://www.geonames.org/) (licence [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)).
