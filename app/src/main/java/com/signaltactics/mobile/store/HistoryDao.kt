package com.signaltactics.mobile.store

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface HistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: DeviceSnapshot)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: HistoryEvent)

    @Query("SELECT * FROM device_snapshots WHERE day = :day ORDER BY ts ASC")
    suspend fun snapshotsForDay(day: String): List<DeviceSnapshot>

    @Query("SELECT * FROM device_snapshots ORDER BY ts ASC")
    suspend fun allSnapshots(): List<DeviceSnapshot>

    @Query("SELECT * FROM events WHERE address = :address ORDER BY ts ASC")
    suspend fun eventsForAddress(address: String): List<HistoryEvent>

    @Query("SELECT * FROM events ORDER BY ts ASC")
    suspend fun allEvents(): List<HistoryEvent>

    @Query("DELETE FROM device_snapshots")
    suspend fun clearSnapshots()

    @Query("DELETE FROM events")
    suspend fun clearEvents()
}
