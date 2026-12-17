"""
MEGA Untis – Trainingsdaten für den KI-Assistenten (FunctionGemma 270M).

Erzeugt deutsche Beispielsätze mit der jeweils richtigen Funktion. Das Modell soll nur erkennen,
WELCHE Funktion gemeint ist, und die Angaben (Fach, Tag, Stunde, Note …) genau so übernehmen,
wie sie im Satz stehen. Datum, Stunde und Fachnamen löst danach die App selbst anhand des Stundenplans auf.

Aufruf:  python generate_dataset.py [ausgabe.jsonl]
Format wie Googles Datensatz „google/mobile-actions“: je Zeile {"metadata", "tools", "messages"}.
"train" = Trainingsbeispiele, "eval" = Prüfbeispiele mit Satzmustern, die im Training NICHT vorkommen.
"""
import json
import os
import random
import sys

SEED = 20261217
OUT_OF_SCOPE = "NICHT_ZUSTAENDIG"
DEVELOPER = "You are a model that can do function calling with the following functions"

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLS = json.load(open(os.path.join(HERE, "tools.json"), encoding="utf-8"))

# ------------------------------------------------------------------ Wortschatz

FAECHER = [
    "Mathe", "Mathematik", "Deutsch", "Englisch", "Französisch", "Franze", "Latein", "Spanisch",
    "Bio", "Biologie", "Chemie", "Physik", "Geschichte", "Geschi", "Erdkunde", "Geo", "Geographie",
    "Politik und Wirtschaft", "PoWi", "Politik", "Wirtschaft", "Sozialkunde", "Gemeinschaftskunde", "GK",
    "Religion", "Reli", "ev. Religion", "kath. Religion", "Ethik", "Philosophie", "Kunst", "Musik",
    "Sport", "Informatik", "Info", "Darstellendes Spiel", "DS", "NwT", "Technik", "WAT", "Wirtschaft und Recht",
    "Sachkunde", "Naturwissenschaften", "NaWi", "BNT", "Hauswirtschaft", "Italienisch", "Russisch", "Psychologie",
    "Pädagogik", "Werken", "Textiles Gestalten", "Medienkunde", "Astronomie", "Literatur",
]
# Fächer, die nur in den Prüfbeispielen vorkommen (prüft, ob das Modell unbekannte Fächer übernimmt)
FAECHER_EVAL = ["Chinesisch", "Statistik", "Rechtskunde", "Bili Bio", "Robotik"]

TAGE = ["Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag"]
WANN = (
    ["heute", "morgen", "übermorgen"]
    + TAGE
    + [f"nächsten {t}" for t in TAGE]
    + [f"nächste Woche {t}" for t in TAGE]
    + [f"kommenden {t}" for t in TAGE]
    + [f"{t} in zwei Wochen" for t in TAGE]
    + [f"{t} nächste Woche" for t in TAGE]
    + ["19.12.", "8.1.", "13.01.", "3.2.", "24.11.", "10.03.", "21. Januar", "5. Februar", "12. März", "30.9."]
    + ["nach den Ferien", "in einer Woche", "in zwei Wochen", "nächste Stunde", "die nächste Stunde"]
)
ZEITRAUM = [
    "morgen", "heute", "übermorgen", "diese Woche", "nächste Woche", "die nächsten Tage", "Freitag",
    "Montag", "die nächsten zwei Wochen", "diesen Monat", "bis Freitag", "bis Montag", "nach den Ferien",
    "nächsten Mittwoch", "die Woche nach den Ferien",
]
STUNDEN = ["1.", "2.", "3.", "4.", "5.", "6.", "7.", "8.", "1./2.", "3./4.", "5./6.", "7./8.", "9./10.",
           "ersten", "zweiten", "dritten", "vierten", "fünften", "sechsten", "letzten"]

NOTIZEN = [
    "meinen Badmintonschläger mitnehmen", "meine Präsentation mitnehmen", "den Taschenrechner mitbringen",
    "Sportzeug mitnehmen", "den Atlas mitnehmen", "das Referat halten", "die Unterschrift abgeben",
    "Geld für den Ausflug mitbringen", "Bastelsachen mitbringen", "den Laptop laden", "das Buch zurückgeben",
    "die Einverständniserklärung abgeben", "meinen USB-Stick mitnehmen", "Schwimmsachen einpacken",
    "das Heft abgeben", "die Folie für den Vortrag mitnehmen", "Hallenschuhe mitnehmen", "das Lineal mitbringen",
    "die Flöte mitnehmen", "das Wörterbuch mitbringen", "meine Mappe abgeben", "den Zirkel einpacken",
    "Kopfhörer mitnehmen", "das Plakat mitbringen", "die Lektüre lesen", "Frau Müller wegen dem Test fragen",
    "nach der Klassenfahrt fragen", "die Entschuldigung abgeben", "Farbkasten mitbringen", "das Tablet aufladen",
]
NOTIZEN_EVAL = ["die Turnschuhe mitnehmen", "meinen Ausweis mitbringen", "das Modell vom Projekt mitbringen"]

AUFGABEN = [
    "S. 45 Nr. 3", "Seite 12 Aufgabe 4 und 5", "das Arbeitsblatt fertig machen", "Vokabeln Unit 4 lernen",
    "einen Aufsatz schreiben", "Seite 80 bis 82 lesen", "Aufgabe 7", "die Zusammenfassung schreiben",
    "das Gedicht auswendig lernen", "die Grammatikübung im Workbook", "Buch S. 103 Nr. 1a bis c",
    "die Mindmap fertig machen", "den Versuch auswerten", "die Präsentation vorbereiten", "Karteikarten schreiben",
    "die Lektüre bis Kapitel 5 lesen", "das Protokoll schreiben", "AB 3 und AB 4", "die Verbesserung machen",
    "für den Test lernen", "die Formeln lernen", "einen Steckbrief erstellen", "die Karte beschriften",
    "Nr. 2 im Arbeitsheft", "das Referat vorbereiten",
]
AUFGABEN_EVAL = ["die Tabelle im Heft ergänzen", "S. 9 Nr. 11"]

NOTEN = ["1", "2", "3", "4", "5", "6", "1+", "1-", "2+", "2-", "3+", "3-", "4+", "4-", "5-", "1,5", "2,5",
         "3,5", "eine 1", "eine 2", "eine Zwei", "eine Eins", "eine Drei", "eine 3-", "ne 2", "ne 4",
         "12 Punkte", "13 Punkte", "9 Punkte", "15 Punkte", "7 Punkte", "11 Punkte"]
ARTEN_NOTE = ["Klassenarbeit", "Klausur", "Test", "Ex", "mündlich", "Referat", "Vokabeltest", "Kurzkontrolle",
              "HÜ", "Präsentation", "Stegreifaufgabe", "Lernzielkontrolle", "Hausaufgabenüberprüfung", "Mitarbeit"]
ARTEN_PRUEFUNG = ["Klassenarbeit", "Klausur", "Test", "Vokabeltest", "Referat", "Präsentation", "Kurzkontrolle",
                  "Ex", "Schulaufgabe", "Lernzielkontrolle", "mündliche Prüfung", "Arbeit"]

NICHT_ZUSTAENDIG = [
    "Wie wird das Wetter heute?", "Erzähl mir einen Witz", "Wer ist der Bundeskanzler?", "Schreib mir einen Aufsatz über Hunde",
    "Was ist 17 mal 23?", "Wie spät ist es in New York?", "Spiel Musik ab", "Mach die Taschenlampe an",
    "Wie heißt die Hauptstadt von Frankreich?", "Übersetze Haus ins Englische", "Was soll ich heute essen?",
    "Schreib meiner Mutter eine Nachricht", "Wer hat gestern Fußball gewonnen?", "Wie geht es dir?",
    "Was ist der Sinn des Lebens?", "Erklär mir die Photosynthese", "Mach meine Hausaufgaben für mich",
    "Wie alt ist das Universum?", "Bestell mir eine Pizza", "Stell einen Wecker auf 7 Uhr", "Hallo",
    "Danke", "Ruf Papa an", "Öffne Instagram", "Wie viele Einwohner hat Berlin?", "Schreib ein Gedicht über Weihnachten",
    "Was ist ein Verb?", "Löse x² = 16", "Wann fährt der nächste Bus?", "Wie lerne ich am besten Vokabeln?",
]
NICHT_ZUSTAENDIG_EVAL = ["Welcher Film läuft heute im Kino?", "Wie backe ich Plätzchen?", "Zeig mir Katzenvideos"]

VORSATZ = ["", "", "", "bitte ", "Hey, ", "kannst du bitte ", "Kannst du ", "Hallo, ", "ok ", "Ähm, "]

# ------------------------------------------------------------------ Satzmuster
# Jedes Muster: (Text mit Platzhaltern, Funktion, {Argument: Platzhalter}).
# Platzhalter: {fach} {wann} {stunde} {text} {aufgabe} {bis} {note} {art} {zeitraum}

def P(_tpl, _fn, **args):
    return (_tpl, _fn, args)

NOTIZ = [
    P("trag mir für {wann} in {fach} {stunde}. Stunde ein, dass ich {text} muss", "notiz_eintragen", fach="fach", wann="wann", stunde="stunde", text="text"),
    P("Trag mir als Notiz ein für {wann} in {fach} {stunde}. Stunde, dass ich {text} muss", "notiz_eintragen", fach="fach", wann="wann", stunde="stunde", text="text"),
    P("Notiz für {fach} {wann}: {text}", "notiz_eintragen", fach="fach", wann="wann", text="text"),
    P("Erinner mich {wann} in {fach}, {text}", "notiz_eintragen", fach="fach", wann="wann", text="text"),
    P("Schreib mir für {wann} in {fach} auf, dass ich {text} muss", "notiz_eintragen", fach="fach", wann="wann", text="text"),
    P("Ich muss {wann} in {fach} {text}", "notiz_eintragen", fach="fach", wann="wann", text="text"),
    P("{wann} in der {stunde} Stunde {fach}: {text}", "notiz_eintragen", fach="fach", wann="wann", stunde="stunde", text="text"),
    P("Mach eine Notiz zu {fach} am {wann}: {text}", "notiz_eintragen", fach="fach", wann="wann", text="text"),
    P("Für {fach} {wann} {text}", "notiz_eintragen", fach="fach", wann="wann", text="text"),
    P("Notiere bitte, dass ich {wann} {text} muss", "notiz_eintragen", wann="wann", text="text"),
    P("Speicher als Notiz: {text}, {wann} {fach}", "notiz_eintragen", fach="fach", wann="wann", text="text"),
    P("{fach} {wann} {stunde}. Stunde nicht vergessen: {text}", "notiz_eintragen", fach="fach", wann="wann", stunde="stunde", text="text"),
    P("Notiz: {text}", "notiz_eintragen", text="text"),
]
NOTIZ_EVAL = [
    P("Pack in meine Notizen für {fach} am {wann}, dass ich {text} muss", "notiz_eintragen", fach="fach", wann="wann", text="text"),
    P("Denk dran: {wann} {fach} {stunde}. Stunde {text}", "notiz_eintragen", fach="fach", wann="wann", stunde="stunde", text="text"),
]

NOTE = [
    P("Trag mir für {fach} eine {note} ein", "note_eintragen", fach="fach", note="note"),
    P("trag mir diese Note für {fach} ein: {note}", "note_eintragen", fach="fach", note="note"),
    P("Ich hab in {fach} {note} bekommen", "note_eintragen", fach="fach", note="note"),
    P("Ich habe in der {art} in {fach} {note} geschrieben", "note_eintragen", fach="fach", note="note", art="art"),
    P("Note {fach} {art} {note}", "note_eintragen", fach="fach", note="note", art="art"),
    P("{fach} {art}: {note}", "note_eintragen", fach="fach", note="note", art="art"),
    P("Neue Note in {fach}: {note}", "note_eintragen", fach="fach", note="note"),
    P("Ich hab {note} in {fach} {art}", "note_eintragen", fach="fach", note="note", art="art"),
    P("Trag ein: {fach}, {art}, {note}, {wann}", "note_eintragen", fach="fach", note="note", art="art", wann="wann"),
    P("{wann} hab ich in {fach} {note} im {art} bekommen", "note_eintragen", fach="fach", note="note", art="art", wann="wann"),
    P("Speicher die Note {note} für {fach}", "note_eintragen", fach="fach", note="note"),
    P("In {fach} gab es {note}", "note_eintragen", fach="fach", note="note"),
]
NOTE_EVAL = [
    P("Mein Ergebnis in {fach} war {note}", "note_eintragen", fach="fach", note="note"),
    P("Für die {art} in {fach} hab ich {note} gekriegt", "note_eintragen", fach="fach", note="note", art="art"),
]

HAUSAUFGABE = [
    P("Hausaufgabe in {fach}: {aufgabe} bis {bis}", "hausaufgabe_eintragen", fach="fach", aufgabe="aufgabe", bis="bis"),
    P("Trag als Hausaufgabe ein: {fach} {aufgabe} bis {bis}", "hausaufgabe_eintragen", fach="fach", aufgabe="aufgabe", bis="bis"),
    P("Wir haben in {fach} auf: {aufgabe}", "hausaufgabe_eintragen", fach="fach", aufgabe="aufgabe"),
    P("In {fach} müssen wir bis {bis} {aufgabe}", "hausaufgabe_eintragen", fach="fach", aufgabe="aufgabe", bis="bis"),
    P("{fach} Hausaufgabe {aufgabe}", "hausaufgabe_eintragen", fach="fach", aufgabe="aufgabe"),
    P("Neue Hausaufgabe für {bis}: {fach}, {aufgabe}", "hausaufgabe_eintragen", fach="fach", aufgabe="aufgabe", bis="bis"),
    P("Ich muss bis {bis} in {fach} {aufgabe} machen", "hausaufgabe_eintragen", fach="fach", aufgabe="aufgabe", bis="bis"),
    P("Hausaufgabe: {aufgabe}", "hausaufgabe_eintragen", aufgabe="aufgabe"),
    P("Schreib mir als Hausaufgabe {aufgabe} in {fach} auf", "hausaufgabe_eintragen", fach="fach", aufgabe="aufgabe"),
    P("Für {bis} in {fach} {aufgabe}", "hausaufgabe_eintragen", fach="fach", aufgabe="aufgabe", bis="bis"),
]
HAUSAUFGABE_EVAL = [
    P("Bis {bis} soll ich für {fach} {aufgabe}", "hausaufgabe_eintragen", fach="fach", aufgabe="aufgabe", bis="bis"),
]

PRUEFUNG = [
    P("Trag ein, dass wir {wann} in {fach} eine {art} schreiben", "pruefung_eintragen", fach="fach", art="art", wann="wann"),
    P("{wann} schreiben wir in {fach} einen {art}", "pruefung_eintragen", fach="fach", art="art", wann="wann"),
    P("{fach} {art} am {wann}", "pruefung_eintragen", fach="fach", art="art", wann="wann"),
    P("Wir schreiben {wann} {fach}", "pruefung_eintragen", fach="fach", wann="wann"),
    P("Neue Prüfung: {fach} {wann}", "pruefung_eintragen", fach="fach", wann="wann"),
    P("Ich hab {wann} eine {art} in {fach}", "pruefung_eintragen", fach="fach", art="art", wann="wann"),
    P("Trag mir eine {art} in {fach} für {wann} ein", "pruefung_eintragen", fach="fach", art="art", wann="wann"),
    P("Am {wann} ist {art} in {fach}", "pruefung_eintragen", fach="fach", art="art", wann="wann"),
]
PRUEFUNG_EVAL = [
    P("Merk dir: {fach} {art} kommt {wann}", "pruefung_eintragen", fach="fach", art="art", wann="wann"),
]

ZEIGE_HA = [
    P("Was muss ich für {zeitraum} alles erledigt haben?", "zeige_hausaufgaben", zeitraum="zeitraum"),
    P("Welche Hausaufgaben hab ich {zeitraum}?", "zeige_hausaufgaben", zeitraum="zeitraum"),
    P("Was hab ich noch auf?", "zeige_hausaufgaben"),
    P("Welche Hausaufgaben sind noch offen?", "zeige_hausaufgaben"),
    P("Was haben wir in {fach} auf?", "zeige_hausaufgaben", fach="fach"),
    P("Hausaufgaben für {zeitraum}", "zeige_hausaufgaben", zeitraum="zeitraum"),
    P("Muss ich für {zeitraum} noch was machen?", "zeige_hausaufgaben", zeitraum="zeitraum"),
    P("Zeig mir die Hausaufgaben in {fach}", "zeige_hausaufgaben", fach="fach"),
    P("Was ist bis {zeitraum} zu tun?", "zeige_hausaufgaben", zeitraum="zeitraum"),
]
ZEIGE_HA_EVAL = [P("Hab ich für {zeitraum} irgendwas zu erledigen?", "zeige_hausaufgaben", zeitraum="zeitraum")]

ZEIGE_PR = [
    P("Welche Arbeit schreiben wir {zeitraum} alle?", "zeige_pruefungen", zeitraum="zeitraum"),
    P("Welche Arbeiten stehen {zeitraum} an?", "zeige_pruefungen", zeitraum="zeitraum"),
    P("Wann ist die nächste Arbeit in {fach}?", "zeige_pruefungen", fach="fach"),
    P("Wann schreiben wir {fach}?", "zeige_pruefungen", fach="fach"),
    P("Zeig mir alle Prüfungen", "zeige_pruefungen"),
    P("Was für Tests kommen {zeitraum}?", "zeige_pruefungen", zeitraum="zeitraum"),
    P("Haben wir {zeitraum} Klassenarbeiten?", "zeige_pruefungen", zeitraum="zeitraum"),
    P("Welche Prüfungen hab ich noch?", "zeige_pruefungen"),
]
ZEIGE_PR_EVAL = [P("Steht {zeitraum} irgendeine Klausur an?", "zeige_pruefungen", zeitraum="zeitraum")]

ZEIGE_SP = [
    P("Was hab ich {wann}?", "zeige_stundenplan", wann="wann"),
    P("Welche Stunden hab ich {wann}?", "zeige_stundenplan", wann="wann"),
    P("Zeig mir den Stundenplan für {wann}", "zeige_stundenplan", wann="wann"),
    P("Wann fängt die Schule {wann} an?", "zeige_stundenplan", wann="wann"),
    P("Fällt {wann} was aus?", "zeige_stundenplan", wann="wann"),
    P("Wie lange hab ich {wann} Schule?", "zeige_stundenplan", wann="wann"),
    P("Stundenplan", "zeige_stundenplan"),
]
ZEIGE_SP_EVAL = [P("Wann bin ich {wann} fertig?", "zeige_stundenplan", wann="wann")]

ZEIGE_NO = [
    P("Wie stehe ich in {fach}?", "zeige_noten", fach="fach"),
    P("Was ist mein Schnitt in {fach}?", "zeige_noten", fach="fach"),
    P("Zeig mir meine Noten", "zeige_noten"),
    P("Welche Noten hab ich in {fach}?", "zeige_noten", fach="fach"),
    P("Wie ist mein Durchschnitt?", "zeige_noten"),
]
ZEIGE_NO_EVAL = [P("Steh ich in {fach} eher gut oder schlecht?", "zeige_noten", fach="fach")]

ZEIGE_NZ = [
    P("Was hab ich mir für {fach} notiert?", "zeige_notizen", fach="fach"),
    P("Zeig mir meine Notizen für {zeitraum}", "zeige_notizen", zeitraum="zeitraum"),
    P("Was muss ich {zeitraum} mitnehmen?", "zeige_notizen", zeitraum="zeitraum"),
    P("Meine Notizen", "zeige_notizen"),
]
ZEIGE_NZ_EVAL = [P("Muss ich {zeitraum} irgendwas mitbringen?", "zeige_notizen", zeitraum="zeitraum")]

ALLE = [NOTIZ, NOTE, HAUSAUFGABE, PRUEFUNG, ZEIGE_HA, ZEIGE_PR, ZEIGE_SP, ZEIGE_NO, ZEIGE_NZ]
ALLE_EVAL = [NOTIZ_EVAL, NOTE_EVAL, HAUSAUFGABE_EVAL, PRUEFUNG_EVAL, ZEIGE_HA_EVAL, ZEIGE_PR_EVAL, ZEIGE_SP_EVAL,
             ZEIGE_NO_EVAL, ZEIGE_NZ_EVAL]
GEWICHTE = [4, 3, 3, 2, 2, 2, 1.5, 1, 1]

# ------------------------------------------------------------------ Erzeugen

UMLAUTE = str.maketrans({"ä": "ae", "ö": "oe", "ü": "ue", "Ä": "Ae", "Ö": "Oe", "Ü": "Ue", "ß": "ss"})


def fill(rng, eval_mode):
    faecher = FAECHER + (FAECHER_EVAL if eval_mode else [])
    return {
        "fach": rng.choice(faecher),
        "wann": rng.choice(WANN),
        "stunde": rng.choice(STUNDEN),
        "text": rng.choice(NOTIZEN + (NOTIZEN_EVAL if eval_mode else [])),
        "aufgabe": rng.choice(AUFGABEN + (AUFGABEN_EVAL if eval_mode else [])),
        "bis": rng.choice(WANN),
        "note": rng.choice(NOTEN),
        "art": None,  # passend zur Funktion, siehe unten
        "zeitraum": rng.choice(ZEITRAUM),
    }


def render(rng, pattern, eval_mode, noise):
    text, fn, args = pattern
    v = fill(rng, eval_mode)
    v["art"] = rng.choice(ARTEN_NOTE if fn == "note_eintragen" else ARTEN_PRUEFUNG)
    lower, no_umlaut, no_punct = noise
    if lower:
        text = text.lower()
        v = {k: (s.lower() if isinstance(s, str) else s) for k, s in v.items()}
    if no_umlaut:
        text = text.translate(UMLAUTE)
        v = {k: (s.translate(UMLAUTE) if isinstance(s, str) else s) for k, s in v.items()}
    if no_punct:
        # Satzzeichen nur aus dem Satzmuster entfernen, die Angaben (z. B. „5./6.“) bleiben
        for ch in "?!:,":
            text = text.replace(ch, "")
    sentence = text.format(**v)
    sentence = " ".join(sentence.split())
    call_args = {name: v[slot] for name, slot in args.items()}
    return sentence, {"name": fn, "arguments": call_args}


def noise_for(rng):
    return (rng.random() < 0.3, rng.random() < 0.08, rng.random() < 0.25)


def prefix(rng, sentence):
    p = rng.choice(VORSATZ)
    if not p:
        return sentence
    if p[0].isupper() and sentence[:1].isupper() and not p.endswith(", "):
        return p + sentence[0].lower() + sentence[1:]
    return p + (sentence[0].lower() + sentence[1:] if p.endswith(" ") else sentence)


def example(rng, groups, eval_mode):
    r = rng.random()
    if r < 0.07:
        # außerhalb der App: feste Antwort
        q = rng.choice(NICHT_ZUSTAENDIG_EVAL if eval_mode else NICHT_ZUSTAENDIG)
        if rng.random() < 0.3:
            q = q.lower()
        return q, [], OUT_OF_SCOPE
    if r < 0.17:
        # zwei Befehle in einem Satz
        g1, g2 = rng.choices(groups[:4], weights=GEWICHTE[:4], k=2)
        noise = noise_for(rng)
        s1, c1 = render(rng, rng.choice(g1), eval_mode, noise)
        s2, c2 = render(rng, rng.choice(g2), eval_mode, noise)
        joiner = rng.choice([" und gleichzeitig ", " und ", ". Außerdem ", ", und ", " und dann noch: ", ". Und "])
        if noise[0]:
            joiner = joiner.lower()
        if joiner.startswith(". ") and s2:
            s2 = s2[0].upper() + s2[1:] if not noise[0] else s2
        else:
            s2 = s2[0].lower() + s2[1:]
        return prefix(rng, s1 + joiner + s2), [c1, c2], None
    group = rng.choices(groups, weights=GEWICHTE, k=1)[0]
    sentence, call = render(rng, rng.choice(group), eval_mode, noise_for(rng))
    return prefix(rng, sentence), [call], None


def to_record(sentence, calls, text, split):
    messages = [
        {"role": "developer", "content": DEVELOPER},
        {"role": "user", "content": sentence},
    ]
    if calls:
        messages.append({"role": "assistant", "tool_calls": [{"type": "function", "function": c} for c in calls]})
    else:
        messages.append({"role": "assistant", "content": text})
    return {"metadata": split, "tools": TOOLS, "messages": messages}


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "dataset.jsonl")
    rng = random.Random(SEED)
    seen = set()
    rows = []
    # Trainingsbeispiele
    while len([r for r in rows if r["metadata"] == "train"]) < 7000:
        s, calls, text = example(rng, ALLE, False)
        if s in seen:
            continue
        seen.add(s)
        rows.append(to_record(s, calls, text, "train"))
    # Prüfbeispiele: nur Satzmuster, Fächer und Inhalte, die im Training nicht vorkamen
    eval_groups = [g + e for g, e in zip(ALLE, ALLE_EVAL)]
    n_eval = 0
    while n_eval < 500:
        if rng.random() < 0.6:
            group_i = rng.randrange(len(ALLE_EVAL))
            noise = noise_for(rng)
            s, call = render(rng, rng.choice(ALLE_EVAL[group_i]), True, noise)
            s, calls, text = prefix(rng, s), [call], None
        else:
            s, calls, text = example(rng, eval_groups, True)
        if s in seen:
            continue
        seen.add(s)
        rows.append(to_record(s, calls, text, "eval"))
        n_eval += 1
    rng.shuffle(rows)
    with open(out, "w", encoding="utf-8") as f:
        for r in rows:
            f.write(json.dumps(r, ensure_ascii=False) + "\n")
    print(f"{len(rows)} Beispiele geschrieben nach {out}")


if __name__ == "__main__":
    main()
