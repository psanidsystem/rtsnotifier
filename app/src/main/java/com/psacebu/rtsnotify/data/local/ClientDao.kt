package com.psacebu.rtsnotify.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.psacebu.rtsnotify.data.local.entity.ClientEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ClientDao {
    @Query("SELECT COUNT(*) FROM clients")
    suspend fun getClientCount(): Int

    @Query("SELECT * FROM clients")
    fun observeAllClients(): Flow<List<ClientEntity>>

    @Query("SELECT * FROM clients WHERE id = :clientId LIMIT 1")
    fun observeClient(clientId: Long): Flow<ClientEntity?>

    @Query("SELECT * FROM clients WHERE id = :clientId LIMIT 1")
    suspend fun getClientById(clientId: Long): ClientEntity?

    @Query("SELECT recordType || '|' || trn FROM clients")
    suspend fun getAllImportKeys(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(clients: List<ClientEntity>)

    @Query("DELETE FROM clients")
    suspend fun clearAll()

    @Query(
        """
        UPDATE clients
        SET callStatus = :callStatus,
            finalStatus = :finalStatus,
            notes = :notes,
            lastCalledAt = :lastCalledAt,
            callAttempts = :callAttempts,
            updatedAt = :updatedAt
        WHERE id = :clientId
        """
    )
    suspend fun updateCallOutcome(
        clientId: Long,
        callStatus: String,
        finalStatus: String,
        notes: String,
        lastCalledAt: Long,
        callAttempts: Int,
        updatedAt: Long,
    )

    @Query(
        """
        UPDATE clients
        SET lastCalledAt = :lastCalledAt,
            callAttempts = :callAttempts,
            updatedAt = :updatedAt
        WHERE id = :clientId
        """
    )
    suspend fun recordCallAttempt(
        clientId: Long,
        lastCalledAt: Long,
        callAttempts: Int,
        updatedAt: Long,
    )

    @Query(
        """
        UPDATE clients
        SET smsStatus = :smsStatus,
            simPreference = :simPreference,
            notes = :notes,
            lastSmsAt = :lastSmsAt,
            updatedAt = :updatedAt
        WHERE id = :clientId
        """
    )
    suspend fun updateSmsStatus(
        clientId: Long,
        smsStatus: String,
        simPreference: String,
        notes: String,
        lastSmsAt: Long,
        updatedAt: Long,
    )

    @Query(
        """
        UPDATE clients
        SET finalStatus = :finalStatus,
            notes = :notes,
            updatedAt = :updatedAt
        WHERE id = :clientId
        """
    )
    suspend fun updateFinalStatus(
        clientId: Long,
        finalStatus: String,
        notes: String,
        updatedAt: Long,
    )

    @Query(
        """
        UPDATE clients
        SET notes = :notes,
            updatedAt = :updatedAt
        WHERE id = :clientId
        """
    )
    suspend fun updateNotes(
        clientId: Long,
        notes: String,
        updatedAt: Long,
    )
}
