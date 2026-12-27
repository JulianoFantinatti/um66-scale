package com.um66scale.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.um66scale.app.ble.OkOkBroadcastParser
import com.um66scale.app.domain.DisplayUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.scaleDataStore: DataStore<Preferences> by preferencesDataStore(name = "um66_preferences")

data class AppPrefs(
    val pairedScaleMac: String = OkOkBroadcastParser.DEFAULT_UM66_MAC,
    val activeProfileId: Long? = null,
    val displayUnit: DisplayUnit = DisplayUnit.KG,
    val mismatchThresholdKg: Double = 4.0
)

class ScalePreferences(private val context: Context) {
    private object Keys {
        val PAIRED_SCALE_MAC = stringPreferencesKey("paired_scale_mac")
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        val DISPLAY_UNIT = stringPreferencesKey("display_unit")
        val MISMATCH_THRESHOLD_KG = doublePreferencesKey("mismatch_threshold_kg")
    }

    val preferencesFlow: Flow<AppPrefs> = context.scaleDataStore.data.map { prefs ->
        val mac = prefs[Keys.PAIRED_SCALE_MAC]?.takeIf { it.isNotBlank() }
            ?: OkOkBroadcastParser.DEFAULT_UM66_MAC
        val unit = prefs[Keys.DISPLAY_UNIT]?.let { raw ->
            try {
                DisplayUnit.valueOf(raw)
            } catch (_: Exception) {
                DisplayUnit.KG
            }
        } ?: DisplayUnit.KG
        AppPrefs(
            pairedScaleMac = mac.uppercase(),
            activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID],
            displayUnit = unit,
            mismatchThresholdKg = prefs[Keys.MISMATCH_THRESHOLD_KG] ?: 4.0
        )
    }

    suspend fun setPairedScaleMac(mac: String) {
        context.scaleDataStore.edit { prefs ->
            prefs[Keys.PAIRED_SCALE_MAC] = mac.trim().uppercase()
        }
    }

    suspend fun setActiveProfileId(profileId: Long) {
        context.scaleDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROFILE_ID] = profileId
        }
    }

    suspend fun setDisplayUnit(unit: DisplayUnit) {
        context.scaleDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_UNIT] = unit.name
        }
    }

    suspend fun setMismatchThresholdKg(thresholdKg: Double) {
        context.scaleDataStore.edit { prefs ->
            prefs[Keys.MISMATCH_THRESHOLD_KG] = thresholdKg.coerceIn(1.0, 20.0)
        }
    }
}
