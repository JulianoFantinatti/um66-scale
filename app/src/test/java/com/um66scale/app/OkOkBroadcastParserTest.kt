package com.um66scale.app

import com.um66scale.app.ble.OkOkBroadcastParser
import com.um66scale.app.ble.ScaleUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OkOkBroadcastParserTest {

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.replace(" ", "")
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    @Test
    fun parseRealUm66Capture1_locked_22_05kg() {
        // Captura real 12:02 — Company: <0x5AC0>, Data: 0x089D17700A01257866A5F55508
        val packet = OkOkBroadcastParser.parse(
            companyId = 0x5AC0,
            payload = hexToBytes("089D17700A01257866A5F55508"),
            rssi = -52
        )
        assertNotNull(packet)
        packet!!
        assertEquals("78:66:A5:F5:55:08", packet.macAddress)
        assertEquals(0x5A, packet.sequenceNumber)
        assertEquals(2205, packet.rawWeight)
        assertEquals(22.05, packet.weightKg, 0.001)
        assertEquals(22.05, packet.displayWeight, 0.001)
        assertEquals(ScaleUnit.KG, packet.unit)
        assertTrue(packet.isStabilized)
        assertEquals(6000, packet.rawImpedance)
        assertNull(packet.realImpedanceOhms) // 6000 é sentinela fixa da UM66
        assertEquals(0x0A01, packet.productId)
        assertEquals(0x25, packet.cmdByte)
        assertEquals(-52, packet.rssi)
    }

    @Test
    fun parseRealUm66Capture2_unstable_78_90kg() {
        // Captura real 12:12:48.276 — Company: <0x55C0>, Data: 0x1ED200000A01247866A5F55508
        val packet = OkOkBroadcastParser.parse(
            companyId = 0x55C0,
            payload = hexToBytes("1ED200000A01247866A5F55508"),
            rssi = -49
        )
        assertNotNull(packet)
        packet!!
        assertEquals("78:66:A5:F5:55:08", packet.macAddress)
        assertEquals(0x55, packet.sequenceNumber)
        assertEquals(7890, packet.rawWeight)
        assertEquals(78.90, packet.weightKg, 0.001)
        assertEquals(ScaleUnit.KG, packet.unit)
        assertFalse(packet.isStabilized)
        assertEquals(0, packet.rawImpedance)
        assertNull(packet.realImpedanceOhms)
        assertEquals(0x0A01, packet.productId)
        assertEquals(0x24, packet.cmdByte)
    }

    @Test
    fun parseRealUm66Capture3_lockedBarefoot_78_90kg() {
        // Captura real 12:12:48.434–942 — Company: <0x5EC0>, Data: 0x1ED217700A01257866A5F55508
        val packet = OkOkBroadcastParser.parse(
            companyId = 0x5EC0,
            payload = hexToBytes("1ED217700A01257866A5F55508"),
            rssi = -52
        )
        assertNotNull(packet)
        packet!!
        assertEquals("78:66:A5:F5:55:08", packet.macAddress)
        assertEquals(0x5E, packet.sequenceNumber)
        assertEquals(78.90, packet.weightKg, 0.001)
        assertTrue(packet.isStabilized)
        assertEquals(6000, packet.rawImpedance)
        assertNull(packet.realImpedanceOhms)
    }

    @Test
    fun parseReferenceYoda1_sentinel5000Ignored() {
        val packet = OkOkBroadcastParser.parse(
            companyId = 0x0AC0,
            payload = hexToBytes("07C71388000025E9CAE7DF2315")
        )
        assertNotNull(packet)
        packet!!
        assertEquals(19.91, packet.weightKg, 0.001)
        assertEquals(5000, packet.rawImpedance)
        assertNull(packet.realImpedanceOhms)
        assertEquals("E9:CA:E7:DF:23:15", packet.macAddress)
    }

    @Test
    fun parseLbLockedPacket_convertsToKg() {
        // 150.0 lb => rawWeight=1500, cmd=0x31 (LB travado, /10)
        val packet = OkOkBroadcastParser.parse(
            companyId = 0x12C0,
            payload = hexToBytes("05DC13880A01317866A5F55508")
        )
        assertNotNull(packet)
        packet!!
        assertEquals(ScaleUnit.LB, packet.unit)
        assertTrue(packet.isStabilized)
        assertEquals(150.0, packet.displayWeight, 0.001)
        assertEquals(68.04, packet.weightKg, 0.02)
    }

    @Test
    fun parseRealPhysiologicalImpedance_isAccepted() {
        // rawImpedance = 0x1400 (5120 -> 512.0 ohms)
        val packet = OkOkBroadcastParser.parse(
            companyId = 0x20C0,
            payload = hexToBytes("1ED214000A01257866A5F55508")
        )
        assertNotNull(packet)
        assertEquals(512.0, packet!!.realImpedanceOhms!!, 0.01)
    }

    @Test
    fun rejectNonC0AndTruncatedPackets() {
        // iRobot Company ID (0x0600) do primeiro print
        assertNull(
            OkOkBroadcastParser.parse(
                companyId = 0x0600,
                payload = hexToBytes("BD9DB153474D0E1CD77C9337FC")
            )
        )
        // Payload truncado
        assertNull(
            OkOkBroadcastParser.parse(
                companyId = 0x5AC0,
                payload = hexToBytes("089D17")
            )
        )
    }

    @Test
    fun fallsBackToScanMacWhenEmbeddedMacIsZero() {
        val packet = OkOkBroadcastParser.parse(
            companyId = 0x3FC0,
            payload = hexToBytes("1DCE1388000025000000000000"),
            scanDeviceMac = "08:b8:d0:e8:5f:6d"
        )
        assertNotNull(packet)
        assertEquals("08:B8:D0:E8:5F:6D", packet!!.macAddress)
        assertEquals(76.30, packet.weightKg, 0.001)
    }
}
