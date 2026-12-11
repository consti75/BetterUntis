package com.sapuseven.untis.di

import com.sapuseven.untis.feature.notifications.lateness.TeacherLatenessWatch
import com.sapuseven.untis.wear.TeacherLatenessWatchImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Uhr-App (Wear OS) – MEGA Untis */
@Module
@InstallIn(SingletonComponent::class)
interface WearModule {
	@Binds
	fun bindTeacherLatenessWatch(impl: TeacherLatenessWatchImpl): TeacherLatenessWatch
}
