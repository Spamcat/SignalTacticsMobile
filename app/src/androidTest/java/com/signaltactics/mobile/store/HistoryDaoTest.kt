package com.signaltactics.mobile.store

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class HistoryDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: HistoryDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.historyDao()
    }

    @After
    fun tearDown() {
        if (::database.isInitialized) database.close()
    }

    @Test
    fun snapshotRoundTrips() = runBlocking {
        val snapshot = DeviceSnapshot(
            day = "2026-12-21",
            address = "AA:BB:CC:DD:EE:FF",
            name = "Living Room TV",
            type = "LG Smart TV",
            state = "POWER: ON",
            rssi = -62,
            ts = 1_768_000_000_000L,
        )

        dao.insertSnapshot(snapshot)

        assertEquals(listOf(snapshot), dao.allSnapshots())
        assertEquals(listOf(snapshot), dao.snapshotsForDay("2026-12-21"))
    }

    @Test
    fun eventRoundTrips() = runBlocking {
        val event = HistoryEvent(
            ts = 1_768_000_060_000L,
            address = "AA:BB:CC:DD:EE:FF",
            oldState = "POWER: STANDBY (Ready)",
            newState = "POWER: ON",
        )

        dao.insertEvent(event)

        assertEquals(listOf(event), dao.allEvents())
        assertEquals(listOf(event), dao.eventsForAddress("AA:BB:CC:DD:EE:FF"))
    }
}
