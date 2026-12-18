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
 * Reihenfolge, Sichtbarkeit und Größe der Blöcke in den Stunden-Details. Gespeichert als Text, z. B.
 * "PEOPLE,-INFO,TOPIC@90" ("-" = ausgeblendet, "@90" = 90 % groß). Fehlende (z. B. neu
 * hinzugekommene) Blöcke werden in der Standard-Reihenfolge angehängt, unbekannte ignoriert.
 */
data class DetailsLayout(
	val order: List<DetailsBlock> = DetailsBlock.entries,
	val hidden: Set<DetailsBlock> = emptySet(),
	/** Größe in Prozent (fehlt = 100 %) */
	val sizes: Map<DetailsBlock, Int> = emptyMap(),
) {
	val visible: List<DetailsBlock> get() = order.filterNot { it in hidden }

	fun sizeOf(block: DetailsBlock): Int = sizes[block] ?: 100

	fun isDefault(): Boolean = order == DetailsBlock.entries && hidden.isEmpty() && sizes.values.all { it == 100 }

	fun serialize(): String =
		if (isDefault()) "" else order.joinToString(",") { block ->
			(if (block in hidden) "-" else "") + block.name + sizeOf(block).let { if (it != 100) "@$it" else "" }
		}

	fun withSize(block: DetailsBlock, percent: Int): DetailsLayout {
		val clamped = percent.coerceIn(MIN_SIZE, MAX_SIZE)
		return copy(sizes = if (clamped == 100) sizes - block else sizes + (block to clamped))
	}

	fun move(block: DetailsBlock, by: Int): DetailsLayout {
		val from = order.indexOf(block)
		val to = (from + by).coerceIn(0, order.lastIndex)
		if (from < 0 || from == to) return this
		return copy(order = order.toMutableList().apply { add(to, removeAt(from)) })
	}

	fun toggle(block: DetailsBlock): DetailsLayout =
		copy(hidden = if (block in hidden) hidden - block else hidden + block)

	companion object {
		const val MIN_SIZE = 70
		const val MAX_SIZE = 130

		fun parse(text: String?): DetailsLayout {
			if (text.isNullOrBlank()) return DetailsLayout()
			val order = ArrayList<DetailsBlock>()
			val hidden = HashSet<DetailsBlock>()
			val sizes = HashMap<DetailsBlock, Int>()
			text.split(',').forEach { raw ->
				val token = raw.trim()
				val name = token.removePrefix("-").substringBefore('@')
				val block = DetailsBlock.entries.firstOrNull { it.name == name } ?: return@forEach
				if (block in order) return@forEach
				order += block
				if (token.startsWith("-")) hidden += block
				token.substringAfter('@', "").toIntOrNull()?.let { size ->
					size.coerceIn(MIN_SIZE, MAX_SIZE).takeIf { it != 100 }?.let { sizes[block] = it }
				}
			}
			DetailsBlock.entries.forEach { if (it !in order) order += it }
			return DetailsLayout(order, hidden, sizes)
		}
	}
}
