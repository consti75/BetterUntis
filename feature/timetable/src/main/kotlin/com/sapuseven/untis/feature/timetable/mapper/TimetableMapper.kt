package com.sapuseven.untis.feature.timetable.mapper

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.domain.timetable.ELEMENT_NAME_SEPARATOR
import com.sapuseven.untis.core.domain.timetable.classes
import com.sapuseven.untis.core.domain.timetable.rooms
import com.sapuseven.untis.core.domain.timetable.subjects
import com.sapuseven.untis.core.domain.timetable.teachers
import com.sapuseven.untis.core.domain.timetable.toShortString
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.feature.timetable.weekview.EventStyle
import com.sapuseven.untis.core.domain.timetable.isCancelled
import com.sapuseven.untis.core.domain.timetable.isExam
import com.sapuseven.untis.core.domain.timetable.isIrregular
import com.sapuseven.untis.core.domain.timetable.isTeacherAbsent
import com.sapuseven.untis.core.domain.timetable.isProjected
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.sapuseven.untis.core.ui.timetable.TimetableColors
import com.sapuseven.untis.feature.timetable.weekview.WeekViewEvent
import javax.inject.Inject

class TimetableMapper @Inject constructor(
	private val userRepository: UserRepository,
	private val userSettingsDataSource: UserSettingsDataSource
) {
	fun mapPeriodToWeekViewEvent(
		period: Period,
		contextType: ElementType? = null,
		includeReplacements: Boolean = true,
	): WeekViewEvent<Period> = WeekViewEvent(
		id = period.id,
		title = period.subjects.toShortString(),
		top = (
			if (contextType == ElementType.TEACHER)
				period.classes.toShortAnnotatedString(includeReplacements)
			else
				period.teachers.toShortAnnotatedString(includeReplacements)
			),
		bottom = (
			if (contextType == ElementType.ROOM)
				period.classes.toShortAnnotatedString(includeReplacements)
			else
				period.rooms.toShortAnnotatedString(includeReplacements)
			),
		//eventStyle = getColorScheme(userSettings, period),
		eventStyle = eventStyleFor(period),
		start = period.startDateTime,
		end = period.endDateTime,
		data = period
	)

	/** Ausgeschriebene Fachnamen, z. B. "Mathematik" statt "M" (falls bekannt, sonst Kürzel) */
	fun longSubjectTitle(period: Period): String =
		period.subjects.joinToString(", ") { subject ->
			(subject.longName.takeIf { it.isNotBlank() } ?: subject.shortName)
				// "Religion - evangelisch" → zwei Zeilen "Religion" / "evangelisch"
				.replace(" - ", "\n").replace(" – ", "\n")
		}

	/**
	 * Farbe einer Stunde je nach Status und Design-Einstellungen.
	 * Reihenfolge = Priorität: Ausfall > Prüfung > Lehrkraft fehlt > Änderung > normal.
	 */
	fun eventStyleFor(period: Period, colors: TimetableColors = TimetableColors.from(null)): EventStyle = when {
		period.isProjected() && colors.projected != null -> EventStyle.Custom(Color(colors.projected!!))
			.withTextStyle(TextStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
		period.isProjected() -> colors.regularColorFor(period.mainSubjectShortName())
			?.let { argb -> EventStyle.Dimmed { Color(argb) } }
			?: EventStyle.Dimmed { it.primary }
		period.isCancelled() -> EventStyle.Custom(Color(colors.cancelled)).let {
			if (colors.strikeCancelled) it.withTextStyle(TextStyle(textDecoration = TextDecoration.LineThrough)) else it
		}
		period.isExam() -> EventStyle.Custom(Color(colors.exam))
		period.isTeacherAbsent() -> EventStyle.Custom(Color(colors.teacherAbsent))
		period.isIrregular() -> EventStyle.Custom(Color(colors.irregular))
		else -> colors.regularColorFor(period.mainSubjectShortName())
			?.let { EventStyle.Custom(Color(it)) }
			?: EventStyle.ThemePrimary
	}

	/**
	 * Eigenes Fach-Bild für diese Stunde (MEGA Untis). Nur bei normalen Stunden und Vorschau-Stunden –
	 * Ausfall, Prüfung, Lehrkraft fehlt und Änderungen behalten ihre Statusfarbe.
	 */
	fun subjectImageFor(period: Period, colors: TimetableColors): String? {
		if (colors.subjectImages.isEmpty()) return null
		if (period.isCancelled() || period.isExam() || period.isTeacherAbsent() || period.isIrregular()) return null
		return colors.subjectImageFor(period.mainSubjectShortName())
	}

	/** Stil für Stunden mit Bild: weiße Schrift mit Schatten, dunkle Grundfarbe solange das Bild lädt */
	fun imageEventStyle(period: Period): EventStyle = EventStyle.Custom(
		Color(0xFF37474F),
		TextStyle(
			color = Color.White,
			shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.85f), androidx.compose.ui.geometry.Offset(0f, 1f), 6f),
			fontStyle = if (period.isProjected()) androidx.compose.ui.text.font.FontStyle.Italic else null,
		)
	)

	private fun Period.mainSubjectShortName(): String? =
		(subjects.firstOrNull { !it.replaced } ?: subjects.firstOrNull())?.shortName

	/**
	 * Prepares periods for further processing or displaying.
	 *
	 * This function filters out items that should be hidden and merges multi-hour periods.
	 *
	 * @param items List of items that should be prepared
	 * @param hideCancelled Whether cancelled items should be removed
	 * @return A list of prepared items
	 */
	/*fun preparePeriods(
		items: List<Period>,
		hideCancelled: Boolean
	): List<Period> = items
		.filterPeriods(hideCancelled)

	suspend fun mapTimetablePeriodsToWeekViewEvents(
		items: List<Period>,
		contextType: ElementType,
		allElements: Map<ElementType, List<Element>>,
	): List<WeekViewEvent<Period>> {
		waitForSettings().apply {
			return preparePeriods(items.mapToPeriodItems(allElements), UserSettings.getTimetableHideCancelled)
				.mapToEvents(
					userSettings = this,
					contextType = contextType,
				)
				.prepareEvents(
					UserSettings.getTimetableSubstitutionsIrregular,
					UserSettings.getTimetableBackgroundIrregular
				)
		}
	}

	private suspend fun waitForSettings() = userSettingsDataSource.getSettings().filterNotNull().first()

	private fun List<Period>.mapToPeriodItems(allElements: Map<ElementType, List<Element>>): List<Period> = map {
		Period(
			elements = it.elements.map { element ->
				PeriodElementEntity(allElements = allElements, periodElement = element)
			},
			originalPeriod = it
		)
	}

	private fun List<Period>.mapToEvents(
		userSettings: UserSettings,
		contextType: ElementType,
		includeOrgIds: Boolean = true,
	): List<WeekViewEvent<Period>> {
		return map {
			with(it) {
				WeekViewEvent(
					title = subjects.toShortString(),
					top = (
							if (contextType == ElementType.TEACHER)
								classes.getShortAnnotatedString(includeOrgIds)
							else
								teachers.getShortAnnotatedString(includeOrgIds)
							),
					bottom = (
							if (contextType == ElementType.ROOM)
								classes.getShortAnnotatedString(includeOrgIds)
							else
								rooms.getShortAnnotatedString(includeOrgIds)
							),
					eventStyle = getColorScheme(userSettings, this),
					start = originalPeriod.startDateTime,
					end = originalPeriod.endDateTime,
					data = this
				)
			}
		}
	}

	private fun getColorScheme(
		userSettings: UserSettings,
		periodItem: Period,
	): EventStyle = with(userSettings) {
		val subject = periodItem.subjects.firstOrNull()?.entity

		val defaultColor = EventStyle.Custom(
			color = Color((subject?.backColor ?: periodItem.originalPeriod.backColor).toColorInt()),
			textStyle = TextStyle(
				color = androidx.compose.ui.graphics.Color(
					(subject?.foreColor ?: periodItem.originalPeriod.foreColor).toColorInt()
				)
			)
		)

		val regularColor =
			EventStyle.Custom(Color(backgroundRegular)).withDefault(hasBackgroundRegular(), EventStyle.ThemePrimary)
		// Standardfarben wie in der offiziellen Untis-Ansicht; in den Einstellungen weiterhin änderbar
		val examColor = if (hasBackgroundExam()) EventStyle.Custom(Color(backgroundExam)) else EventStyle.Custom(COLOR_EXAM)
		val cancelledColor = if (hasBackgroundCancelled()) EventStyle.Custom(Color(backgroundCancelled)) else EventStyle.Custom(COLOR_CANCELLED)
		val irregularColor = if (hasBackgroundIrregular()) EventStyle.Custom(Color(backgroundIrregular)) else EventStyle.Custom(COLOR_IRREGULAR)
		val teacherAbsentColor = EventStyle.Custom(COLOR_TEACHER_ABSENT)

		return when {
			periodItem.isCancelled() -> (if (schoolBackgroundList.contains("cancelled")) defaultColor else cancelledColor)
			periodItem.isExam() -> if (schoolBackgroundList.contains("exam")) defaultColor else examColor
			periodItem.isTeacherAbsent() -> teacherAbsentColor
			periodItem.isIrregular() -> if (schoolBackgroundList.contains("irregular")) defaultColor else irregularColor
			else -> if (schoolBackgroundList.contains("regular")) defaultColor else regularColor
		}.withTextStyle(TextStyle(textDecoration = if (periodItem.isCancelled()) TextDecoration.Companion.LineThrough else TextDecoration.Companion.None))
	}

	/**
	 * Prepares the items for the timetable.
	 *
	 * This function filters out items that should be hidden
	 *
	 * @param hideCancelled Whether cancelled items should be removed
	 * @return A list of prepared items
	 */
	private fun List<Period>.filterPeriods(
		hideCancelled: Boolean,
	): List<Period> = mapNotNull { item ->
		if (hideCancelled && item.originalPeriod.`is`(PeriodState.CANCELLED)) return@mapNotNull null
		item
	}

	/**
	 * Prepares the items for the timetable.
	 *
	 * This function marks items as irregular when they match certain rules
	 *
	 * @param substitutionsIrregular Whether items with substitutions should be marked as irregular
	 * @param backgroundIrregular Whether irregular items should have a different background color
	 * @return A list of prepared items
	 */
	private fun List<WeekViewEvent<Period>>.prepareEvents(
		substitutionsIrregular: Boolean,
		backgroundIrregular: Boolean
	): List<WeekViewEvent<Period>> = mapNotNull { item ->
		if (substitutionsIrregular) {
			item.data?.apply {
				forceIrregular =
					classes.any { it.replacementEntity != null }
						|| teachers.any { it.replacementEntity != null }
						|| subjects.any { it.replacementEntity != null }
						|| rooms.any { it.replacementEntity != null }
				//TODO|| backgroundIrregular.getValue() && item.data.element.backColor != UNTIS_DEFAULT_COLOR
			}
		}
		item
	}

	private fun List<Period>.mergePeriods(days: List<Day>): List<Period> {
		val itemGrid: Array<Array<MutableList<Period>>> =
			Array(days.size) { Array(days.maxByOrNull { it.units.size }!!.units.size) { mutableListOf() } }
		val leftover: MutableList<Period> = mutableListOf()

		// TODO: Check if the day from the Untis API is always an english string
		val firstDayOfWeek =
			DayOfWeek.MONDAY //DateTimeFormat.forPattern("EEE").withLocale(Locale.ENGLISH).parseDateTime(days.first().day).dayOfWeek

		// Put all items into a two dimensional array depending on day and hour
		forEach { item ->
			val startDateTime = item.originalPeriod.startDateTime
			val endDateTime = item.originalPeriod.endDateTime

			val day = endDateTime.dayOfWeek.value - firstDayOfWeek.value

			if (day < 0 || day >= days.size) return@forEach

			val thisUnitStartIndex = days[day].units.indexOfFirst {
				it.startTime.truncatedTo(ChronoUnit.MINUTES)
					.equals(startDateTime.toLocalTime().truncatedTo(ChronoUnit.MINUTES))
			}

			val thisUnitEndIndex = days[day].units.indexOfFirst {
				it.endTime.truncatedTo(ChronoUnit.MINUTES)
					.equals(endDateTime.toLocalTime().truncatedTo(ChronoUnit.MINUTES))
			}

			if (thisUnitStartIndex != -1 && thisUnitEndIndex != -1) itemGrid[day][thisUnitStartIndex].add(
				item
			)
			else leftover.add(item)
		}

		val newItems = itemGrid.flatMap { unitsOfDay ->
			unitsOfDay.flatMapIndexed { unitIndex, items ->
				items.onEach {
					var i = 1
					while (unitIndex + i < unitsOfDay.size && it.mergeWith(unitsOfDay[unitIndex + i])) i++
				}
			}
		}.toMutableList()

		newItems.addAll(leftover) // Add items that didn't fit inside the timegrid. These will always be single lessons.

		return newItems
	}*/
}

private fun List<Element>.toShortAnnotatedString(showReplacements: Boolean): AnnotatedString {
	return buildAnnotatedString {
		forEach {
			if (this.length > 0) append(ELEMENT_NAME_SEPARATOR)
			append(it.shortName)

			if (showReplacements && it.replaced) {
				append(ELEMENT_NAME_SEPARATOR)
				withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
					append(it.shortName)
				}
			}
		}
	}
}

