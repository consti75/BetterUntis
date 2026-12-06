# MEGA Untis

Eine eigene Android-Stundenplan-App für WebUntis.

> **Basiert auf [BetterUntis](https://github.com/SapuSeven/BetterUntis) von [SapuSeven](https://github.com/SapuSeven).**
> MEGA Untis ist ein Fork von BetterUntis und steht – wie das Original – unter der
> [GNU General Public License v3.0](LICENSE). Vielen Dank an SapuSeven und alle
> Mitwirkenden von BetterUntis!

Dies ist ein privates Projekt und steht in keiner Verbindung zu Untis GmbH oder zum
Original-Projekt BetterUntis. Bitte melde Probleme mit dieser App **nicht** beim
Original-Projekt.

## Ziel

Der Stundenplan soll genauso detailliert angezeigt werden wie in der offiziellen
Untis-App bzw. der WebUntis-Webansicht, insbesondere:

- Lehrkraft fehlt, aber noch keine Vertretung → grün markiert
- Prüfung / Klassenarbeit → orange
- Ausfall → rot bzw. durchgestrichen
- Vertretung / Raumänderung inkl. Vertretungstext

## Installation

1. Im Repository rechts auf **Releases** tippen.
2. Beim obersten Eintrag (neuester Build) die Datei `MEGA-Untis-….apk` herunterladen.
3. Die APK auf dem Handy öffnen und installieren (ggf. „Installation aus unbekannten
   Quellen“ für den Browser bzw. Dateimanager erlauben).

Neue Versionen lassen sich direkt über die alte Version installieren, solange sie mit
demselben Schlüssel signiert sind (siehe unten).

Die App hat die Paket-ID `de.consti75.stundenplan` und kann daher **neben** dem
originalen BetterUntis installiert werden.

## Build

Jeder Push auf GitHub startet automatisch den Workflow **„APK bauen“**
(`.github/workflows/build.yml`). Er erzeugt eine signierte Release-APK und
veröffentlicht sie als GitHub-Release (die 10 neuesten Builds bleiben erhalten).

### Benötigte Repository-Secrets

Unter *Settings → Secrets and variables → Actions → New repository secret*:

| Name                | Inhalt                                                      |
|---------------------|-------------------------------------------------------------|
| `KEYSTORE_BASE64`   | Der Signier-Keystore (PKCS12), Base64-kodiert               |
| `KEYSTORE_PASSWORD` | Passwort des Keystores (gilt auch für den Schlüssel)        |
| `KEY_ALIAS`         | *optional*, Standard: `megauntis`                           |
| `KEY_PASSWORD`      | *optional*, Standard: gleich `KEYSTORE_PASSWORD`            |
| `SENTRY_DSN`        | *optional*, eigener Sentry-Server für Absturzberichte       |

Fehlen die Secrets, wird die APK nur mit einem Test-Schlüssel signiert.

Lokal (mit Android SDK, JDK 17+):

```bash
./gradlew assembleFossRelease
```

## Lizenz

Copyright © SapuSeven und Mitwirkende von BetterUntis (Original-Code),
sowie Mitwirkende von MEGA Untis (Änderungen in diesem Fork).

Dieses Programm ist freie Software: Sie können es unter den Bedingungen der
GNU General Public License, Version 3, wie von der Free Software Foundation
veröffentlicht, weitergeben und/oder modifizieren. Den vollständigen Lizenztext
finden Sie in der Datei [LICENSE](LICENSE).
