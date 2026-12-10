package com.nivitus.fittrack.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nivitus.fittrack.data.model.BodyEntry
import com.nivitus.fittrack.domain.BodyComposition
import com.nivitus.fittrack.domain.CalorieCalculator
import com.nivitus.fittrack.domain.Trends
import com.nivitus.fittrack.ui.AppViewModel
import com.nivitus.fittrack.ui.components.BodyEntryDialog
import com.nivitus.fittrack.ui.components.ConfirmDialog
import com.nivitus.fittrack.ui.components.LineChart
import com.nivitus.fittrack.ui.components.SectionCard
import com.nivitus.fittrack.ui.components.SectionTitle
import com.nivitus.fittrack.ui.components.StatTile
import com.nivitus.fittrack.ui.components.fmt
import com.nivitus.fittrack.ui.components.fmtInt
import com.nivitus.fittrack.ui.theme.NutrientColors
import com.nivitus.fittrack.ui.today
import com.nivitus.fittrack.ui.totalsFor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

@Composable
fun ProgressScreen(vm: AppViewModel) {
    val profile by vm.profile.collectAsState()
    val body by vm.body.collectAsState()
    val log by vm.log.collectAsState()
    var editing by remember { mutableStateOf<BodyEntry?>(null) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }

    val p = profile
    if (p == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val details = p.details
    val now = LocalDate.now()
    val weights = body.filter { it.weightKg != null }.map { LocalDate.parse(it.date) to (it.weightKg ?: 0.0) }
    val recentWeights = weights.takeLast(30)
    val trend = Trends.movingAverage(weights).takeLast(30)
    val start = weights.firstOrNull()?.second
    val current = weights.lastOrNull()?.second
    val targetWeight = p.targets.targetWeightKg
    val days = (6 downTo 0).map { now.minusDays(it.toLong()) }
    val dayTotals = days.map { totalsFor(log, it.toString()) }
    val tdee = CalorieCalculator.breakdown(details).tdee
    val summary = Trends.weeklySummary(dayTotals, p.targets.kcal, p.targets.protein, tdee, weights, now)
    val snapshot = BodyComposition.current(details, body)
    val series = BodyComposition.series(details, body)
    val todayEntry = body.firstOrNull { it.date == today() }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Progress", style = MaterialTheme.typography.headlineSmall)
                    Text(details.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = { editing = todayEntry ?: BodyEntry(today(), weightKg = current) }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(if (todayEntry == null) " Log today" else " Edit today")
                }
            }
        }

        // ---------- Weight ----------
        item { SectionTitle("Weight") }
        item {
            SectionCard {
                if (start == null || current == null) {
                    Text("No weigh-ins yet. Tap \"Log today\" to add your weight.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StatTile("${fmt(current)} kg", "Current")
                        val change = current - start
                        StatTile((if (change > 0) "+" else "") + "${fmt(change)} kg", "Since start")
                        summary.weightChangeKg?.let { StatTile((if (it > 0) "+" else "") + "${fmt(it)} kg", "This week (avg)") }
                        if (targetWeight != null) StatTile("${fmt(abs(current - targetWeight))} kg", "To goal")
                    }
                    if (recentWeights.size >= 2) {
                        Spacer(Modifier.height(12.dp))
                        LineChart(
                            recentWeights.map { it.second },
                            MaterialTheme.colorScheme.primary,
                            Modifier.fillMaxWidth().height(140.dp).padding(vertical = 6.dp),
                            trend = trend.map { it.second },
                            trendColor = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "Bold line = 7-day average. Daily weight swings 1–2 kg with water and food; the average shows the real direction.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // ---------- Body fat ----------
        item { SectionTitle("Body fat") }
        item {
            SectionCard {
                BodyFatSummary(snapshot, details.sex, showDetails = false)
                Spacer(Modifier.height(12.dp))
                BodyFatTrend(series)
            }
        }

        // ---------- This week ----------
        item { SectionTitle("Last 7 days") }
        item {
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatTile(summary.avgKcal?.let { fmtInt(it) } ?: "–", "Avg kcal")
                    StatTile(summary.avgProtein?.let { "${fmtInt(it)} g" } ?: "–", "Avg protein")
                    StatTile("${summary.proteinGoalDays}/${summary.daysLogged}", "Protein goal hit")
                    StatTile("${summary.daysLogged}/7", "Days logged")
                }
                Spacer(Modifier.height(16.dp))
                CalorieBars(dayTotals.map { it.kcal }, p.targets.kcal)
                Row(Modifier.fillMaxWidth()) {
                    days.forEach { d ->
                        Text(
                            if (d == now) "Today" else d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                summary.estimatedBalanceKcal?.let { bal ->
                    val fatKg = summary.estimatedFatKg ?: 0.0
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (bal < 0) "Estimated deficit: ${fmtInt(-bal)} kcal ≈ ${fmt(-fatKg)} kg of fat"
                        else "Estimated surplus: ${fmtInt(bal)} kcal ≈ ${fmt(fatKg)} kg of fat",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        "Over the ${summary.daysLogged} logged days, vs your estimated burn of ${fmtInt(tdee)} kcal/day. Uses ~7,700 kcal per kg of body fat, " +
                            "a rough guide: real loss is usually slower, because metabolism adapts, and early drops are mostly water.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // ---------- History ----------
        if (body.isNotEmpty()) {
            item { SectionTitle("History") }
            items(body.reversed().take(60), key = { it.date }) { e ->
                val bf = BodyComposition.current(details, body.filter { it.date <= e.date })
                Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            LocalDate.parse(e.date).format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            listOfNotNull(
                                e.waistCm?.let { "waist ${fmt(it)} cm" },
                                e.neckCm?.let { "neck ${fmt(it)} cm" },
                                e.hipCm?.let { "hip ${fmt(it)} cm" },
                                e.measuredBodyFatPct?.let { "measured ${fmt(it)}%" } ?: "~${fmt(bf.result.percent)}% fat (est.)",
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    e.weightKg?.let { Text("${fmt(it)} kg", style = MaterialTheme.typography.labelLarge) }
                    IconButton(onClick = { editing = e }) {
                        Text("✏️")
                    }
                    IconButton(onClick = { confirmDelete = e.date }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete ${e.date}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    editing?.let { e ->
        BodyEntryDialog(
            initial = e,
            sex = details.sex,
            title = if (e.date == today()) "Today's weight & measurements" else "Edit ${e.date}",
            onSave = { vm.saveBodyEntry(it); editing = null },
            onDismiss = { editing = null },
        )
    }
    confirmDelete?.let { date ->
        ConfirmDialog(
            title = "Delete entry?",
            text = "Delete the weight and measurements for $date?",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = { vm.deleteBodyEntry(date); confirmDelete = null },
            onDismiss = { confirmDelete = null },
        )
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
