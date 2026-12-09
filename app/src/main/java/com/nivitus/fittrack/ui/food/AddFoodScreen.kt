@file:OptIn(ExperimentalMaterial3Api::class)

package com.nivitus.fittrack.ui.food

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nivitus.fittrack.data.model.FoodItem
import com.nivitus.fittrack.data.model.MealType
import com.nivitus.fittrack.data.model.Nutrients
import com.nivitus.fittrack.ui.AppViewModel
import com.nivitus.fittrack.ui.components.NumberField
import com.nivitus.fittrack.ui.components.SectionTitle
import com.nivitus.fittrack.ui.components.fmt
import com.nivitus.fittrack.ui.components.fmtInt
import com.nivitus.fittrack.ui.theme.NutrientColors
import kotlinx.coroutines.delay

private val quickPicks = listOf(
    "Chapati", "Rice", "Dal", "Egg", "Paneer", "Chicken", "Milk", "Curd",
    "Banana", "Idli", "Dosa", "Poha", "Oats", "Whey", "Sambar", "Upma",
)

@Composable
fun AddFoodScreen(
    vm: AppViewModel,
    initialMeal: MealType,
    onBack: () -> Unit,
    onOpenFood: (foodId: String, meal: MealType) -> Unit,
    onCustomAdded: () -> Unit,
) {
    var meal by rememberSaveable { mutableStateOf(initialMeal) }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<FoodItem>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    var recent by remember { mutableStateOf<List<FoodItem>>(emptyList()) }
    var showCustom by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        recent = vm.recentFoods()
        focus.requestFocus()
    }
    LaunchedEffect(query) {
        if (query.isBlank()) {
            results = emptyList()
            searched = false
        } else {
            delay(150) // debounce while typing
            results = vm.search(query)
            searched = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add food") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            MealChips(meal) { meal = it }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search foods, e.g. dal, paneer, idli") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus),
            )

            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            ) {
                if (query.isBlank()) {
                    item {
                        SectionTitle("Quick search")
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            quickPicks.forEach { q -> AssistChip(onClick = { query = q }, label = { Text(q) }) }
                        }
                    }
                    if (recent.isNotEmpty()) {
                        item { SectionTitle("Recent") }
                        items(recent, key = { "r-" + it.id }) { f -> FoodRow(f) { onOpenFood(f.id, meal) } }
                    }
                } else {
                    if (searched && results.isEmpty()) {
                        item {
                            Text(
                                "No match for \"$query\". Try a simpler word, a Hindi name, or add it as a custom food.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp),
                            )
                        }
                    }
                    items(results, key = { it.id }) { f -> FoodRow(f) { onOpenFood(f.id, meal) } }
                }
                item {
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(onClick = { showCustom = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Can't find it? Add a custom food")
                    }
                }
            }
        }
    }

    if (showCustom) {
        CustomFoodDialog(
            initialName = query,
            onDismiss = { showCustom = false },
            onSave = { name, n ->
                vm.addCustomFood(name, meal, n)
                showCustom = false
                onCustomAdded()
            },
        )
    }
}

@Composable
fun MealChips(selected: MealType, onSelect: (MealType) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MealType.entries.forEach { m ->
            FilterChip(
                selected = m == selected,
                onClick = { onSelect(m) },
                label = { Text("${m.emoji} ${m.label}") },
            )
        }
    }
}

/** One search result: name, typical serving with calories, and key macros. */
@Composable
private fun FoodRow(food: FoodItem, onClick: () -> Unit) {
    val serving = food.servings.firstOrNull()
    val n = serving?.let { food.nutrientsFor(it.grams) } ?: food.per100g
    val portion = serving?.let { "1 ${it.label} (${fmt(it.grams)} g)" } ?: "100 g"
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                food.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            Text("${fmtInt(n.kcal)} kcal", style = MaterialTheme.typography.labelLarge, color = NutrientColors.Calories)
        }
        Spacer(Modifier.height(2.dp))
        Text(
            buildString {
                append(portion)
                append(" · P ${fmt(n.protein)} g · C ${fmt(n.carbs)} g · F ${fmt(n.fat)} g")
                if (food.source != "INDB") append(" · ${food.source}")
                if (food.warning == "fried") append(" · ⚠ may be overestimated")
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun CustomFoodDialog(initialName: String, onDismiss: () -> Unit, onSave: (String, Nutrients) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var kcal by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }
    var carbs by rememberSaveable { mutableStateOf("") }
    var fat by rememberSaveable { mutableStateOf("") }
    val kcalVal = kcal.toDoubleOrNull()
    fun opt(s: String): Double? = if (s.isBlank()) 0.0 else s.toDoubleOrNull()
    val valid = name.isNotBlank() && kcalVal != null && opt(protein) != null && opt(carbs) != null && opt(fat) != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom food") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("For one portion as you ate it. Only calories are required.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(60) }, label = { Text("Food name") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                NumberField(kcal, { kcal = it.take(5) }, "Calories", suffix = "kcal")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(protein, { protein = it.take(5) }, "Protein", Modifier.weight(1f), suffix = "g")
                    NumberField(carbs, { carbs = it.take(5) }, "Carbs", Modifier.weight(1f), suffix = "g")
                    NumberField(fat, { fat = it.take(5) }, "Fat", Modifier.weight(1f), suffix = "g")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    if (kcalVal != null) {
                        onSave(
                            name,
                            Nutrients(
                                kcal = kcalVal,
                                protein = opt(protein) ?: 0.0,
                                carbs = opt(carbs) ?: 0.0,
                                fat = opt(fat) ?: 0.0,
                            ),
                        )
                    }
                },
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
