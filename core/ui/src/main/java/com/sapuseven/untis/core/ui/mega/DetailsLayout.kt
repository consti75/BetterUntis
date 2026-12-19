package com.sapuseven.untis.core.ui.mega

import androidx.annotation.StringRes
import com.sapuseven.untis.core.ui.R

/**
 * MEGA Untis: die Blöcke (Karten) der Stunden-Details.
 * @property defaultWidth Breite in Sechsteln der Zeile (6 = ganze Breite, 3 = halbe)
 */
enum class DetailsBlock(@StringRes val label: Int, val defaultWidth: Int = DetailsLayout.FULL) {
	TEACHER(R.string.core_ui_mega_details_block_teacher),
	CLASS(R.string.core_ui_mega_details_block_class, DetailsLayout.HALF),
	ROOM(R.string.core_ui_mega_details_block_room, DetailsLayout.HALF),
	INFO(R.string.core_ui_mega_details_block_info),
	TEAMS(R.string.core_ui_mega_details_block_teams),
	TOPIC(R.string.core_ui_mega_details_block_topic),
	TEACHER_NOTE(R.string.core_ui_mega_details_block_teacher_note),
	HOMEWORK(R.string.core_ui_mega_details_block_homework),
	MY_NOTE(R.string.core_ui_mega_details_block_my_note),
	LATENESS(R.string.core_ui_mega_details_block_lateness),
}

/**
 * Reihenfolge, Sichtbarkeit, Breite und Größe der Blöcke in den Stunden-Details. Die Blöcke werden
 * nacheinander in Zeilen gelegt; passen zwei schmale nebeneinander, stehen sie in einer Zeile.
 *
 * Gespeichert als Text, z. B. "TEACHER,CLASS#3,-INFO,TOPIC@90#3" ("-" = ausgeblendet, "@90" = 90 %
 * groß, "#3" = Breite 3/6). Fehlende Blöcke werden in der Standard-Reihenfolge angehängt, unbekannte
 * ignoriert; das frühere "PEOPLE" wird zu Lehrkraft, Klasse und Raum.
 */
data class DetailsLayout(
	val order: List<DetailsBlock> = DetailsBlock.entries,
	val hidden: Set<DetailsBlock> = emptySet(),
	/** Größe in Prozent (fehlt = 100 %) */
	val sizes: Map<DetailsBlock, Int> = emptyMap(),
	/** Breite in Sechsteln (fehlt = [DetailsBlock.defaultWidth]) */
	val widths: Map<DetailsBlock, Int> = emptyMap(),
) {
	val visible: List<DetailsBlock> get() = order.filterNot { it in hidden }

	fun sizeOf(block: DetailsBlock): Int = sizes[block] ?: 100

	fun widthOf(block: DetailsBlock): Int = widths[block] ?: block.defaultWidth

	fun isDefault(): Boolean = order == DetailsBlock.entries && hidden.isEmpty() &&
		sizes.values.all { it == 100 } && widths.all { (block, width) -> width == block.defaultWidth }

	fun serialize(): String =
		if (isDefault()) "" else order.joinToString(",") { block ->
			buildString {
				if (block in hidden) append('-')
				append(block.name)
				sizeOf(block).takeIf { it != 100 }?.let { append('@').append(it) }
				widthOf(block).takeIf { it != block.defaultWidth }?.let { append('#').append(it) }
			}
		}

	fun withSize(block: DetailsBlock, percent: Int): DetailsLayout {
		val clamped = percent.coerceIn(MIN_SIZE, MAX_SIZE)
		return copy(sizes = if (clamped == 100) sizes - block else sizes + (block to clamped))
	}

	fun withWidth(block: DetailsBlock, width: Int): DetailsLayout {
		val snapped = snapWidth(width)
		return copy(widths = if (snapped == block.defaultWidth) widths - block else widths + (block to snapped))
	}

	fun move(block: DetailsBlock, by: Int): DetailsLayout = moveTo(block, order.indexOf(block) + by)

	/** Block an eine neue Stelle setzen (die anderen rücken nach) */
	fun moveTo(block: DetailsBlock, index: Int): DetailsLayout {
		val from = order.indexOf(block)
		val to = index.coerceIn(0, order.lastIndex)
		if (from < 0 || from == to) return this
		return copy(order = order.toMutableList().apply { add(to, removeAt(from)) })
	}

	fun toggle(block: DetailsBlock): DetailsLayout =
		copy(hidden = if (block in hidden) hidden - block else hidden + block)

	/**
	 * Teilt die gezeigten Blöcke in Zeilen auf: der Reihe nach, solange die Breiten in eine Zeile
	 * (6 Sechstel) passen.
	 */
	fun rows(blocks: List<DetailsBlock>): List<List<DetailsBlock>> {
		val rows = ArrayList<List<DetailsBlock>>()
		var current = ArrayList<DetailsBlock>()
		var used = 0
		blocks.forEach { block ->
			val width = widthOf(block)
			if (current.isNotEmpty() && used + width > FULL) {
				rows += current
				current = ArrayList()
				used = 0
			}
			current += block
			used += width
		}
		if (current.isNotEmpty()) rows += current
		return rows
	}

	companion object {
		const val MIN_SIZE = 70
		const val MAX_SIZE = 130
		const val FULL = 6
		const val HALF = 3

		/** Mögliche Breiten: ein Drittel, halb, zwei Drittel, ganz */
		val WIDTHS = listOf(2, 3, 4, 6)

		fun snapWidth(width: Int): Int = WIDTHS.minWith(compareBy<Int>({ kotlin.math.abs(it - width) }, { -it }))

		fun parse(text: String?): DetailsLayout {
			if (text.isNullOrBlank()) return DetailsLayout()
			val order = ArrayList<DetailsBlock>()
			val hidden = HashSet<DetailsBlock>()
			val sizes = HashMap<DetailsBlock, Int>()
			val widths = HashMap<DetailsBlock, Int>()
			text.split(',').forEach { raw ->
				val token = raw.trim()
				val name = token.removePrefix("-").substringBefore('@').substringBefore('#')
				val blocks = if (name == "PEOPLE") listOf(DetailsBlock.TEACHER, DetailsBlock.CLASS, DetailsBlock.ROOM)
				else listOfNotNull(DetailsBlock.entries.firstOrNull { it.name == name })
				val size = token.substringAfter('@', "").substringBefore('#').toIntOrNull()
				val width = token.substringAfter('#', "").toIntOrNull()
				blocks.forEach { block ->
					if (block in order) return@forEach
					order += block
					if (token.startsWith("-")) hidden += block
					size?.coerceIn(MIN_SIZE, MAX_SIZE)?.takeIf { it != 100 }?.let { sizes[block] = it }
					width?.let(::snapWidth)?.takeIf { it != block.defaultWidth }?.let { widths[block] = it }
				}
			}
			DetailsBlock.entries.forEach { if (it !in order) order += it }
			return DetailsLayout(order, hidden, sizes, widths)
		}
	}
}

/**
 * MEGA Untis: Standard-Anordnung für alle Fächer plus eigene Anordnungen für einzelne Fächer
 * (Schlüssel = Kurzname des Fachs). Fächer ohne eigene Anordnung nehmen den Standard.
 */
data class DetailsLayouts(
	val standard: DetailsLayout = DetailsLayout(),
	val subjects: Map<String, DetailsLayout> = emptyMap(),
) {
	fun forSubject(subject: String?): DetailsLayout = subject?.let { subjects[it] } ?: standard

	fun hasOwn(subject: String?): Boolean = subject != null && subject in subjects

	/** Anordnung setzen – `null` = Standard, sonst nur für dieses Fach */
	fun with(subject: String?, layout: DetailsLayout): DetailsLayouts =
		if (subject == null) copy(standard = layout) else copy(subjects = subjects + (subject to layout))

	/** Fach nimmt wieder den Standard */
	fun without(subject: String): DetailsLayouts = copy(subjects = subjects - subject)

	fun serializeSubjects(): String = subjects.entries.sortedBy { it.key }.joinToString("\n") { (subject, layout) ->
		subject.replace('\t', ' ').replace('\n', ' ') + "\t" + layout.serialize()
	}

	companion object {
		fun parse(standard: String?, subjects: String?): DetailsLayouts = DetailsLayouts(
			standard = DetailsLayout.parse(standard),
			subjects = subjects.orEmpty().lines().mapNotNull { line ->
				val subject = line.substringBefore('\t', "")
				if (subject.isBlank()) null else subject to DetailsLayout.parse(line.substringAfter('\t'))
			}.toMap()
		)
	}
}
