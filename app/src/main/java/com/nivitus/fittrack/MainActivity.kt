package com.nivitus.fittrack

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(applicationContext)
        setContent {
            val scheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = scheme) {
                App(store)
            }
        }
    }
}

// ---------- Helpers ----------

fun fmt(d: Double): String =
    if (d % 1.0 == 0.0) d.toLong().toString() else String.format(Locale.US, "%.1f", d)

private fun decimalOnly(s: String): String = s.filter { c -> c.isDigit() || c == '.' }
private fun digitsOnly(s: String): String = s.filter { c -> c.isDigit() }

@Composable
private fun ScreenTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

// ---------- App shell ----------

@Composable
fun App(store: Store) {
    var tab by rememberSaveable { mutableStateOf(0) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = { Text("Today") },
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Icon(Icons.Filled.DateRange, contentDescription = null) },
                    label = { Text("Progress") },
                )
                NavigationBarItem(
                    selected = tab == 2, onClick = { tab = 2 },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    label = { Text("Goals") },
                )
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                0 -> TodayScreen(store)
                1 -> ProgressScreen(store)
                else -> GoalsScreen(store)
            }
        }
    }
}

// ---------- Today ----------

@Composable
fun TodayScreen(store: Store) {
    val date = today()
    val entries = store.foods.filter { it.date == date }
    val kcal = entries.sumOf { it.kcal }
    val protein = entries.sumOf { it.protein }
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle("Today") }
        item { GoalCard("Calories", kcal.toDouble(), store.kcalGoal.toDouble(), "kcal") }
        item { GoalCard("Protein", protein, store.proteinGoal.toDouble(), "g") }
        item {
            Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Add food")
            }
        }
        if (entries.isEmpty()) {
            item { Text("No food logged yet today.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(entries.reversed(), key = { it.id }) { e ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(e.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${e.kcal} kcal · ${fmt(e.protein)} g protein",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    IconButton(onClick = { store.deleteFood(e.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete ${e.name}")
                    }
                }
            }
        }
    }

    if (showAdd) AddFoodDialog(store, onDismiss = { showAdd = false })
}

@Composable
fun GoalCard(label: String, value: Double, goal: Double, unit: String) {
    val fraction = if (goal > 0) (value / goal).toFloat().coerceIn(0f, 1f) else 0f
    val left = goal - value
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, fontWeight = FontWeight.SemiBold)
                Text("${fmt(value)} / ${fmt(goal)} $unit")
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(8.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (left >= 0) "${fmt(left)} $unit left" else "${fmt(-left)} $unit over",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun AddFoodDialog(store: Store, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    val recent = remember { store.recentFoods() }

    val kcalVal = kcal.toIntOrNull()
    val proteinVal = if (protein.isBlank()) 0.0 else protein.toDoubleOrNull()
    val valid = name.isNotBlank() && kcalVal != null && proteinVal != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add food") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (recent.isNotEmpty()) {
                    Text("Quick add (tap to fill)", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recent, key = { it.id }) { f ->
                            OutlinedButton(onClick = {
                                name = f.name
                                kcal = f.kcal.toString()
                                protein = fmt(f.protein)
                            }) { Text(f.name, maxLines = 1) }
                        }
                    }
                }
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Food") }, singleLine = true,
                )
                OutlinedTextField(
                    value = kcal, onValueChange = { kcal = digitsOnly(it) },
                    label = { Text("Calories (kcal)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    value = protein, onValueChange = { protein = decimalOnly(it) },
                    label = { Text("Protein (g)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    if (kcalVal != null && proteinVal != null) {
                        store.addFood(name, kcalVal, proteinVal)
                        onDismiss()
                    }
                },
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------- Progress ----------

@Composable
fun ProgressScreen(store: Store) {
    var input by remember { mutableStateOf("") }
    val weights = store.weights.toList()
    val start = weights.firstOrNull()?.kg
    val current = weights.lastOrNull()?.kg
    val last7 = (0..6).map { LocalDate.now().minusDays(it.toLong()).toString() }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle("Progress") }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Log today's weight", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = input, onValueChange = { input = decimalOnly(it) },
                            label = { Text("Weight (kg)") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        val kg = input.toDoubleOrNull()
                        Button(
                            enabled = kg != null && kg > 0,
                            onClick = {
                                if (kg != null) {
                                    store.addWeight(kg)
                                    input = ""
                                }
                            },
                        ) { Text("Save") }
                    }
                }
            }
        }

        if (start != null && current != null) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val change = current - start
                        StatRow("Start", "${fmt(start)} kg")
                        StatRow("Current", "${fmt(current)} kg")
                        StatRow("Change", (if (change > 0) "+" else "") + "${fmt(change)} kg")
                        if (store.targetWeight > 0) {
                            StatRow("To target (${fmt(store.targetWeight)} kg)", "${fmt(abs(current - store.targetWeight))} kg")
                        }
                    }
                }
            }
        }

        if (weights.size >= 2) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    WeightChart(weights, Modifier.fillMaxWidth().height(180.dp).padding(16.dp))
                }
            }
        }

        item { Text("Last 7 days", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(last7) { d ->
            val dayFoods = store.foods.filter { it.date == d }
            val k = dayFoods.sumOf { it.kcal }
            val p = dayFoods.sumOf { it.protein }
            val label = if (d == today()) "Today" else {
                val ld = LocalDate.parse(d)
                ld.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()) + " " + ld.dayOfMonth
            }
            val overKcal = k > store.kcalGoal
            val proteinHit = p >= store.proteinGoal
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(label, Modifier.weight(1f))
                Text(
                    "$k kcal", Modifier.weight(1f),
                    color = if (overKcal) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    "${fmt(p)} g" + if (proteinHit) " ✓" else "", Modifier.weight(1f),
                    color = if (proteinHit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        if (weights.isNotEmpty()) {
            item { Text("Weight log", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(weights.reversed(), key = { it.date }) { w ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(w.date, Modifier.weight(1f))
                    Text("${fmt(w.kg)} kg", fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { store.deleteWeight(w.date) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete weight for ${w.date}")
                    }
                }
            }
        }
    }
}

@Composable
fun WeightChart(weights: List<WeightEntry>, modifier: Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val min = weights.minOf { it.kg }
    val max = weights.maxOf { it.kg }
    val range = if (max - min > 0) max - min else 1.0

    Column(modifier) {
        Text("${fmt(max)} kg", style = MaterialTheme.typography.labelSmall)
        Canvas(Modifier.fillMaxWidth().weight(1f).padding(vertical = 4.dp)) {
            val stepX = size.width / (weights.size - 1)
            val path = Path()
            weights.forEachIndexed { i, w ->
                val x = i * stepX
                val y = size.height - ((w.kg - min) / range * size.height).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                drawCircle(color, radius = 4.dp.toPx(), center = Offset(x, y))
            }
            drawPath(path, color, style = Stroke(width = 3.dp.toPx()))
        }
        Text("${fmt(min)} kg", style = MaterialTheme.typography.labelSmall)
    }
}

// ---------- Goals ----------

@Composable
fun GoalsScreen(store: Store) {
    var kcal by remember { mutableStateOf(store.kcalGoal.toString()) }
    var protein by remember { mutableStateOf(store.proteinGoal.toString()) }
    var target by remember { mutableStateOf(if (store.targetWeight > 0) fmt(store.targetWeight) else "") }
    var saved by remember { mutableStateOf(false) }

    val kcalVal = kcal.toIntOrNull()
    val proteinVal = protein.toIntOrNull()
    val valid = kcalVal != null && kcalVal > 0 && proteinVal != null && proteinVal > 0

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle("Goals")
        OutlinedTextField(
            value = kcal, onValueChange = { kcal = digitsOnly(it); saved = false },
            label = { Text("Daily calorie target (kcal)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = protein, onValueChange = { protein = digitsOnly(it); saved = false },
            label = { Text("Daily protein target (g)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = target, onValueChange = { target = decimalOnly(it); saved = false },
            label = { Text("Target weight (kg, optional)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            enabled = valid,
            onClick = {
                if (kcalVal != null && proteinVal != null) {
                    store.setGoals(kcalVal, proteinVal, target.toDoubleOrNull() ?: 0.0)
                    saved = true
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save goals") }
        if (saved) Text("Saved ✓", color = MaterialTheme.colorScheme.primary)
        Text(
            "All data stays on this phone. Uninstalling the app deletes it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
