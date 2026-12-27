package com.um66scale.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.um66scale.app.domain.BiologicalSex
import com.um66scale.app.domain.ProfileInput
import java.time.LocalDate

@Entity(tableName = "profiles")
data class UserProfileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val sex: String, // BiologicalSex.name
    val birthDateIso: String, // YYYY-MM-DD
    val heightCm: Double,
    val avatarColorHex: Long,
    val healthConnectEnabled: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    fun toProfileInput(): ProfileInput {
        val biologicalSex = try {
            BiologicalSex.valueOf(sex)
        } catch (_: Exception) {
            BiologicalSex.MALE
        }
        val birthDate = try {
            LocalDate.parse(birthDateIso)
        } catch (_: Exception) {
            LocalDate.of(1990, 1, 1)
        }
        return ProfileInput(
            sex = biologicalSex,
            birthDate = birthDate,
            heightCm = heightCm
        )
    }

    fun biologicalSex(): BiologicalSex = toProfileInput().sex
}
