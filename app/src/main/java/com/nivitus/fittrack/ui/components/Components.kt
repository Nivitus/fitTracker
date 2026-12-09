@file:OptIn(ExperimentalMaterial3Api::class)

package com.nivitus.fittrack.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nivitus.fittrack.data.model.Nutrients
import com.nivitus.fittrack.ui.theme.NutrientColors
import com.nivitus.fittrack.ui.theme.SectionLabel
import java.util.Locale
import kotlin.math.roundToInt

// ---------- Formatting ----------

/** 1 decimal max, trailing ".0" dropped: 12.0 -> "12", 12.34 -> "12.3". */
fun fmt(d: Double): String {
    val r = (d * 10).roundToInt() / 10.0
    return if (r % 1.0 == 0.0) r.toLong().toString() else String.format(Locale.US, "%.1f", r)
}

/** Whole number with thousands separator: 1240.4 -> "1,240". */
fun fmtInt(d: Double): String = String.format(Locale.US, "%,d", d.roundToInt())

fun decimalInput(s: String): String {
    val cleaned = s.filter { it.isDigit() || it == '.' }
    val firstDot = cleaned.indexOf('.')
    return if (firstDot < 0) cleaned
    else cleaned.substring(0, firstDot + 1) + cleaned.substring(firstDot + 1).replace(".", "")
}

fun digitsInput(s: String): String = s.filter { it.isDigit() }

// ---------- Containers ----------

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    val elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), colors = colors, elevation = elevation,
            shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp), content = content)
        }
    } else {
        Card(modifier = modifier.fillMaxWidth(), colors = colors, elevation = elevation,
            shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp), content = content)
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = SectionLabel,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
    )
}

// ---------- Progress visuals ----------

@Composable
fun ProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(600), label = "bar")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.15f))
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(color)
        )
    }
}

/** Big ring showing calories eaten vs target. */
@Composable
fun CalorieRing(eaten: Double, target: Int, modifier: Modifier = Modifier, ringSize: Dp = 176.dp) {
    val over = target > 0 && eaten > target
    val fraction = if (target > 0) (eaten / target).toFloat() else 0f
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(800), label = "ring")
    val track = MaterialTheme.colorScheme.surfaceVariant
    val color = if (over) MaterialTheme.colorScheme.error else NutrientColors.Calories
    val remaining = target - eaten

    Box(modifier.size(ringSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(ringSize)) {
            val stroke = 16.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 135f, 270f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            if (animated > 0f) {
                drawArc(color, 135f, 270f * animated, false, Offset(inset, inset), arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                fmtInt(kotlin.math.abs(remaining)),
                style = MaterialTheme.typography.displaySmall,
                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                if (over) "kcal over" else "kcal left",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "Protein  45 / 120 g" with a coloured bar. */
@Composable
fun MacroProgress(label: String, value: Double, target: Int, color: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "${fmt(value)} / $target g",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        ProgressBar(if (target > 0) (value / target).toFloat() else 0f, color, height = 6.dp)
    }
}

// ---------- Nutrition breakdown ----------

/** Macro split bar (share of calories from carbs / protein / fat). */
@Composable
fun MacroSplitBar(n: Nutrients, modifier: Modifier = Modifier) {
    val c = n.carbs * 4
    val p = n.protein * 4
    val f = n.fat * 9
    val total = c + p + f
    if (total <= 0) return
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
        ) {
            if (c > 0) Box(Modifier.weight(c.toFloat()).fillMaxHeight().background(NutrientColors.Carbs))
            if (p > 0) Box(Modifier.weight(p.toFloat()).fillMaxHeight().background(NutrientColors.Protein))
            if (f > 0) Box(Modifier.weight(f.toFloat()).fillMaxHeight().background(NutrientColors.Fat))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MacroLegend("Carbs", n.carbs, (c / total * 100).roundToInt(), NutrientColors.Carbs)
            MacroLegend("Protein", n.protein, (p / total * 100).roundToInt(), NutrientColors.Protein)
            MacroLegend("Fat", n.fat, (f / total * 100).roundToInt(), NutrientColors.Fat)
        }
    }
}

@Composable
private fun MacroLegend(label: String, grams: Double, pct: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${fmt(grams)} g", style = MaterialTheme.typography.titleMedium, color = color)
        Text("$label · $pct%", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Full table of nutrients. Rows with zero values are hidden to keep it readable. */
@Composable
fun NutrientTable(n: Nutrients, modifier: Modifier = Modifier) {
    val rows = listOf(
        Triple("Calories", fmtInt(n.kcal), "kcal"),
        Triple("Carbohydrates", fmt(n.carbs), "g"),
        Triple("Protein", fmt(n.protein), "g"),
        Triple("Fat", fmt(n.fat), "g"),
        Triple("  Saturated fat", fmt(n.satFat), "g"),
        Triple("Fibre", fmt(n.fibre), "g"),
        Triple("Sugar", fmt(n.sugar), "g"),
        Triple("Cholesterol", fmt(n.cholesterolMg), "mg"),
        Triple("Sodium", fmt(n.sodiumMg), "mg"),
        Triple("Potassium", fmt(n.potassiumMg), "mg"),
        Triple("Calcium", fmt(n.calciumMg), "mg"),
        Triple("Iron", fmt(n.ironMg), "mg"),
        Triple("Vitamin C", fmt(n.vitaminCMg), "mg"),
    )
    val alwaysShow = setOf("Calories", "Carbohydrates", "Protein", "Fat", "Fibre", "Sugar")
    Column(modifier) {
        rows.filter { it.first in alwaysShow || it.second != "0" }.forEachIndexed { i, (label, value, unit) ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label.trim(),
                    Modifier.weight(1f).padding(start = if (label.startsWith(" ")) 12.dp else 0.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (label.startsWith(" ")) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                )
                Text("$value $unit", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ---------- Inputs ----------

@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    decimal: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(if (decimal) decimalInput(it) else digitsInput(it)) },
        label = { Text(label) },
        suffix = suffix?.let { { Text(it) } },
        singleLine = true,
        isError = isError,
        supportingText = supportingText?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = ImeAction.Next,
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    )
}

/** A tappable option card with title + description, used for activity level and goal. */
@Composable
fun OptionCard(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) scheme.primaryContainer else scheme.surfaceContainerLowest,
        ),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium,
                    color = if (selected) scheme.onPrimaryContainer else scheme.onSurface)
                Text(description, style = MaterialTheme.typography.bodySmall,
                    color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant)
            }
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) scheme.primary else scheme.outlineVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Text("✓", color = scheme.onPrimary, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Segmented-style choice row (e.g. Male / Female). */
@Composable
fun <T> ChoiceRow(options: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(scheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { opt ->
            val isSel = opt == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSel) scheme.surfaceContainerLowest else Color.Transparent)
                    .clickable { onSelect(opt) }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(opt),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSel) scheme.primary else scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Simple line chart, used for the weight trend. */
@Composable
fun LineChart(values: List<Double>, color: Color, modifier: Modifier = Modifier) {
    if (values.size < 2) return
    val min = values.min()
    val max = values.max()
    val range = if (max - min > 0) max - min else 1.0
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        val stepX = size.width / (values.size - 1)
        fun y(v: Double) = (size.height - ((v - min) / range * size.height)).toFloat()
        listOf(0f, size.height / 2, size.height).forEach { gy ->
            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
        }
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * stepX
            if (i == 0) path.moveTo(x, y(v)) else path.lineTo(x, y(v))
        }
        drawPath(path, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        values.forEachIndexed { i, v ->
            drawCircle(color, radius = 4.dp.toPx(), center = Offset(i * stepX, y(v)))
        }
    }
}
