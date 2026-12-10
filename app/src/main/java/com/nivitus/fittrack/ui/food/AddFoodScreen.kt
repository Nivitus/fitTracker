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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import com.nivitus.fittrack.data.model.FoodKind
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
    onMyFoods: () -> Unit,
    onCustomAdded: () -> Unit,
) {
    val favoriteIds by vm.favoriteIds.collectAsState()
    val usage by vm.usage.collectAsState()
    val customFoods by vm.customFoods.collectAsState()
    val recipes by vm.recipes.collectAsState()

    var meal by rememberSaveable { mutableStateOf(initialMeal) }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<FoodItem>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    var favorites by remember { mutableStateOf<List<FoodItem>>(emptyList()) }
    var recent by remember { mutableStateOf<List<FoodItem>>(emptyList()) }
    var showCustom by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(favoriteIds, usage, customFoods, recipes) {
        favorites = vm.foods(favoriteIds)
        recent = vm.foods(usage.map { it.foodId }.filter { it !in favoriteIds }.take(15))
    }
    LaunchedEffect(query, customFoods, recipes) {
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
                actions = { TextButton(onClick = onMyFoods) { Text("My foods") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            MealChips(meal) { meal = it }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search, e.g. grilled chicken, dal, idli") },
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
                    if (favorites.isNotEmpty()) {
                        item { SectionTitle("⭐ Favourites") }
                        items(favorites, key = { "f-" + it.id }) { f -> FoodRow(f, true) { onOpenFood(f.id, meal) } }
                    }
                    if (recent.isNotEmpty()) {
                        item { SectionTitle("Recent") }
                        items(recent, key = { "r-" + it.id }) { f -> FoodRow(f, false) { onOpenFood(f.id, meal) } }
                    }
                    if (favorites.isEmpty() && recent.isEmpty()) {
                        item {
                            Text(
                                "Tip: star foods you eat often and they'll appear here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    }
                } else {
                    if (searched && results.isEmpty()) {
                        item {
                            Text(
                                "No match for \"$query\". Try a simpler word or another name, or add it as a custom food.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp),
                            )
                        }
                    }
                    items(results, key = { it.id }) { f -> FoodRow(f, f.id in favoriteIds) { onOpenFood(f.id, meal) } }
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
            onSave = { name, n, label, grams, save ->
                vm.addCustomFood(name, meal, n, label, grams, save)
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

/** One search result: name, typical serving with calories, key macros and where it comes from. */
@Composable
fun FoodRow(food: FoodItem, favorite: Boolean, onClick: () -> Unit) {
    val serving = food.servings.firstOrNull()
    val n = serving?.let { food.nutrientsFor(it.grams) } ?: food.per100g
    val portion = when {
        !food.gramsKnown -> "1 ${serving?.label ?: "serving"}"
        serving != null -> "1 ${serving.label} (${fmt(serving.grams)} g)"
        else -> "100 g"
    }
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                (if (favorite) "⭐ " else "") + food.name,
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
                if (food.preparations.isNotEmpty()) append(" · raw, choose cooking")
                if (food.kind != FoodKind.DATABASE || food.source != "INDB") append(" · ${food.source}")
                if (food.warning == "fried") append(" · ⚠ may be overestimated")
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun CustomFoodDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (name: String, perServing: Nutrients, servingLabel: String, servingGrams: Double?, save: Boolean) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var label by rememberSaveable { mutableStateOf("serving") }
    var grams by rememberSaveable { mutableStateOf("") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }
    var carbs by rememberSaveable { mutableStateOf("") }
    var fat by rememberSaveable { mutableStateOf("") }
    var save by rememberSaveable { mutableStateOf(true) }
    val kcalVal = kcal.toDoubleOrNull()
    fun opt(s: String): Double? = if (s.isBlank()) 0.0 else s.toDoubleOrNull()
    val gramsVal = grams.toDoubleOrNull()
    val valid = name.isNotBlank() && kcalVal != null && opt(protein) != null && opt(carbs) != null && opt(fat) != null &&
        (grams.isBlank() || (gramsVal != null && gramsVal > 0))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom food") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Values for ONE portion. Only calories are required.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(60) }, label = { Text("Food name") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = label, onValueChange = { label = it.take(20) }, label = { Text("Portion") },
                        singleLine = true, modifier = Modifier.weight(1f),
                    )
                    NumberField(grams, { grams = it.take(5) }, "Weight", Modifier.weight(1f), suffix = "g")
                }
                NumberField(kcal, { kcal = it.take(5) }, "Calories", suffix = "kcal")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(protein, { protein = it.take(5) }, "Protein", Modifier.weight(1f), suffix = "g")
                    NumberField(carbs, { carbs = it.take(5) }, "Carbs", Modifier.weight(1f), suffix = "g")
                    NumberField(fat, { fat = it.take(5) }, "Fat", Modifier.weight(1f), suffix = "g")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Save to My foods", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = save, onCheckedChange = { save = it })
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
                            Nutrients(kcal = kcalVal, protein = opt(protein) ?: 0.0, carbs = opt(carbs) ?: 0.0, fat = opt(fat) ?: 0.0),
                            label,
                            gramsVal,
                            save,
                        )
                    }
                },
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
