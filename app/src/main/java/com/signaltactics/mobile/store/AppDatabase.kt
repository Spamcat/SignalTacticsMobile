package com.signaltactics.mobile.store

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * One snapshot of a device at a point in time.
 *
 * Written by [DeviceStore] every 30 s per device (plan task 17).
 * The primary key is the listed column set, so re-writing the same
 * day/address/timestamp replaces the row instead of duplicating it.
 */
@Entity(
    tableName = "device_snapshots",
    primaryKeys = ["day", "address", "ts"],
)
data class DeviceSnapshot(
    @ColumnInfo(name = "day") val day: String,
    @ColumnInfo(name = "address") val address: String,
    @ColumnInfo(name = "name") val name: String? = null,
    @ColumnInfo(name = "type") val type: String? = null,
    @ColumnInfo(name = "state") val state: String? = null,
    @ColumnInfo(name = "rssi") val rssi: Int,
    @ColumnInfo(name = "ts") val ts: Long,
)

/**
 * A decoded-state transition for one device.
 *
 * Written by [DeviceStore] immediately on each transition (plan task 17).
 * At most one event per address per millisecond.
 */
@Entity(
    tableName = "events",
    primaryKeys = ["ts", "address"],
)
data class HistoryEvent(
    @ColumnInfo(name = "ts") val ts: Long,
    @ColumnInfo(name = "address") val address: String,
    @ColumnInfo(name = "old_state") val oldState: String? = null,
    @ColumnInfo(name = "new_state") val newState: String? = null,
)

@Database(
    entities = [DeviceSnapshot::class, HistoryEvent::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao

    companion object {
        const val DATABASE_NAME = "signaltactics-history.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
    }
}
