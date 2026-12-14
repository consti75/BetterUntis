package com.sapuseven.untis.core.model.region

/**
 * Die 16 Bundesländer (MEGA Untis): bestimmen Feiertage und Halbjahrestermine.
 * [code] ist das amtliche Kürzel, [displayName] der Name (Eigenname, wird nicht übersetzt).
 */
enum class GermanState(val code: String, val displayName: String) {
	BW("BW", "Baden-Württemberg"),
	BY("BY", "Bayern"),
	BE("BE", "Berlin"),
	BB("BB", "Brandenburg"),
	HB("HB", "Bremen"),
	HH("HH", "Hamburg"),
	HE("HE", "Hessen"),
	MV("MV", "Mecklenburg-Vorpommern"),
	NI("NI", "Niedersachsen"),
	NW("NW", "Nordrhein-Westfalen"),
	RP("RP", "Rheinland-Pfalz"),
	SL("SL", "Saarland"),
	SN("SN", "Sachsen"),
	ST("ST", "Sachsen-Anhalt"),
	SH("SH", "Schleswig-Holstein"),
	TH("TH", "Thüringen");

	companion object {
		fun fromCode(code: String?): GermanState? = entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
	}
}
