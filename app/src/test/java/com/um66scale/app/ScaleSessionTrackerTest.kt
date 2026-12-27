package com.um66scale.app

import com.um66scale.app.ble.ParsedScalePacket
import com.um66scale.app.ble.ProfileWeightRef
import com.um66scale.app.ble.ScaleSessionTracker
import com.um66scale.app.ble.ScaleUnit
import com.um66scale.app.ble.SessionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScaleSessionTrackerTest {

    private fun pkt(
        weightKg: Double,
        seq: Int = 94,
        stabilized: Boolean = true,
        atMs: Long = 10_000L
    ): ParsedScalePacket {
        return ParsedScalePacket(
            macAddress = "78:66:A5:F5:55:08",
            sequenceNumber = seq,
            rawWeight = (weightKg * 100).toInt(),
            weightKg = weightKg,
            displayWeight = weightKg,
            unit = ScaleUnit.KG,
            isStabilized = stabilized,
            rawImpedance = if (stabilized) 6000 else 0,
            realImpedanceOhms = null,
            productId = 0x0A01,
            cmdByte = if (stabilized) 0x25 else 0x24,
            rssi = -52,
            rawHex = "C0",
            receivedAtMs = atMs
        )
    }

    private val adulto = ProfileWeightRef(1L, "Adulto", 78.90)
    private val crianca = ProfileWeightRef(2L, "Criança", 22.10)
    private val profiles = listOf(adulto, crianca)

    @Test
    fun unstableThenLocked_autoSavesOnceAndDeduplicatesRepeats() {
        val tracker = ScaleSessionTracker()

        val e1 = tracker.onPacket(pkt(78.40, seq = 85, stabilized = false, atMs = 1_000L), adulto, profiles)
        assertTrue(e1 is SessionEvent.LiveMeasuring)

        val e2 = tracker.onPacket(pkt(78.90, seq = 94, stabilized = true, atMs = 1_200L), adulto, profiles)
        assertTrue(e2 is SessionEvent.AutoSaveReady)
        assertEquals(1L, (e2 as SessionEvent.AutoSaveReady).targetProfileId)

        // Pacotes repetidos a cada ~64 ms devem ser ignorados
        assertEquals(SessionEvent.Ignored, tracker.onPacket(pkt(78.90, seq = 94, stabilized = true, atMs = 1_264L), adulto, profiles))
        assertEquals(SessionEvent.Ignored, tracker.onPacket(pkt(78.90, seq = 94, stabilized = true, atMs = 1_328L), adulto, profiles))
        assertEquals(SessionEvent.Ignored, tracker.onPacket(pkt(78.90, seq = 94, stabilized = true, atMs = 1_700L), adulto, profiles))
    }

    @Test
    fun largeDeltaTriggersMismatchAndSuggestsClosestProfile() {
        val tracker = ScaleSessionTracker()
        val event = tracker.onPacket(
            pkt(22.05, seq = 90, stabilized = true, atMs = 5_000L),
            activeProfile = adulto,
            allProfiles = profiles,
            mismatchThresholdKg = 4.0
        )
        assertTrue(event is SessionEvent.ProfileMismatch)
        val mismatch = event as SessionEvent.ProfileMismatch
        assertEquals(2L, mismatch.suggestedProfile?.profileId)
        assertEquals(-56.85, mismatch.deltaKg, 0.01)
    }

    @Test
    fun lowWeightNoiseIsIgnoredAndRearmsTracker() {
        val tracker = ScaleSessionTracker()
        val saved1 = tracker.onPacket(pkt(78.90, seq = 94, stabilized = true, atMs = 1_000L), adulto, profiles)
        assertTrue(saved1 is SessionEvent.AutoSaveReady)

        // Balança zerando (< 2 kg)
        val zero = tracker.onPacket(pkt(0.40, seq = 94, stabilized = false, atMs = 2_000L), adulto, profiles)
        assertEquals(SessionEvent.Ignored, zero)

        // Nova pesagem idêntica após descer da balança
        val saved2 = tracker.onPacket(pkt(78.90, seq = 94, stabilized = true, atMs = 3_000L), adulto, profiles)
        assertTrue(saved2 is SessionEvent.AutoSaveReady)
    }

    @Test
    fun firstEverMeasurementAutoSavesRegardlessOfWeight() {
        val tracker = ScaleSessionTracker()
        val freshProfile = ProfileWeightRef(3L, "Novo", null)
        val event = tracker.onPacket(
            pkt(65.00, seq = 10, stabilized = true, atMs = 1_000L),
            activeProfile = freshProfile,
            allProfiles = listOf(freshProfile)
        )
        assertTrue(event is SessionEvent.AutoSaveReady)
    }
}
