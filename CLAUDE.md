# Arbeitsregeln für MEGA Untis

MEGA Untis ist ein GPLv3-Fork von BetterUntis (Kotlin, Jetpack Compose, Material 3, Hilt).

## Sprachen

- Die App hat 13 Sprachen: de, en, es, eu, fr, hr, hu, nl, nb, pl, tr, ru, zh-rCN.
- **Jeder neue oder geänderte Text wird sofort in alle 13 Sprachen übersetzt** – in derselben
  Änderung, nicht später. Das gilt für die Handy-App, die Uhr-App (`wear/`) und den
  Versionsverlauf (`core/ui/src/main/res/values*/changelog.xml`).
- Englisch steht in `values/`, Deutsch in `values-de/`, die übrigen Sprachen meist in
  `values-<sprache>/strings_mega.xml` des jeweiligen Moduls.
- Platzhalter (`%1$s`, `%1$d` …) und Pluralformen (z. B. one/few/many/other für pl und ru) müssen
  in jeder Sprache stimmen.
- Vor jedem Commit prüfen, dass in keiner Sprache ein Text fehlt.

## Weitere Regeln

- Jede Funktion als eigener Commit, Commit-Nachrichten auf Deutsch.
- Neue Einstellungen in der Einstellungssuche registrieren (`Modifier.searchTarget`).
- Bestehende Funktionen, Einstellungen und gespeicherte Daten dürfen nicht kaputtgehen; neue Felder
  in `settings.proto` nur mit neuen Feldnummern anhängen.
- Noten, abgehakte Hausaufgaben, eigene Prüfungen, Notizen und Lehrkraft-Verspätungen bleiben lokal –
  keine Schreibzugriffe auf den WebUntis-Server raten.
- Kein eigener Server oder externer Dienst (außer der GitHub-API für Updates).
- Nach jeder Funktion: `./gradlew assembleFossRelease`, die Unit-Tests und der Bau von `wear/`
  müssen durchlaufen.
- Jede Runde endet mit neuer Versionsnummer (App und Uhr), Changelog in allen 13 Sprachen und
  bei Bedarf README (Deutsch und Englisch).
- Test-Versionen sind GitHub-Vorabversionen; stabil wird ein Build nur mit `[stabil]` in der
  Commit-Nachricht.

## Geplant (noch nicht umsetzen, erst auf Zuruf)

- Energiesparmodus: Schalter „Effekte im Energiesparmodus reduzieren“ (Standard an). Bei
  aktivem Energiesparmodus (`PowerManager.isPowerSaveMode`) die Glas-Unschärfe abschalten und
  Übergänge kürzer machen; eventuell auch bei niedrigem Akku (unter 20 %). Anlass: Bei wenig
  Akku wirken die Übergänge zäh.
