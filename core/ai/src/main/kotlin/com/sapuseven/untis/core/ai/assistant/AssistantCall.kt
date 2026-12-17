package com.sapuseven.untis.core.ai.assistant

/** Ein vom Modell erkannter Befehl, z. B. `notiz_eintragen(fach=Sport, wann=morgen, text=…)` */
data class AssistantCall(val name: String, val args: Map<String, String>) {
	fun arg(key: String): String? = args[key]?.trim()?.takeIf { it.isNotEmpty() }
}

/** Was das Modell aus einer Eingabe gemacht hat */
sealed interface AssistantResult {
	/** Ein oder mehrere Befehle (jeder bekommt in der App eine eigene Karte) */
	data class Calls(val calls: List<AssistantCall>) : AssistantResult

	/** Die Frage hat nichts mit der App zu tun */
	data object OutOfScope : AssistantResult

	/** Das Modell hat nichts Brauchbares geliefert */
	data class NotUnderstood(val raw: String) : AssistantResult
}

/** Namen der Werkzeuge – genau wie in tools/ki-training/tools.json */
object AssistantTools {
	const val NOTE_ADD = "notiz_eintragen"
	const val GRADE_ADD = "note_eintragen"
	const val HOMEWORK_ADD = "hausaufgabe_eintragen"
	const val EXAM_ADD = "pruefung_eintragen"
	const val SHOW_HOMEWORK = "zeige_hausaufgaben"
	const val SHOW_EXAMS = "zeige_pruefungen"
	const val SHOW_TIMETABLE = "zeige_stundenplan"
	const val SHOW_GRADES = "zeige_noten"
	const val SHOW_NOTES = "zeige_notizen"

	val ALL = setOf(NOTE_ADD, GRADE_ADD, HOMEWORK_ADD, EXAM_ADD, SHOW_HOMEWORK, SHOW_EXAMS, SHOW_TIMETABLE, SHOW_GRADES, SHOW_NOTES)

	/** Antwort des Modells bei Fragen, die nicht zur App gehören */
	const val OUT_OF_SCOPE = "NICHT_ZUSTAENDIG"

	/** Systemanweisung – genau wie beim Training (generate_dataset.py, DEVELOPER) */
	const val DEVELOPER = "You are a model that can do function calling with the following functions"
}
