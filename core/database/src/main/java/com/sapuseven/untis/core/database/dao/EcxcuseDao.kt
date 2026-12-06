package com.sapuseven.untis.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import com.sapuseven.untis.core.database.entity.AbsenceReasonEntity
import com.sapuseven.untis.core.database.entity.ExcuseStatusEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExcuseDao {
	@Query("SELECT * FROM ExcuseStatus WHERE userId = :userId")
	fun getByUserId(userId: Long): Flow<List<ExcuseStatusEntity>>

	@Query("SELECT * FROM ExcuseStatus WHERE userId = :userId")
	suspend fun getStatuses(userId: Long): List<ExcuseStatusEntity>

	/** Abwesenheitsgründe der Schule (Kürzel + ausgeschriebener Name) */
	@Query("SELECT * FROM AbsenceReason WHERE userId = :userId")
	suspend fun getAbsenceReasons(userId: Long): List<AbsenceReasonEntity>
}
