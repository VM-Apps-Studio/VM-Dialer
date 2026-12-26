package com.vm.dialer.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SpeedDialDao {
    @Query("SELECT * FROM speed_dial ORDER BY `key` ASC")
    fun observeAll(): Flow<List<SpeedDialEntity>>

    @Query("SELECT * FROM speed_dial ORDER BY `key` ASC")
    suspend fun getAll(): List<SpeedDialEntity>

    @Query("SELECT * FROM speed_dial WHERE `key` = :key LIMIT 1")
    suspend fun getByKey(key: Int): SpeedDialEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SpeedDialEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SpeedDialEntity>)

    @Query("DELETE FROM speed_dial WHERE `key` = :key")
    suspend fun deleteByKey(key: Int)

    @Query("DELETE FROM speed_dial")
    suspend fun clearAll()
}

@Dao
interface ContactSimPreferenceDao {
    @Query("SELECT * FROM contact_sim_preference")
    fun observeAll(): Flow<List<ContactSimPreferenceEntity>>

    @Query("SELECT * FROM contact_sim_preference")
    suspend fun getAll(): List<ContactSimPreferenceEntity>

    @Query("SELECT sim_id FROM contact_sim_preference WHERE contact_lookup_key = :lookupKey LIMIT 1")
    suspend fun getPreferredSim(lookupKey: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ContactSimPreferenceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ContactSimPreferenceEntity>)

    @Query("DELETE FROM contact_sim_preference WHERE contact_lookup_key = :lookupKey")
    suspend fun deleteForContact(lookupKey: String)

    @Query("DELETE FROM contact_sim_preference")
    suspend fun clearAll()
}
