package com.signaltactics.mobile.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScanServiceTest {

    @Test fun `no advertisement ever is PeriodicDue not Silent`() {
        assertEquals(ScanService.WatchdogState.PeriodicDue,
            ScanService.decideWatchdog(null, null, 1_000_000L))
    }

    @Test fun `fresh advertisement and fresh restart is Healthy`() {
        assertEquals(ScanService.WatchdogState.Healthy,
            ScanService.decideWatchdog(1_000_000L, 1_000_000L, 1_010_000L))
    }

    @Test fun `advertisement silent over 20s is Silent`() {
        assertEquals(ScanService.WatchdogState.Silent,
            ScanService.decideWatchdog(1_000_000L, 1_000_000L, 1_020_001L))
    }

    @Test fun `advertisement at exactly 20s is not Silent`() {
        assertEquals(ScanService.WatchdogState.Healthy,
            ScanService.decideWatchdog(1_000_000L, 1_000_000L, 1_020_000L))
    }

    @Test fun `restart older than 120s is PeriodicDue even with fresh advertisement`() {
        assertEquals(ScanService.WatchdogState.PeriodicDue,
            ScanService.decideWatchdog(1_120_000L, 1_000_000L, 1_120_001L))
    }

    @Test fun `restart at exactly 120s is not PeriodicDue`() {
        assertEquals(ScanService.WatchdogState.Healthy,
            ScanService.decideWatchdog(1_120_000L, 1_000_000L, 1_120_000L))
    }

    @Test fun `lifecycle starts NotStarted`() {
        // ScanService() instantiation touches only Android Service stub ctor.
        assertEquals(ScanService.LifecycleState.NotStarted, ScanService().state)
    }
}
