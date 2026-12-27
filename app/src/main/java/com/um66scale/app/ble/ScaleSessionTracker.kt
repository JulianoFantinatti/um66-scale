package com.um66scale.app.ble

import kotlin.math.abs

data class ProfileWeightRef(
    val profileId: Long,
    val name: String,
    val lastWeightKg: Double?
)

sealed interface SessionEvent {
    data class LiveMeasuring(val packet: ParsedScalePacket) : SessionEvent
    data class AutoSaveReady(val packet: ParsedScalePacket, val targetProfileId: Long) : SessionEvent
    data class ProfileMismatch(
        val packet: ParsedScalePacket,
        val activeProfile: ProfileWeightRef,
        val deltaKg: Double,
        val suggestedProfile: ProfileWeightRef?
    ) : SessionEvent
    data object Ignored : SessionEvent
}

/**
 * Máquina de estados que gerencia estabilização ao vivo, deduplicação de broadcasts
 * repetidos a cada ~64 ms e alerta de variação acima do limiar configurado (> 4 kg padrão).
 */
class ScaleSessionTracker(
    private val minWeightKg: Double = 2.0,
    private val dedupeWindowMs: Long = 30_000L,
    private val rearmSilenceMs: Long = 15_000L
) {
    private data class PacketKey(val mac: String, val seq: Int, val rawWeight: Int)

    private var lastSavedKey: PacketKey? = null
    private var lastLockedSeenMs: Long = 0L
    private var sawUnstableSinceLastLock: Boolean = true

    fun onPacket(
        packet: ParsedScalePacket,
        activeProfile: ProfileWeightRef,
        allProfiles: List<ProfileWeightRef>,
        mismatchThresholdKg: Double = 4.0
    ): SessionEvent {
        if (packet.weightKg < minWeightKg) {
            sawUnstableSinceLastLock = true
            return SessionEvent.Ignored
        }

        if (!packet.isStabilized) {
            sawUnstableSinceLastLock = true
            return SessionEvent.LiveMeasuring(packet)
        }

        val key = PacketKey(
            mac = packet.macAddress,
            seq = packet.sequenceNumber,
            rawWeight = packet.rawWeight
        )
        val elapsedSinceLastLock = packet.receivedAtMs - lastLockedSeenMs
        val isDuplicate = !sawUnstableSinceLastLock &&
            key == lastSavedKey &&
            elapsedSinceLastLock in 0 until dedupeWindowMs &&
            elapsedSinceLastLock < rearmSilenceMs

        if (isDuplicate) {
            lastLockedSeenMs = packet.receivedAtMs
            return SessionEvent.Ignored
        }

        lastSavedKey = key
        lastLockedSeenMs = packet.receivedAtMs
        sawUnstableSinceLastLock = false

        val lastWeight = activeProfile.lastWeightKg
        if (lastWeight != null) {
            val delta = packet.weightKg - lastWeight
            if (abs(delta) > mismatchThresholdKg) {
                val suggested = allProfiles
                    .filter { it.profileId != activeProfile.profileId && it.lastWeightKg != null }
                    .minByOrNull { abs(packet.weightKg - (it.lastWeightKg ?: 0.0)) }
                return SessionEvent.ProfileMismatch(
                    packet = packet,
                    activeProfile = activeProfile,
                    deltaKg = delta,
                    suggestedProfile = suggested
                )
            }
        }

        return SessionEvent.AutoSaveReady(
            packet = packet,
            targetProfileId = activeProfile.profileId
        )
    }

    fun reset() {
        lastSavedKey = null
        lastLockedSeenMs = 0L
        sawUnstableSinceLastLock = true
    }
}
