package com.sapuseven.untis.di

import com.sapuseven.untis.core.domain.changes.TimetableUpdateListener
import com.sapuseven.untis.core.domain.widget.WidgetController
import com.sapuseven.untis.widget.WidgetSync
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/** Startbildschirm-Widgets (MEGA Untis) */
@Module
@InstallIn(SingletonComponent::class)
interface WidgetModule {
	@Binds
	fun bindWidgetController(impl: WidgetSync): WidgetController

	@Binds
	@IntoSet
	fun bindWidgetUpdateListener(impl: WidgetSync): TimetableUpdateListener
}
