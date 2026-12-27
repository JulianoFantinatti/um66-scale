package com.um66scale.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.um66scale.app.data.MeasurementEntity
import com.um66scale.app.domain.DisplayUnit
import com.um66scale.app.domain.FormatUtils
import kotlin.math.abs

enum class ChartMetric(val labelPtBr: String, val unitSuffix: String) {
    WEIGHT("Peso", "kg"),
    BMI("IMC", ""),
    BODY_FAT("% Gordura", "%"),
    MUSCLE("Músculo", "kg"),
    WATER("Água", "%");

    fun extract(m: MeasurementEntity, unit: DisplayUnit): Double {
        return when (this) {
            WEIGHT -> FormatUtils.kgToDisplay(m.weightKg, unit)
            BMI -> m.bmi
            BODY_FAT -> m.bodyFatPct
            MUSCLE -> FormatUtils.kgToDisplay(m.muscleMassKg, unit)
            WATER -> m.waterPct
        }
    }

    fun formatValue(value: Double, unit: DisplayUnit): String {
        return when (this) {
            WEIGHT -> "${FormatUtils.formatDecimal(value, 2)} ${unit.label}"
            BMI -> FormatUtils.formatDecimal(value, 1)
            BODY_FAT, WATER -> "${FormatUtils.formatDecimal(value, 1)}%"
            MUSCLE -> "${FormatUtils.formatDecimal(value, 2)} ${unit.label}"
        }
    }
}

@Composable
fun MetricComparisonChart(
    measurements: List<MeasurementEntity>,
    primaryMetric: ChartMetric,
    secondaryMetric: ChartMetric?,
    displayUnit: DisplayUnit,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.tertiary,
    modifier: Modifier = Modifier
) {
    val sorted = remember(measurements) { measurements.sortedBy { it.timestampEpochMs } }
    var selectedIndex by remember(sorted, primaryMetric, secondaryMetric) {
        mutableStateOf<Int?>(sorted.lastIndex.takeIf { it >= 0 })
    }

    if (sorted.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(210.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Sem medições neste período",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val pValues = sorted.map { primaryMetric.extract(it, displayUnit) }
    val pMin = pValues.minOrNull() ?: 0.0
    val pMax = pValues.maxOrNull() ?: 1.0
    val pPad = ((pMax - pMin) * 0.15).takeIf { it > 0.001 } ?: 1.0
    val pLo = pMin - pPad
    val pHi = pMax + pPad

    val sValues = secondaryMetric?.let { sm -> sorted.map { sm.extract(it, displayUnit) } }
    val sMin = sValues?.minOrNull() ?: 0.0
    val sMax = sValues?.maxOrNull() ?: 1.0
    val sPad = ((sMax - sMin) * 0.15).takeIf { it > 0.001 } ?: 1.0
    val sLo = sMin - sPad
    val sHi = sMax + sPad

    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val selected = selectedIndex?.coerceIn(0, sorted.lastIndex)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Tooltip do ponto selecionado
        if (selected != null) {
            val item = sorted[selected]
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = FormatUtils.formatDateTime(item.timestampEpochMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "${primaryMetric.labelPtBr}: ${primaryMetric.formatValue(pValues[selected], displayUnit)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = primaryColor
                        )
                        if (secondaryMetric != null && sValues != null) {
                            Text(
                                text = "${secondaryMetric.labelPtBr}: ${secondaryMetric.formatValue(sValues[selected], displayUnit)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryColor
                            )
                        }
                    }
                }
            }
        }

        // Eixos Y topo
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = primaryMetric.formatValue(pHi, displayUnit),
                style = MaterialTheme.typography.labelSmall,
                color = primaryColor
            )
            if (secondaryMetric != null) {
                Text(
                    text = secondaryMetric.formatValue(sHi, displayUnit),
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryColor
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .pointerInput(sorted) {
                    detectTapGestures { offset ->
                        if (sorted.size == 1) {
                            selectedIndex = 0
                        } else {
                            val stepX = size.width.toFloat() / (sorted.size - 1)
                            val closest = (0 until sorted.size).minByOrNull { idx ->
                                abs(offset.x - idx * stepX)
                            }
                            selectedIndex = closest
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val horizontalPadding = 12f
            val drawableW = (w - horizontalPadding * 2).coerceAtLeast(1f)

            // Linhas horizontais de grade
            for (g in 0..3) {
                val y = h * (g / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f
                )
            }

            fun xFor(index: Int): Float {
                return if (sorted.size == 1) w / 2f
                else horizontalPadding + drawableW * (index.toFloat() / (sorted.size - 1))
            }

            fun yFor(value: Double, lo: Double, hi: Double): Float {
                val norm = ((value - lo) / (hi - lo)).toFloat().coerceIn(0f, 1f)
                return h - norm * h
            }

            // Linha guia do ponto selecionado
            if (selected != null) {
                val sx = xFor(selected)
                drawLine(
                    color = gridColor.copy(alpha = 0.8f),
                    start = Offset(sx, 0f),
                    end = Offset(sx, h),
                    strokeWidth = 2f
                )
            }

            // Série secundária (sobreposta)
            if (secondaryMetric != null && sValues != null) {
                val sPath = Path()
                sValues.forEachIndexed { idx, v ->
                    val x = xFor(idx)
                    val y = yFor(v, sLo, sHi)
                    if (idx == 0) sPath.moveTo(x, y) else sPath.lineTo(x, y)
                }
                if (sValues.size > 1) {
                    drawPath(
                        path = sPath,
                        color = secondaryColor,
                        style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                sValues.forEachIndexed { idx, v ->
                    drawCircle(
                        color = secondaryColor,
                        radius = if (idx == selected) 8f else 4.5f,
                        center = Offset(xFor(idx), yFor(v, sLo, sHi))
                    )
                }
            }

            // Série principal
            val pPath = Path()
            pValues.forEachIndexed { idx, v ->
                val x = xFor(idx)
                val y = yFor(v, pLo, pHi)
                if (idx == 0) pPath.moveTo(x, y) else pPath.lineTo(x, y)
            }
            if (pValues.size > 1) {
                drawPath(
                    path = pPath,
                    color = primaryColor,
                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            pValues.forEachIndexed { idx, v ->
                val center = Offset(xFor(idx), yFor(v, pLo, pHi))
                if (idx == selected) {
                    drawCircle(color = Color.White, radius = 11f, center = center)
                }
                drawCircle(
                    color = primaryColor,
                    radius = if (idx == selected) 8f else 5f,
                    center = center
                )
            }
        }

        // Eixos Y base + datas
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = primaryMetric.formatValue(pLo, displayUnit),
                style = MaterialTheme.typography.labelSmall,
                color = primaryColor
            )
            Text(
                text = FormatUtils.formatShortDate(sorted.first().timestampEpochMs) +
                    if (sorted.size > 1) " → ${FormatUtils.formatShortDate(sorted.last().timestampEpochMs)}" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (secondaryMetric != null) {
                Text(
                    text = secondaryMetric.formatValue(sLo, displayUnit),
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryColor
                )
            }
        }

        // Legenda
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(primaryColor, primaryMetric.labelPtBr)
            if (secondaryMetric != null) {
                LegendDot(secondaryColor, secondaryMetric.labelPtBr)
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}
