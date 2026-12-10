package com.nivitus.fittrack.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nivitus.fittrack.data.model.Sex
import com.nivitus.fittrack.domain.BodyComposition
import com.nivitus.fittrack.domain.BodyFatCalculator
import com.nivitus.fittrack.ui.components.Badge
import com.nivitus.fittrack.ui.components.LineChart
import com.nivitus.fittrack.ui.components.RingGauge
import com.nivitus.fittrack.ui.components.StatTile
import com.nivitus.fittrack.ui.components.fmt
import com.nivitus.fittrack.ui.theme.NutrientColors

val MeasuredColor = Color(0xFF2E9E6B)
val EstimatedColor = Color(0xFFF08A24)

/** "Measured" (green) or "Estimated" (orange) badge. Estimates must never look like measurements. */
@Composable
fun MethodBadge(method: BodyFatCalculator.Method) {
    if (method.isEstimate) Badge("Estimated · ${method.short.removeSuffix(" estimate")}", EstimatedColor)
    else Badge("Measured", MeasuredColor)
}

/** Body fat %, fat mass and lean mass for today, with how it was worked out. */
@Composable
fun BodyFatSummary(s: BodyComposition.Snapshot, sex: Sex, showDetails: Boolean) {
    val pct = s.result.percent
    Row(verticalAlignment = Alignment.CenterVertically) {
        RingGauge(
            fraction = (pct / 50.0).toFloat(),
            color = if (s.result.method.isEstimate) EstimatedColor else MeasuredColor,
            centerText = "${fmt(pct)}%",
            caption = "body fat",
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MethodBadge(s.result.method)
            Text(BodyFatCalculator.category(pct, sex), style = MaterialTheme.typography.titleMedium)
            Text("Fat ${fmt(s.fatMassKg)} kg · Lean ${fmt(s.leanMassKg)} kg", style = MaterialTheme.typography.bodyMedium)
            Text("at ${fmt(s.weightKg)} kg", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (s.result.method == BodyFatCalculator.Method.BMI) {
        Text(
            "Based on weight only, which can be off by several percent (and usually reads 3–5 points LOW for South Asians). Add your waist measurement for a better estimate.",
            style = MaterialTheme.typography.bodySmall,
            color = EstimatedColor,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
    if (showDetails) {
        var open by remember { mutableStateOf(false) }
        TextButton(onClick = { open = !open }, modifier = Modifier.padding(top = 4.dp)) {
            Text(if (open) "Hide how this is estimated" else "How is this estimated?")
        }
        if (open) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                s.allEstimates.forEach { r ->
                    Row {
                        Text(r.method.label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${fmt(r.percent)}%", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(
                    "No formula measures body fat; each predicts it from body size, typically within ±3–5 percentage points. " +
                        "Waist-based Relative Fat Mass (Woolcott & Bergman, 2018) was validated against DXA scans and beats BMI-based estimates. " +
                        "For a true measurement use a DEXA scan; enter it as \"measured\". Track the trend with ONE method rather than comparing methods.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Body fat trend using a single method (see BodyComposition.series). */
@Composable
fun BodyFatTrend(series: BodyComposition.Series) {
    val pts = series.points.takeLast(30)
    if (pts.size < 2) {
        Text(
            "Log your weight (and ideally waist) on a few days to see your body fat trend.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val first = pts.first()
    val last = pts.last()
    val fatChange = if (first.fatMassKg != null && last.fatMassKg != null) last.fatMassKg - first.fatMassKg else null
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        StatTile("${fmt(first.percent)}% → ${fmt(last.percent)}%", "Body fat")
        fatChange?.let { StatTile((if (it > 0) "+" else "") + "${fmt(it)} kg", "Fat mass change") }
    }
    Spacer(Modifier.height(8.dp))
    LineChart(
        pts.map { it.percent },
        if (series.method.isEstimate) EstimatedColor else MeasuredColor,
        Modifier.fillMaxWidth().height(120.dp).padding(vertical = 6.dp),
    )
    Text(
        "Trend uses: ${series.method.label}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (series.method == BodyFatCalculator.Method.BMI) {
        Text(
            "BMI-based estimates only move when weight moves, so this mostly mirrors your weight chart. Waist measurements show real fat changes better.",
            style = MaterialTheme.typography.bodySmall,
            color = NutrientColors.Calories,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
