package com.sapuseven.untis.feature.notifications

import com.sapuseven.untis.core.domain.changes.ChangeWatchController
import com.sapuseven.untis.feature.notifications.changes.ChangeWatchControllerImpl
import com.sapuseven.untis.core.domain.worker.TimetableHandler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
interface NotificationModule {
	@Binds
	@IntoSet
	fun bindNotificationScheduler(impl: NotificationScheduler): TimetableHandler

	/** Empfänger für gefundene Stundenplan-Änderungen (Widgets, Wecker …); darf leer sein */
	@dagger.multibindings.Multibinds
	fun timetableUpdateListeners(): Set<com.sapuseven.untis.core.domain.changes.TimetableUpdateListener>

	@Binds
	@IntoSet
	fun bindWakeUpAlarmHandler(impl: com.sapuseven.untis.feature.notifications.wakeup.WakeUpAlarmControllerImpl): TimetableHandler

	@Binds
	@IntoSet
	fun bindWakeUpAlarmUpdateListener(
		impl: com.sapuseven.untis.feature.notifications.wakeup.WakeUpAlarmControllerImpl
	): com.sapuseven.untis.core.domain.changes.TimetableUpdateListener

	@Binds
	fun bindWakeUpAlarmController(
		impl: com.sapuseven.untis.feature.notifications.wakeup.WakeUpAlarmControllerImpl
	): com.sapuseven.untis.core.domain.wakeup.WakeUpAlarmController

	@Binds
	fun bindChangeWatchController(impl: ChangeWatchControllerImpl): ChangeWatchController

	@Binds
	@IntoSet
	fun bindTeacherLatenessHandler(
		impl: com.sapuseven.untis.feature.notifications.lateness.TeacherLatenessPromptControllerImpl
	): TimetableHandler

	@Binds
	@IntoSet
	fun bindTeacherLatenessUpdateListener(
		impl: com.sapuseven.untis.feature.notifications.lateness.TeacherLatenessPromptControllerImpl
	): com.sapuseven.untis.core.domain.changes.TimetableUpdateListener

	@Binds
	fun bindTeacherLatenessPromptController(
		impl: com.sapuseven.untis.feature.notifications.lateness.TeacherLatenessPromptControllerImpl
	): com.sapuseven.untis.core.domain.lateness.TeacherLatenessPromptController

	@Binds
	fun bindHomeworkReminderController(
		impl: com.sapuseven.untis.feature.notifications.homework.HomeworkReminderControllerImpl
	): com.sapuseven.untis.core.domain.homework.HomeworkReminderController

	@Binds
	fun bindLessonNoteReminderController(
		impl: com.sapuseven.untis.feature.notifications.notes.LessonNoteReminderControllerImpl
	): com.sapuseven.untis.core.domain.notes.LessonNoteReminderController

	@Binds
	fun bindNewContentController(
		impl: com.sapuseven.untis.feature.notifications.newcontent.NewContentControllerImpl
	): com.sapuseven.untis.core.domain.newcontent.NewContentController
}
