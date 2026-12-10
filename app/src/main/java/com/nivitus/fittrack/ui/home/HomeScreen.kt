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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nivitus.fittrack.data.model.LogEntry
import com.nivitus.fittrack.data.model.MealType
import com.nivitus.fittrack.data.model.Profile
import com.nivitus.fittrack.ui.AppViewModel
import com.nivitus.fittrack.ui.components.CalorieRing
import com.nivitus.fittrack.ui.components.MacroProgress
import com.nivitus.fittrack.ui.components.MacroSplitBar
import com.nivitus.fittrack.ui.components.NutrientTable
import com.nivitus.fittrack.ui.components.ProgressBar
import com.nivitus.fittrack.ui.components.SectionCard
import com.nivitus.fittrack.ui.components.SectionTitle
import com.nivitus.fittrack.ui.components.entryTitle
import com.nivitus.fittrack.ui.components.fmt
import com.nivitus.fittrack.ui.components.fmtInt
import com.nivitus.fittrack.ui.entriesFor
import com.nivitus.fittrack.ui.macroTargets
import com.nivitus.fittrack.ui.theme.NutrientColors
import com.nivitus.fittrack.ui.today
import com.nivitus.fittrack.ui.totalsFor
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(vm: AppViewModel, onAddFood: (MealType) -> Unit, onAddProfile: () -> Unit) {
    val profile by vm.profile.collectAsState()
    val profiles by vm.profiles.collectAsState()
    val log by vm.log.collectAsState()
    var openEntry by remember { mutableStateOf<LogEntry?>(null) }

    val p = profile
    if (p == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val date = today()
    val yesterday = LocalDate.now().minusDays(1).toString()
    val entries = entriesFor(log, date)
    val yesterdayEntries = entriesFor(log, yesterday)
    val totals = totalsFor(log, date)
    val targets = p.targets
    val macros = macroTargets(targets)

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
            item { Header(p, profiles, onSwitch = vm::switchProfile, onAddProfile = onAddProfile) }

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

            item { SectionTitle("Meals") }
            MealType.entries.forEach { meal ->
                item(key = meal.name) {
                    val mealEntries = entries.filter { it.meal == meal }
                    val yMeal = yesterdayEntries.filter { it.meal == meal }
                    MealCard(
                        meal = meal,
                        entries = mealEntries,
                        repeatHint = if (mealEntries.isEmpty() && yMeal.isNotEmpty())
                            "Repeat yesterday's ${meal.label.lowercase()} (${yMeal.size} item${if (yMeal.size > 1) "s" else ""} · ${fmtInt(yMeal.sumOf { it.nutrients.kcal })} kcal)"
                        else null,
                        onRepeat = { vm.repeatMeal(yesterday, meal) },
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
private fun Header(p: Profile, profiles: List<Profile>, onSwitch: (Long) -> Unit, onAddProfile: () -> Unit) {
    val hour = LocalTime.now().hour
    val hello = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    val first = p.details.name.substringBefore(' ')
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("$hello, $first", style = MaterialTheme.typography.headlineSmall)
        }
        Box {
            Avatar(p.details.name, Modifier.clickable { menu = true })
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                profiles.forEach { other ->
                    DropdownMenuItem(
                        text = { Text(if (other.id == p.id) "✓ ${other.details.name}" else other.details.name) },
                        onClick = { menu = false; if (other.id != p.id) onSwitch(other.id) },
                        leadingIcon = { Avatar(other.details.name, size = 28) },
                    )
                }
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Add new user") },
                    onClick = { menu = false; onAddProfile() },
                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                )
            }
        }
    }
}

/** Circle with the user's initial; colour is derived from the name so each profile looks different. */
@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, size: Int = 44) {
    val palette = listOf(Color(0xFF1E6B52), Color(0xFF4F7CFF), Color(0xFFF08A24), Color(0xFFB45BD6), Color(0xFFE5484D), Color(0xFF2E9E6B))
    val color = palette[(name.hashCode() and 0x7fffffff) % palette.size]
    Box(
        modifier.size(size.dp).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.take(1).uppercase(), color = Color.White, fontSize = (size * 0.42).sp)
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
    color: Color, over: Boolean, modifier: Modifier,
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
private fun MealCard(
    meal: MealType,
    entries: List<LogEntry>,
    repeatHint: String?,
    onRepeat: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (LogEntry) -> Unit,
) {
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
        if (repeatHint != null) {
            TextButton(onClick = onRepeat, modifier = Modifier.padding(start = 44.dp)) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(repeatHint, style = MaterialTheme.typography.bodySmall, maxLines = 2)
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
                    Text(entryTitle(e.name, e.prepLabel), style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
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

fun quantityText(e: LogEntry): String {
    val base = when {
        e.unitLabel == "g" -> "${fmt(e.grams)} g"
        e.grams > 0 -> "${fmt(e.quantity)} × ${e.unitLabel} (${fmt(e.grams)} g)"
        else -> "${fmt(e.quantity)} ${e.unitLabel}"
    }
    if (e.unitLabel != "g" || e.prepLabel == null) return base
    return base + (if (e.weighedCooked) " cooked" else " raw")
}

@Composable
private fun EntryDialog(e: LogEntry, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entryTitle(e.name, e.prepLabel), maxLines = 2, overflow = TextOverflow.Ellipsis) },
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
