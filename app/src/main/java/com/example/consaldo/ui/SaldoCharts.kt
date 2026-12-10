package com.example.consaldo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.consaldo.data.ReadingRecord
import com.example.consaldo.data.SavedCardRecord
import com.example.consaldo.ui.theme.GreenLight
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.max

private enum class MovementGrouping(val title: String) {
    DAY("Día"), WEEK("Semana"), MONTH("Mes")
}

private data class MovementBucket(
    val date: LocalDate,
    val label: String,
    val decreases: Double,
    val increases: Double
)

@Composable
internal fun ChartsPage(cards: List<SavedCardRecord>, readings: List<ReadingRecord>, selectedUid: String?) {
    val uid = selectedUid ?: cards.firstOrNull()?.uid
    val card = cards.firstOrNull { it.uid == uid }
    var grouping by remember { mutableStateOf(MovementGrouping.DAY) }
    val history = remember(readings, uid) {
        readings.filter { it.uid == uid && it.balance.isFinite() }.sortedBy { it.timestamp }
    }
    val movements = remember(history) {
        history.zipWithNext().map { (before, after) -> after.timestamp to (after.balance - before.balance) }
            .filter { it.second != 0.0 }
    }
    val buckets = remember(movements, grouping) {
        val zone = ZoneId.systemDefault()
        val formatter = when (grouping) {
            MovementGrouping.DAY -> DateTimeFormatter.ofPattern("dd/MM", Locale("es", "ES"))
            MovementGrouping.WEEK -> DateTimeFormatter.ofPattern("'Sem.' dd/MM", Locale("es", "ES"))
            MovementGrouping.MONTH -> DateTimeFormatter.ofPattern("MMM yy", Locale("es", "ES"))
        }
        movements.groupBy { (timestamp, _) ->
            val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
            when (grouping) {
                MovementGrouping.DAY -> date
                MovementGrouping.WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                MovementGrouping.MONTH -> date.withDayOfMonth(1)
            }
        }.toSortedMap().map { (date, items) ->
            MovementBucket(date, date.format(formatter),
                items.sumOf { (_, delta) -> (-delta).coerceAtLeast(0.0) },
                items.sumOf { (_, delta) -> delta.coerceAtLeast(0.0) })
        }.takeLast(12)
    }
    val decreases = movements.sumOf { (-it.second).coerceAtLeast(0.0) }
    val increases = movements.sumOf { it.second.coerceAtLeast(0.0) }

    if (card == null) {
        ChartEmpty("Guarda una tarjeta y realiza al menos una lectura para ver tus gráficas.")
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ChartPageHeading("Análisis del saldo", card.name)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryMetric("Disminuciones", money(decreases), Color(0xFFE1A56D), Modifier.weight(1f))
            SummaryMetric("Aumentos", money(increases), GreenLight, Modifier.weight(1f))
        }
        ChartSurface("Evolución del saldo", "Importes registrados en las lecturas NFC") {
            if (history.isEmpty()) ChartEmpty("Todavía no hay lecturas para esta tarjeta.")
            else {
                BalanceLineChart(history)
                Text("De " + money(history.first().balance) + " a " + money(history.last().balance) +
                    " · " + history.size + " lecturas", color = Color(0xFF9BA99E), fontSize = 12.sp)
            }
        }
        ChartSurface("Movimientos detectados", "Diferencias entre dos lecturas consecutivas") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MovementGrouping.values().forEach { option ->
                    FilterChip(selected = grouping == option, onClick = { grouping = option },
                        label = { Text(option.title) })
                }
            }
            if (buckets.isEmpty()) ChartEmpty("No se han detectado variaciones de saldo.")
            else {
                MovementBarChart(buckets)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    LegendDot(Color(0xFFE1A56D), "Disminución")
                    LegendDot(GreenLight, "Aumento")
                }
            }
        }
        Text("Las fechas indican cuándo se detectó cada cambio, no cuándo se produjo el gasto. " +
            "La app solo conoce el saldo en el momento de cada lectura NFC.",
            color = Color(0xFF9BA99E), fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ChartPageHeading(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(bottom = 4.dp)) {
        Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Color(0xFF9BA99E), fontSize = 14.sp)
    }
}

@Composable
private fun SummaryMetric(title: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = Color(0xFF14231A), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Color(0xFFB7C7BA), fontSize = 12.sp)
            Text(value, color = tint, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ChartSurface(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = Color(0xFF14231A), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color(0xFF9BA99E), fontSize = 12.sp)
            content()
        }
    }
}

@Composable
private fun BalanceLineChart(history: List<ReadingRecord>) {
    val points = history.takeLast(80)
    Canvas(Modifier.fillMaxWidth().height(190.dp).semantics {
        contentDescription = "Gráfica de evolución del saldo con " + points.size + " últimas lecturas."
    }) {
        val left = 8.dp.toPx()
        val right = size.width - 8.dp.toPx()
        val top = 12.dp.toPx()
        val bottom = size.height - 12.dp.toPx()
        val values = points.map { it.balance.toFloat() }
        val low = values.minOrNull() ?: 0f
        val high = values.maxOrNull() ?: 0f
        val spread = max(high - low, 0.01f)
        fun y(value: Float) = bottom - ((value - low) / spread) * (bottom - top)
        repeat(4) { index ->
            val lineY = top + (bottom - top) * index / 3f
            drawLine(Color(0xFF34483A), Offset(left, lineY), Offset(right, lineY), 1.dp.toPx())
        }
        if (points.size == 1) {
            drawCircle(GreenLight, 6.dp.toPx(), Offset((left + right) / 2f, y(values.first())))
        } else if (points.size > 1) {
            val path = Path()
            points.forEachIndexed { index, _ ->
                val x = left + (right - left) * index / points.lastIndex.toFloat()
                val pointY = y(values[index])
                if (index == 0) path.moveTo(x, pointY) else path.lineTo(x, pointY)
                drawCircle(GreenLight, 3.dp.toPx(), Offset(x, pointY))
            }
            drawPath(path, GreenLight, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun MovementBarChart(buckets: List<MovementBucket>) {
    val visible = buckets.takeLast(8)
    Canvas(Modifier.fillMaxWidth().height(170.dp).semantics {
        contentDescription = "Gráfica de barras de disminuciones y aumentos de saldo por periodo."
    }) {
        val top = 8.dp.toPx()
        val bottom = size.height - 8.dp.toPx()
        val baseline = (top + bottom) / 2f
        drawLine(Color(0xFF819186), Offset(0f, baseline), Offset(size.width, baseline), 1.dp.toPx())
        val maxValue = max(visible.maxOfOrNull { max(it.decreases, it.increases).toFloat() } ?: 0f, 0.01f)
        val slot = size.width / max(visible.size, 1)
        val barWidth = minOf(12.dp.toPx(), slot * 0.25f)
        visible.forEachIndexed { index, bucket ->
            val center = slot * (index + 0.5f)
            val down = bucket.decreases.toFloat() / maxValue * (bottom - top) * 0.43f
            val up = bucket.increases.toFloat() / maxValue * (bottom - top) * 0.43f
            if (down > 0f) drawRoundRect(Color(0xFFE1A56D),
                Offset(center - barWidth - 2.dp.toPx(), baseline), Size(barWidth, down), CornerRadius(4.dp.toPx()))
            if (up > 0f) drawRoundRect(GreenLight,
                Offset(center + 2.dp.toPx(), baseline - up), Size(barWidth, up), CornerRadius(4.dp.toPx()))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        visible.forEach { Text(it.label, color = Color(0xFF9BA99E), fontSize = 9.sp, maxLines = 1) }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(9.dp).background(color, RoundedCornerShape(50)))
        Text(label, color = Color(0xFFB7C7BA), fontSize = 11.sp)
    }
}

@Composable
private fun ChartEmpty(message: String) {
    Box(Modifier.fillMaxWidth().height(110.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
        Text(message, color = Color(0xFF9BA99E), fontSize = 13.sp)
    }
}

private fun money(value: Double) = String.format(Locale("es", "ES"), "%.2f €", value)
