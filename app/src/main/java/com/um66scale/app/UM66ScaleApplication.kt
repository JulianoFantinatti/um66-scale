package com.um66scale.app

import android.app.Application
import com.um66scale.app.ble.BleScaleScanner
import com.um66scale.app.data.AppDatabase
import com.um66scale.app.data.HealthConnectExporter
import com.um66scale.app.data.ScalePreferences
import com.um66scale.app.data.ScaleRepository

class UM66ScaleApplication : Application() {
    val database by lazy { AppDatabase.getInstance(this) }
    val preferences by lazy { ScalePreferences(this) }
    val healthConnectExporter by lazy { HealthConnectExporter(this) }
    val repository by lazy { ScaleRepository(database, preferences, healthConnectExporter) }
    val bleScanner by lazy { BleScaleScanner(this) }
}
