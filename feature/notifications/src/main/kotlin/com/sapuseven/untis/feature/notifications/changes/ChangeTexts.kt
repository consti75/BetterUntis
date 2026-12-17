package com.sapuseven.untis.feature.notifications.changes

import android.content.Context
import android.text.format.DateFormat
import com.sapuseven.untis.core.ui.utils.AppLanguage
import com.sapuseven.untis.feature.notifications.R
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * MEGA Untis: Texte der Änderungs-Meldungen in der eingestellten App-Sprache.
 * [GERMAN] ist der feste deutsche Satz (für Tests); in der App kommt [from] zum Einsatz.
 */
data class ChangeTexts(
	val cancelled: String,
	val added: String,
	val removed: String,
	val restored: String,
	val examAdded: String,
	val teacherAbsent: String,
	val examRemoved: String,
	val subjectChange: String,
	val substitution: String,
	val roomChange: String,
	val newInfo: String,
	val labelSubject: String,
	val labelTeacher: String,
	val labelRoom: String,
	val labelInfo: String,
	/** „Lehrkraft: MÜL fehlt“ – %1$s = Bezeichnung, %2$s = Lehrkräfte */
	val teacherMissing: String,
	val lesson: String,
	val today: String,
	val tomorrow: String,
	val dayAfterTomorrow: String,
	/** „3. Std“ – %1$s = Nummer der Stunde */
	val period: String,
	/** „1.–2. Std“ – %1$s = erste, %2$s = letzte Stunde */
	val periodRange: String = "%1\$s.–%2\$s. Std",
	val dateLabel: (LocalDate) -> String,
) {
	fun teacherMissing(names: String) = String.format(teacherMissing, labelTeacher, names)
	fun period(label: String) = String.format(period, label)
	fun periodRange(first: String, last: String) = String.format(periodRange, first, last)

	companion object {
		val GERMAN = ChangeTexts(
			cancelled = "fällt aus",
			added = "zusätzliche Stunde",
			removed = "nicht mehr im Plan",
			restored = "findet wieder statt",
			examAdded = "Prüfung eingetragen",
			teacherAbsent = "Lehrkraft fehlt (noch keine Vertretung)",
			examRemoved = "Prüfung entfernt",
			subjectChange = "Fachänderung",
			substitution = "Vertretung",
			roomChange = "Raumänderung",
			newInfo = "neue Info",
			labelSubject = "Fach",
			labelTeacher = "Lehrkraft",
			labelRoom = "Raum",
			labelInfo = "Info",
			teacherMissing = "%1\$s: %2\$s fehlt",
			lesson = "Stunde",
			today = "Heute",
			tomorrow = "Morgen",
			dayAfterTomorrow = "Übermorgen",
			period = "%1\$s. Std",
			dateLabel = { date ->
				"${germanWeekday(date.dayOfWeek)} ${date.dayOfMonth.toString().padStart(2, '0')}.${date.monthNumber.toString().padStart(2, '0')}."
			},
		)

		private fun germanWeekday(day: DayOfWeek) = when (day) {
			DayOfWeek.MONDAY -> "Mo"
			DayOfWeek.TUESDAY -> "Di"
			DayOfWeek.WEDNESDAY -> "Mi"
			DayOfWeek.THURSDAY -> "Do"
			DayOfWeek.FRIDAY -> "Fr"
			DayOfWeek.SATURDAY -> "Sa"
			else -> "So"
		}

		/** Texte in der Sprache der App (auch außerhalb der Oberfläche, z. B. im Hintergrund) */
		fun from(context: Context): ChangeTexts {
			val c = AppLanguage.localized(context)
			val locale: Locale = c.resources.configuration.let {
				androidx.core.os.ConfigurationCompat.getLocales(it)[0]
			} ?: Locale.getDefault()
			val dateFormat = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEddMM"), locale)
			return ChangeTexts(
				cancelled = c.getString(R.string.feature_notifications_mega_change_cancelled),
				added = c.getString(R.string.feature_notifications_mega_change_added),
				removed = c.getString(R.string.feature_notifications_mega_change_removed),
				restored = c.getString(R.string.feature_notifications_mega_change_restored),
				examAdded = c.getString(R.string.feature_notifications_mega_change_exam_added),
				teacherAbsent = c.getString(R.string.feature_notifications_mega_change_teacher_absent),
				examRemoved = c.getString(R.string.feature_notifications_mega_change_exam_removed),
				subjectChange = c.getString(R.string.feature_notifications_mega_change_subject),
				substitution = c.getString(R.string.feature_notifications_mega_change_substitution),
				roomChange = c.getString(R.string.feature_notifications_mega_change_room),
				newInfo = c.getString(R.string.feature_notifications_mega_change_new_info),
				labelSubject = c.getString(R.string.feature_notifications_mega_change_label_subject),
				labelTeacher = c.getString(R.string.feature_notifications_mega_change_label_teacher),
				labelRoom = c.getString(R.string.feature_notifications_mega_change_label_room),
				labelInfo = c.getString(R.string.feature_notifications_mega_change_label_info),
				teacherMissing = c.getString(R.string.feature_notifications_mega_change_teacher_missing),
				lesson = c.getString(R.string.feature_notifications_mega_change_lesson),
				today = c.getString(R.string.feature_notifications_mega_change_today),
				tomorrow = c.getString(R.string.feature_notifications_mega_change_tomorrow),
				dayAfterTomorrow = c.getString(R.string.feature_notifications_mega_change_day_after_tomorrow),
				period = c.getString(R.string.feature_notifications_mega_change_period),
				periodRange = c.getString(R.string.feature_notifications_mega_change_period_range),
				dateLabel = { date -> date.toJavaLocalDate().format(dateFormat) },
			)
		}
	}
}
