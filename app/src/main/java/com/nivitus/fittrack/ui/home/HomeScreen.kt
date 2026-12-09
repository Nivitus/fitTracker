@file:OptIn(ExperimentalMaterial3Api::class)

package com.nivitus.fittrack.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nivitus.fittrack.data.model.LogEntry
import com.nivitus.fittrack.data.model.MealType
import com.nivitus.fittrack.ui.AppViewModel
import com.nivitus.fittrack.ui.components.CalorieRing
import com.nivitus.fittrack.ui.components.MacroProgress
import com.nivitus.fittrack.ui.components.MacroSplitBar
import com.nivitus.fittrack.ui.components.NutrientTable
import com.nivitus.fittrack.ui.components.ProgressBar
import com.nivitus.fittrack.ui.components.SectionCard
import com.nivitus.fittrack.ui.components.SectionTitle
import com.nivitus.fittrack.ui.components.fmt
import com.nivitus.fittrack.ui.components.fmtInt
import com.nivitus.fittrack.ui.theme.NutrientColors
import com.nivitus.fittrack.ui.today
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(vm: AppViewModel, onAddFood: (MealType) -> Unit) {
    val date = today()
    val entries = vm.entriesFor(date)
    val totals = vm.totalsFor(date)
    val targets = vm.targets
    val macros = vm.macroTargets
    var openEntry by remember { mutableStateOf<LogEntry?>(null) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAddFood(MealType.forHour(LocalTime.now().hour)) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add food") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Greeting(vm.profile?.name) }

            if (targets != null && macros != null) {
                item {
                    SectionCard {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CalorieRing(totals.kcal, targets.kcal)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Stat("Eaten", fmtInt(totals.kcal))
                            Stat("Target", fmtInt(targets.kcal.toDouble()))
                        }
                        Spacer(Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            MacroProgress("Protein", totals.protein, targets.protein, NutrientColors.Protein, Modifier.weight(1f))
                            MacroProgress("Carbs", totals.carbs, macros.carbs, NutrientColors.Carbs, Modifier.weight(1f))
                            MacroProgress("Fat", totals.fat, macros.fat, NutrientColors.Fat, Modifier.weight(1f))
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MiniGoalCard("Fibre", totals.fibre, "${macros.fibre} g goal",
                            totals.fibre / macros.fibre.coerceAtLeast(1), NutrientColors.Fibre, false, Modifier.weight(1f))
                        val sugarOver = totals.sugar > macros.sugarMax
                        MiniGoalCard("Sugar", totals.sugar, "max ${macros.sugarMax} g",
                            totals.sugar / macros.sugarMax.coerceAtLeast(1), NutrientColors.Sugar, sugarOver, Modifier.weight(1f))
                    }
                }
            }

            item { SectionTitle("Meals") }
            MealType.entries.forEach { meal ->
                item(key = meal.name) {
                    MealCard(
                        meal = meal,
                        entries = entries.filter { it.meal == meal },
                        onAdd = { onAddFood(meal) },
                        onOpen = { openEntry = it },
                    )
                }
            }
        }
    }

    openEntry?.let { e ->
        EntryDialog(e, onDismiss = { openEntry = null }, onDelete = { vm.deleteEntry(e.id); openEntry = null })
    }
}

@Composable
private fun Greeting(name: String?) {
    val hour = LocalTime.now().hour
    val hello = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    val first = name?.substringBefore(' ')?.takeIf { it.isNotBlank() }
    Column(Modifier.padding(horizontal = 4.dp)) {
        Text(
            LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(if (first != null) "$hello, $first" else hello, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MiniGoalCard(
    label: String, value: Double, goalText: String, fraction: Double,
    color: androidx.compose.ui.graphics.Color, over: Boolean, modifier: Modifier,
) {
    SectionCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(goalText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "${fmt(value)} g",
            style = MaterialTheme.typography.titleLarge,
            color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        ProgressBar(fraction.toFloat(), if (over) MaterialTheme.colorScheme.error else color, height = 6.dp)
    }
}

@Composable
private fun MealCard(meal: MealType, entries: List<LogEntry>, onAdd: () -> Unit, onOpen: (LogEntry) -> Unit) {
    val kcal = entries.sumOf { it.nutrients.kcal }
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) { Text(meal.emoji, fontSize = 20.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(meal.label, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (entries.isEmpty()) "Nothing logged yet" else "${fmtInt(kcal)} kcal · ${entries.size} item${if (entries.size > 1) "s" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalIconButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = "Add to ${meal.label}")
            }
        }
        entries.forEach { e ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onOpen(e) }
                    .padding(start = 52.dp, top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(e.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${quantityText(e)} · P ${fmt(e.nutrients.protein)} g",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text("${fmtInt(e.nutrients.kcal)} kcal", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

fun quantityText(e: LogEntry): String = when {
    e.unitLabel == "g" -> "${fmt(e.grams)} g"
    e.grams > 0 -> "${fmt(e.quantity)} × ${e.unitLabel} (${fmt(e.grams)} g)"
    else -> "${fmt(e.quantity)} ${e.unitLabel}"
}

@Composable
private fun EntryDialog(e: LogEntry, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(e.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "${e.meal.emoji} ${e.meal.label} · ${quantityText(e)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                MacroSplitBar(e.nutrients)
                Spacer(Modifier.height(8.dp))
                NutrientTable(e.nutrients)
                Text("Source: ${e.source}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = {
            TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
    )
}
