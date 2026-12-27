package com.um66scale.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MeasurementDao {
    @Query("SELECT * FROM measurements WHERE profileId = :profileId ORDER BY timestampEpochMs DESC, id DESC")
    fun observeByProfile(profileId: Long): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurements ORDER BY timestampEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurements ORDER BY timestampEpochMs DESC, id DESC")
    suspend fun getAll(): List<MeasurementEntity>

    @Query("SELECT * FROM measurements WHERE profileId = :profileId ORDER BY timestampEpochMs DESC, id DESC LIMIT 1")
    suspend fun getLatestForProfile(profileId: Long): MeasurementEntity?

    @Query("SELECT * FROM measurements WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MeasurementEntity?

    @Query("SELECT * FROM measurements WHERE profileId = :profileId AND healthConnectSynced = 0 ORDER BY timestampEpochMs ASC")
    suspend fun getUnsyncedForProfile(profileId: Long): List<MeasurementEntity>

    @Query("SELECT * FROM measurements WHERE profileId = :profileId AND ABS(weightKg - :weightKg) < 0.01 AND timestampEpochMs = :timestampEpochMs LIMIT 1")
    suspend fun findDuplicate(profileId: Long, timestampEpochMs: Long, weightKg: Double): MeasurementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(measurement: MeasurementEntity): Long

    @Update
    suspend fun update(measurement: MeasurementEntity)

    @Query("UPDATE measurements SET tagsCsv = :tagsCsv, notes = :notes WHERE id = :id")
    suspend fun updateTagsAndNotes(id: Long, tagsCsv: String, notes: String)

    @Query("UPDATE measurements SET healthConnectSynced = :synced WHERE id = :id")
    suspend fun markHealthConnectSynced(id: Long, synced: Boolean)

    @Query("DELETE FROM measurements WHERE id = :id")
    suspend fun deleteById(id: Long)
}
