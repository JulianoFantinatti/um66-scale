package com.um66scale.app.ble

import kotlin.math.roundToLong

enum class ScaleUnit(val label: String) {
    KG("kg"),
    LB("lb"),
    ST_LB("st:lb")
}

data class ParsedScalePacket(
    val macAddress: String,
    val sequenceNumber: Int,
    val rawWeight: Int,
    val weightKg: Double,
    val displayWeight: Double,
    val unit: ScaleUnit,
    val isStabilized: Boolean,
    val rawImpedance: Int,
    val realImpedanceOhms: Double?,
    val productId: Int,
    val cmdByte: Int,
    val rssi: Int,
    val rawHex: String,
    val receivedAtMs: Long
)

/**
 * Decodificador puro (sem dependência Android) do protocolo BLE Broadcast
 * OKOK / Chipsea V2 (assinatura de byte baixo 0xC0 no Company ID).
 *
 * Layout validado com pacotes reais da balança UM66 (MAC 78:66:A5:F5:55:08):
 * - Company ID (LE uint16): lowByte = 0xC0, highByte = contador sequencial (seq)
 * - payload[0..1] (BE uint16): peso bruto (rawWeight)
 * - payload[2..3] (BE uint16): impedância bruta (0, 5000 e 6000 são sentinelas/fixos)
 * - payload[4..5] (BE uint16): productId (ex.: 0x0A01 na UM66)
 * - payload[6]    (uint8):     flags cmd (bit 0 = travado, 0x30 = unidade, 0x0E = divisor)
 * - payload[7..12] (6 bytes):  MAC embutido em ordem direta (se presente e != 00:00:00:00:00:00)
 */
object OkOkBroadcastParser {
    const val PROTOCOL_MAGIC_BYTE = 0xC0
    const val DEFAULT_UM66_MAC = "78:66:A5:F5:55:08"

    private const val LB_TO_KG = 0.45359237
    private val SENTINEL_IMPEDANCES = setOf(0, 5000, 6000)

    fun parse(
        companyId: Int,
        payload: ByteArray,
        scanDeviceMac: String? = null,
        rssi: Int = 0,
        receivedAtMs: Long = System.currentTimeMillis()
    ): ParsedScalePacket? {
        if ((companyId and 0xFF) != PROTOCOL_MAGIC_BYTE) return null
        if (payload.size < 7) return null

        val seq = (companyId ushr 8) and 0xFF
        val rawWeight = ((payload[0].toInt() and 0xFF) shl 8) or (payload[1].toInt() and 0xFF)
        val rawImpedance = ((payload[2].toInt() and 0xFF) shl 8) or (payload[3].toInt() and 0xFF)
        val productId = ((payload[4].toInt() and 0xFF) shl 8) or (payload[5].toInt() and 0xFF)
        val cmd = payload[6].toInt() and 0xFF

        val isStabilized = (cmd and 0x01) != 0

        val unitAndDivisor = decodeUnitAndDivisor(cmd)
        val unit = unitAndDivisor.first
        val divisor = unitAndDivisor.second

        val displayWeight = rawWeight / divisor
        val weightKg = when (unit) {
            ScaleUnit.KG -> round2(displayWeight)
            ScaleUnit.LB, ScaleUnit.ST_LB -> round2(displayWeight * LB_TO_KG)
        }

        val realImpedanceOhms = if (rawImpedance !in SENTINEL_IMPEDANCES && rawImpedance in 1500..12000) {
            rawImpedance / 10.0
        } else {
            null
        }

        val macAddress = extractMacAddress(payload, scanDeviceMac)

        val fullFrame = ByteArray(2 + payload.size)
        fullFrame[0] = (companyId and 0xFF).toByte()
        fullFrame[1] = seq.toByte()
        payload.copyInto(fullFrame, destinationOffset = 2)
        val rawHex = fullFrame.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

        return ParsedScalePacket(
            macAddress = macAddress,
            sequenceNumber = seq,
            rawWeight = rawWeight,
            weightKg = weightKg,
            displayWeight = round2(displayWeight),
            unit = unit,
            isStabilized = isStabilized,
            rawImpedance = rawImpedance,
            realImpedanceOhms = realImpedanceOhms,
            productId = productId,
            cmdByte = cmd,
            rssi = rssi,
            rawHex = rawHex,
            receivedAtMs = receivedAtMs
        )
    }

    private fun decodeUnitAndDivisor(cmd: Int): Pair<ScaleUnit, Double> {
        return when (cmd and 0x30) {
            0x20 -> {
                val divisor = when (cmd and 0x0E) {
                    0x04 -> 100.0
                    0x08, 0x00, 0x02 -> 10.0
                    else -> 100.0
                }
                ScaleUnit.KG to divisor
            }
            0x30 -> {
                val unit = if ((cmd and 0x08) != 0) ScaleUnit.ST_LB else ScaleUnit.LB
                val divisor = if ((cmd and 0x0E) == 0x04) 100.0 else 10.0
                unit to divisor
            }
            else -> ScaleUnit.KG to 100.0
        }
    }

    private fun extractMacAddress(payload: ByteArray, scanDeviceMac: String?): String {
        if (payload.size >= 13) {
            val macBytes = payload.copyOfRange(7, 13)
            val allZero = macBytes.all { it.toInt() == 0 }
            if (!allZero) {
                return macBytes.joinToString(":") { "%02X".format(it.toInt() and 0xFF) }
            }
        }
        return scanDeviceMac?.uppercase()?.takeIf { it.isNotBlank() } ?: "00:00:00:00:00:00"
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
