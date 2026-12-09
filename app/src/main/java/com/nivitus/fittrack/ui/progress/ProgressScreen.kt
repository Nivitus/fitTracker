package com.nivitus.fittrack.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nivitus.fittrack.ui.AppViewModel
import com.nivitus.fittrack.ui.components.LineChart
import com.nivitus.fittrack.ui.components.NumberField
import com.nivitus.fittrack.ui.components.SectionCard
import com.nivitus.fittrack.ui.components.SectionTitle
import com.nivitus.fittrack.ui.components.fmt
import com.nivitus.fittrack.ui.components.fmtInt
import com.nivitus.fittrack.ui.theme.NutrientColors
import com.nivitus.fittrack.ui.today
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

@Composable
fun ProgressScreen(vm: AppViewModel) {
    val weights = vm.weights.toList()
    val start = weights.firstOrNull()?.kg
    val current = weights.lastOrNull()?.kg
    val target = vm.targets?.targetWeightKg
    val kcalTarget = vm.targets?.kcal ?: 0
    val days = (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()) }
    val dayTotals = days.map { vm.totalsFor(it.toString()) }
    val loggedDays = dayTotals.filter { it.kcal > 0 }
    var input by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Progress", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 4.dp))
        }

        // ---- Weight ----
        item {
            SectionCard {
                Text("Today's weight", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NumberField(input, { input = it.take(5) }, "Weight", Modifier.weight(1f), suffix = "kg")
                    Spacer(Modifier.width(12.dp))
                    val kg = input.toDoubleOrNull()
                    Button(
                        onClick = { if (kg != null) { vm.logWeight(kg); input = "" } },
                        enabled = kg != null && kg in 25.0..300.0,
                        modifier = Modifier.height(56.dp),
                    ) { Text("Save") }
                }
                Text(
                    "Weigh yourself at the same time each day, e.g. after waking up. Your calorie estimate updates automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        if (start != null && current != null) {
            item {
                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        WeightStat("Start", "${fmt(start)} kg")
                        WeightStat("Current", "${fmt(current)} kg")
                        val change = current - start
                        WeightStat("Change", (if (change > 0) "+" else "") + "${fmt(change)} kg")
                        if (target != null) WeightStat("To goal", "${fmt(abs(current - target))} kg")
                    }
                    if (weights.size >= 2) {
                        Spacer(Modifier.height(16.dp))
                        val recent = weights.takeLast(30)
                        Text("${fmt(recent.maxOf { it.kg })} kg", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LineChart(
                            recent.map { it.kg },
                            MaterialTheme.colorScheme.primary,
                            Modifier.fillMaxWidth().height(140.dp).padding(vertical = 6.dp),
                        )
                        Text("${fmt(recent.minOf { it.kg })} kg", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // ---- Calories this week ----
        item { SectionTitle("Last 7 days") }
        item {
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    WeightStat("Avg calories", if (loggedDays.isEmpty()) "–" else fmtInt(loggedDays.map { it.kcal }.average()))
                    WeightStat("Avg protein", if (loggedDays.isEmpty()) "–" else "${fmtInt(loggedDays.map { it.protein }.average())} g")
                    WeightStat("Days logged", "${loggedDays.size}/7")
                }
                Spacer(Modifier.height(16.dp))
                CalorieBars(dayTotals.map { it.kcal }, kcalTarget)
                Row(Modifier.fillMaxWidth()) {
                    days.forEach { d ->
                        Text(
                            if (d.toString() == today()) "Today" else d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Text(
                    "Dashed line = your daily target ($kcalTarget kcal)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        // ---- History ----
        if (weights.isNotEmpty()) {
            item { SectionTitle("Weight history") }
            items(weights.reversed().take(30), key = { it.date }) { w ->
                Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        LocalDate.parse(w.date).format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text("${fmt(w.kg)} kg", style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = { vm.deleteWeight(w.date) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete weight for ${w.date}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeightStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 7 bars (one per day) with a dashed target line. Over-target days are red. */
@Composable
private fun CalorieBars(values: List<Double>, target: Int) {
    val normal = NutrientColors.Calories
    val over = MaterialTheme.colorScheme.error
    val track = MaterialTheme.colorScheme.surfaceVariant
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant
    val maxV = maxOf(values.maxOrNull() ?: 0.0, target.toDouble(), 1.0) * 1.1
    Canvas(Modifier.fillMaxWidth().height(140.dp)) {
        val slot = size.width / values.size
        val barW = slot * 0.5f
        values.forEachIndexed { i, v ->
            val x = i * slot + (slot - barW) / 2
            drawRoundRect(track, Offset(x, 0f), Size(barW, size.height), CornerRadius(8.dp.toPx()))
            val h = (v / maxV * size.height).toFloat()
            if (h > 0f) {
                drawRoundRect(
                    if (target > 0 && v > target) over else normal,
                    Offset(x, size.height - h), Size(barW, h), CornerRadius(8.dp.toPx()),
                )
            }
        }
        if (target > 0) {
            val y = (size.height - target / maxV * size.height).toFloat()
            drawLine(
                lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
            )
        }
    }
}
