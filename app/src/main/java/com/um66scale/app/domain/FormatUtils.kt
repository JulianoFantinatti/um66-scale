package com.um66scale.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object FormatUtils {
    private const val KG_TO_LB = 2.20462262
    private val ptBr = Locale.forLanguageTag("pt-BR")
    private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", ptBr)
    private val flexibleDateFormatter = DateTimeFormatter.ofPattern("d/M/yyyy", ptBr)
    private val digitsDateFormatter = DateTimeFormatter.ofPattern("ddMMyyyy", ptBr)
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", ptBr)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd/MM", ptBr)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", ptBr)

    fun kgToDisplay(weightKg: Double, unit: DisplayUnit): Double {
        return when (unit) {
            DisplayUnit.KG -> weightKg
            DisplayUnit.LB -> weightKg * KG_TO_LB
        }
    }

    fun formatWeight(weightKg: Double, unit: DisplayUnit, withUnit: Boolean = true): String {
        val value = kgToDisplay(weightKg, unit)
        val formatted = String.format(ptBr, "%.2f", value)
        return if (withUnit) "$formatted ${unit.label}" else formatted
    }

    fun formatSignedWeight(deltaKg: Double, unit: DisplayUnit): String {
        val value = kgToDisplay(deltaKg, unit)
        val sign = if (value > 0.0) "+" else ""
        return String.format(ptBr, "%s%.2f %s", sign, value, unit.label)
    }

    fun formatDecimal(value: Double, decimals: Int = 1): String {
        return String.format(ptBr, "%.${decimals}f", value)
    }

    fun formatSigned(value: Double, decimals: Int = 1, suffix: String = ""): String {
        val sign = if (value > 0.0) "+" else ""
        return String.format(ptBr, "%s%.${decimals}f%s", sign, value, suffix)
    }

    fun formatDate(date: LocalDate): String = date.format(dateFormatter)

    fun formatDateDigits(date: LocalDate): String = date.format(digitsDateFormatter)

    fun formatDateTime(epochMs: Long): String {
        return Instant.ofEpochMilli(epochMs)
            .atZone(ZoneId.systemDefault())
            .format(dateTimeFormatter)
    }

    fun formatShortDate(epochMs: Long): String {
        return Instant.ofEpochMilli(epochMs)
            .atZone(ZoneId.systemDefault())
            .format(shortDateFormatter)
    }

    fun formatMonthYear(epochMs: Long): String {
        val raw = Instant.ofEpochMilli(epochMs)
            .atZone(ZoneId.systemDefault())
            .format(monthYearFormatter)
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(ptBr) else it.toString() }
    }

    fun parseBrDate(input: String): LocalDate? {
        val cleaned = input.trim()
        return try {
            LocalDate.parse(cleaned, dateFormatter)
        } catch (_: Exception) {
            try {
                LocalDate.parse(cleaned, flexibleDateFormatter)
            } catch (_: Exception) {
                parseBrDigitsDate(cleaned)
            }
        }
    }

    fun parseBrDigitsDate(digits: String): LocalDate? {
        val clean = digits.filter { it.isDigit() }
        if (clean.length != 8) return null
        return try {
            val day = clean.substring(0, 2).toInt()
            val month = clean.substring(2, 4).toInt()
            val year = clean.substring(4, 8).toInt()
            LocalDate.of(year, month, day)
        } catch (_: Exception) {
            null
        }
    }

    fun formatBrDateInput(digits: String): String {
        val clean = digits.filter { it.isDigit() }.take(8)
        return buildString {
            clean.forEachIndexed { idx, c ->
                if (idx == 2 || idx == 4) append('/')
                append(c)
            }
        }
    }

    val presetTags = listOf("Jejum", "Manhã", "Noite", "Pós-treino", "Após refeição")

    fun parseTagsCsv(tagsCsv: String): List<String> {
        return tagsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun joinTagsCsv(tags: Collection<String>): String {
        return tags.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")
    }
}
