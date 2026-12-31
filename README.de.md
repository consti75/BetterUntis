<p align="center">
  <img src="docs/logo.png" alt="MEGA Untis" width="120"/>
</p>

<h1 align="center">MEGA Untis</h1>

<p align="center">
  <a href="README.md">English</a> · Deutsch
</p>

<p align="center">
  Eine Android-App für WebUntis: Stundenplan, Hausaufgaben, Prüfungen und Noten an einem Ort.<br/>
  Mit Uhr-App für Wear OS.
</p>

<p align="center">
  <a href="../../releases/latest"><img src="https://img.shields.io/github/v/release/consti75/BetterUntis?label=Neueste%20Version&color=7C3AED" alt="Neueste Version"/></a>
  <img src="https://img.shields.io/badge/Android-6%2B-3DDC84" alt="Android 6+"/>
  <img src="https://img.shields.io/badge/Lizenz-GPLv3-blue" alt="GPLv3"/>
</p>

MEGA Untis basiert auf [BetterUntis](https://github.com/SapuSeven/BetterUntis) von
[SapuSeven](https://github.com/SapuSeven) und steht wie das Original unter der
[GPLv3](LICENSE). Danke an SapuSeven und alle, die an BetterUntis mitgearbeitet haben.
Das Projekt hat nichts mit der Untis GmbH oder dem Original-Projekt zu tun – Probleme mit
dieser App bitte nicht dort melden.

## Warum es diese App gibt

Mir hat das Konzept von BetterUntis immer gefallen. Leider kam dort lange kein Update
mehr, und irgendwann habe ich mich selbst drangesetzt, um die App wieder zum Laufen zu
bekommen. Dabei habe ich gleich ergänzt, was mir in der normalen Untis-App gefehlt hat –
vor allem Benachrichtigungen. Früher musste ich immer selbst nachschauen, ob sich etwas
geändert hat. Jetzt meldet sich die App von allein, wenn eine Stunde ausfällt, ein Raum
wechselt oder neue Hausaufgaben da sind.

Ich habe MEGA Untis nicht gebaut, um damit Geld zu verdienen, sondern vor allem für
mich selbst. Die App ist kostenlos und ohne Werbung. Wer trotzdem etwas spenden möchte,
darf das gern tun – ein Muss ist es nicht.

Der Code ist mit Hilfe von KI entstanden. Die Ideen, die Entscheidungen und das Testen
im Schulalltag kommen von mir.

## Bilder

<p align="center">
  <img src="docs/screenshots/de-1-stundenplan.png" width="180" alt=""/>
  <img src="docs/screenshots/de-2-hausaufgaben.png" width="180" alt=""/>
  <img src="docs/screenshots/de-3-pruefungen.png" width="180" alt=""/>
  <img src="docs/screenshots/de-4-noten.png" width="180" alt=""/>
</p>
<p align="center">
  <img src="docs/screenshots/de-5-fehlzeiten.png" width="180" alt=""/>
  <img src="docs/screenshots/de-6-mehr.png" width="180" alt=""/>
  <img src="docs/screenshots/de-7-dunkel.png" width="180" alt=""/>
</p>
<p align="center"><sub>Alle Bilder stammen aus dem eingebauten Demo-Modus – erfundene Schule, keine echten Daten.</sub></p>

## Was die App kann

**Stundenplan**
- Wochenansicht; Vertretungen, Raumänderungen, Ausfälle und Prüfungen sind farbig markiert
- Oben die aktuelle und die nächste Stunde mit Restzeit, dazu ein Ferien-Countdown
- Stunden-Details mit Lehrstoff, Hausaufgaben und Links; eigene Notizen zu einer Stunde, auf Wunsch mit Erinnerung
- Karten der Stunden-Details mit Live-Vorschau frei anordnen: mit dem Finger verschieben, ⅓, ½, ⅔ oder ganz breit machen und in der Größe ändern – Lehrkraft, Klasse und Raum sind eigene Karten; ein Standard für alle Fächer plus eigene Anordnung für einzelne Fächer; leere Karten lassen sich ausblenden
- Eigene Farben und Bilder pro Fach, viele Farbpaletten, Fächer ausblenden
- Widgets für den Startbildschirm

**Benachrichtigungen**
- Meldung, sobald sich der Stundenplan ändert (auf Wunsch nur im WLAN)
- Meldung bei neuen Nachrichten, Hausaufgaben und Prüfungen
- Erinnerungen an Hausaufgaben und Prüfungen
- Wecker vor der ersten Stunde, die wirklich stattfindet

**Schule**
- Hausaufgaben nach Fälligkeit, zum Abhaken – auch eigene Hausaufgaben eintragen
- Prüfungen mit Countdown, auch selbst eingetragene
- Noten pro Fach mit Schnitt, voraussichtlicher Zeugnisnote und Notenrechner („Was brauche ich?“); ungefähre Noten wie „2–3“ lassen sich auch eintragen
- Noten nach Halbjahren getrennt; frühere Halbjahre und Schuljahre bleiben abrufbar
- Oberstufenmodus mit 0 bis 15 Punkten statt Noten, je Schuljahr umschaltbar
- Erkennt das Bundesland der Schule und zeigt dessen Feiertage und Zeugnistermin (alle 16 Länder, änderbar)
- Fehlzeiten mit Summen nach Grund
- Verspätungen von Lehrkräften erfassen und Statistik zu Ausfällen
- Nachrichten lesen und schreiben (mit Anhängen), freie Räume finden

Noten, abgehakte und eigene Hausaufgaben, eigene Prüfungen, Notizen und Lehrkraft-Verspätungen
werden nicht an die Schule geschickt. Sie bleiben auf deinem Handy und sind in der Sicherung enthalten.

**KI auf dem Handy (freiwillig)**
- Erkennt in Texten zu Stunden, Hausaufgaben und Vertretungen Hinweise auf Teams und zeigt direkt dort einen kleinen Teams-Knopf, der den Kanal des Fachs öffnet – pro Fach einstellbar: immer, nur bei Hinweis oder nie
- Schlaue Einstellungssuche: findet Einstellungen auch mit anderen Worten („Beste Treffer“)
- Läuft komplett auf dem Gerät, nichts wird verschickt; anfangs aus, die Modelle werden erst beim Einschalten geladen

**Uhr-App (Wear OS)**
- Tagesplan, nächste Stunde als Kachel und Komplikation, Hausaufgaben vom Handy
- Frage nach der Lehrkraft-Verspätung direkt auf der Uhr

**Außerdem**
- Mehrere Profile, Anmeldung per Passwort oder QR-Code, Demo-Modus ohne WebUntis-Zugang
- Sicherung zum Exportieren und Importieren, auf Wunsch automatisch
- Updates direkt in der App oder über Obtainium; nach jedem Update eine Liste „Was ist neu?“
- Leiste unten (auf Wunsch die ganze App) in Liquid Glass mit einstellbarer Lichtbrechung, Tönung und Glanz; Seiten laufen unter der Kopfzeile durch, das Glas reagiert auf den Finger (ab Android 13). Nach dem Update wählst du mit Vorschau zwischen Liquid Glass und dem alten Design
- Optionale Glas-Optik, wählbares App-Symbol, hell, dunkel und OLED-Schwarz
- 13 Sprachen

## Installation

1. Auf der Seite [Releases](../../releases/latest) die Datei `MEGA-Untis-….apk` herunterladen
   (für die Uhr: `MEGA-Untis-Uhr-….apk`).
2. Die Datei auf dem Handy öffnen und installieren. Eventuell musst du dafür
   „Installation aus unbekannten Quellen“ erlauben.

Die App sucht einmal am Tag nach Updates (abschaltbar unter Einstellungen → Informationen).
Alternativ hält [Obtainium](https://github.com/ImranR98/Obtainium) die App aktuell:

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22de.consti75.stundenplan%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fconsti75%2FBetterUntis%22%2C%22author%22%3A%22consti75%22%2C%22name%22%3A%22MEGA%20Untis%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22%5EMEGA-Untis-%5B0-9%5D%5C%22%7D%22%7D"><img src="docs/badge_obtainium.png" alt="Get it on Obtainium" height="56"/></a>

Die Paket-ID ist `de.consti75.stundenplan`, deshalb kann MEGA Untis neben dem originalen
BetterUntis installiert sein.

### Stabile und Test-Versionen

- Stabile Versionen sind getestet und als „Latest“ markiert. Nur diese bieten die
  Update-Suche in der App und Obtainium an.
- Test-Versionen sind als „Vorabversion“ markiert und enthalten neue Funktionen, die noch
  ausprobiert werden. Wer mittesten möchte, schaltet unter Einstellungen → Informationen
  „Test-Versionen anbieten“ ein.

## Unterstützen

Wenn dir die App gefällt und du etwas geben möchtest:

<a href="https://ko-fi.com/consti75"><img src="https://ko-fi.com/img/githubbutton_sm.svg" alt="Auf Ko-fi unterstützen"/></a>

## Build

Jeder Push startet den Workflow „APK bauen“ (`.github/workflows/build.yml`). Er baut eine
signierte APK und veröffentlicht sie als GitHub-Release.

Benötigte Repository-Secrets (*Settings → Secrets and variables → Actions*):

| Name                | Inhalt                                                 |
|---------------------|--------------------------------------------------------|
| `KEYSTORE_BASE64`   | Signier-Keystore (PKCS12), Base64-kodiert              |
| `KEYSTORE_PASSWORD` | Passwort des Keystores (gilt auch für den Schlüssel)   |
| `KEY_ALIAS`         | optional, Standard: `megauntis`                        |
| `KEY_PASSWORD`      | optional, Standard: gleich `KEYSTORE_PASSWORD`         |
| `SENTRY_DSN`        | optional, eigener Sentry-Server für Absturzberichte    |

Ohne diese Secrets wird die APK nur mit einem Test-Schlüssel signiert.

Lokal (Android SDK, JDK 17+):

```bash
./gradlew assembleFossRelease
```

## Lizenz

Copyright © SapuSeven und Mitwirkende von BetterUntis (Original-Code) sowie
Mitwirkende von MEGA Untis (Änderungen in diesem Fork).

Dieses Programm ist freie Software: Du kannst es unter den Bedingungen der
GNU General Public License, Version 3, wie von der Free Software Foundation
veröffentlicht, weitergeben und/oder verändern. Den vollständigen Text findest du
in der Datei [LICENSE](LICENSE).

Die Zuordnung von Postleitzahlen und Orten zu Bundesländern stammt aus
[GeoNames](https://www.geonames.org/) (Lizenz [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)).
