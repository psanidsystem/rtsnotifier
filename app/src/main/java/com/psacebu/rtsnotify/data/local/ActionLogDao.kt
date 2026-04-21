package com.psacebu.rtsnotify.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.psacebu.rtsnotify.data.local.entity.ActionLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ActionLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ActionLogEntity)

    @Query("SELECT * FROM action_logs WHERE clientId = :clientId ORDER BY createdAt DESC")
    fun observeLogsForClient(clientId: Long): Flow<List<ActionLogEntity>>

    @Query("SELECT * FROM action_logs")
    fun observeAllLogs(): Flow<List<ActionLogEntity>>
}
