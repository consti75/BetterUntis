package com.sapuseven.untis.core.ui.mega

import androidx.annotation.StringRes
import com.sapuseven.untis.core.ui.R

/** MEGA Untis: die Blöcke (Karten) der Stunden-Details */
enum class DetailsBlock(@StringRes val label: Int) {
	PEOPLE(R.string.core_ui_mega_details_block_people),
	INFO(R.string.core_ui_mega_details_block_info),
	TEAMS(R.string.core_ui_mega_details_block_teams),
	TOPIC(R.string.core_ui_mega_details_block_topic),
	TEACHER_NOTE(R.string.core_ui_mega_details_block_teacher_note),
	HOMEWORK(R.string.core_ui_mega_details_block_homework),
	MY_NOTE(R.string.core_ui_mega_details_block_my_note),
	LATENESS(R.string.core_ui_mega_details_block_lateness),
}

/**
 * Reihenfolge und Sichtbarkeit der Blöcke in den Stunden-Details. Gespeichert als Text, z. B.
 * "PEOPLE,-INFO,TOPIC" ("-" = ausgeblendet). Fehlende (z. B. neu hinzugekommene) Blöcke werden in
 * der Standard-Reihenfolge angehängt, unbekannte ignoriert.
 */
data class DetailsLayout(
	val order: List<DetailsBlock> = DetailsBlock.entries,
	val hidden: Set<DetailsBlock> = emptySet(),
) {
	val visible: List<DetailsBlock> get() = order.filterNot { it in hidden }

	fun isDefault(): Boolean = order == DetailsBlock.entries && hidden.isEmpty()

	fun serialize(): String =
		if (isDefault()) "" else order.joinToString(",") { (if (it in hidden) "-" else "") + it.name }

	fun move(block: DetailsBlock, by: Int): DetailsLayout {
		val from = order.indexOf(block)
		val to = (from + by).coerceIn(0, order.lastIndex)
		if (from < 0 || from == to) return this
		return copy(order = order.toMutableList().apply { add(to, removeAt(from)) })
	}

	fun toggle(block: DetailsBlock): DetailsLayout =
		copy(hidden = if (block in hidden) hidden - block else hidden + block)

	companion object {
		fun parse(text: String?): DetailsLayout {
			if (text.isNullOrBlank()) return DetailsLayout()
			val order = ArrayList<DetailsBlock>()
			val hidden = HashSet<DetailsBlock>()
			text.split(',').forEach { token ->
				val name = token.trim().removePrefix("-")
				val block = DetailsBlock.entries.firstOrNull { it.name == name } ?: return@forEach
				if (block in order) return@forEach
				order += block
				if (token.trim().startsWith("-")) hidden += block
			}
			DetailsBlock.entries.forEach { if (it !in order) order += it }
			return DetailsLayout(order, hidden)
		}
	}
}
