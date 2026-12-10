@file:OptIn(ExperimentalMaterial3Api::class)

package com.nivitus.fittrack.ui.food

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nivitus.fittrack.data.model.FoodItem
import com.nivitus.fittrack.data.model.FoodKind
import com.nivitus.fittrack.data.model.MealType
import com.nivitus.fittrack.data.model.Nutrients
import com.nivitus.fittrack.domain.Cooking
import com.nivitus.fittrack.ui.AppViewModel
import com.nivitus.fittrack.ui.components.ChoiceRow
import com.nivitus.fittrack.ui.components.MacroSplitBar
import com.nivitus.fittrack.ui.components.NumberField
import com.nivitus.fittrack.ui.components.NutrientTable
import com.nivitus.fittrack.ui.components.SectionCard
import com.nivitus.fittrack.ui.components.fmt
import com.nivitus.fittrack.ui.components.fmtInt
import com.nivitus.fittrack.ui.theme.NutrientColors

@Composable
fun FoodDetailScreen(
    vm: AppViewModel,
    foodId: String,
    initialMeal: MealType,
    onBack: () -> Unit,
    onAdded: () -> Unit,
    onEditRecipe: (Long) -> Unit,
) {
    val customFoods by vm.customFoods.collectAsState()
    val recipes by vm.recipes.collectAsState()
    val favoriteIds by vm.favoriteIds.collectAsState()
    var food by remember { mutableStateOf<FoodItem?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }

    // Reload when the user's foods change (e.g. after editing values).
    LaunchedEffect(foodId, customFoods, recipes) {
        food = vm.food(foodId)
        loaded = true
    }

    val f = food
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Food details") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    if (f != null) {
                        val fav = f.id in favoriteIds
                        IconButton(onClick = { vm.toggleFavorite(f.id) }) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = if (fav) "Remove from favourites" else "Add to favourites",
                                tint = if (fav) Color(0xFFF5B700) else MaterialTheme.colorScheme.outline,
                            )
                        }
                        if (f.kind == FoodKind.RECIPE) {
                            IconButton(onClick = { onEditRecipe(f.id.removePrefix("recipe:").toLongOrNull() ?: 0L) }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit recipe")
                            }
                        } else {
                            IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, contentDescription = "Edit values") }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        when {
            f != null -> FoodDetailContent(vm, f, initialMeal, Modifier.padding(padding), onAdded)
            !loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("This food isn't available any more.")
            }
        }
    }

    if (editing && f != null) {
        EditValuesDialog(
            food = f,
            onSave = { vm.editFoodValues(f, it); editing = false },
            onRestore = if (f.kind == FoodKind.EDITED) ({ vm.resetFoodValues(f.id); editing = false }) else null,
            onDismiss = { editing = false },
        )
    }
}

@Composable
private fun FoodDetailContent(
    vm: AppViewModel,
    food: FoodItem,
    initialMeal: MealType,
    modifier: Modifier,
    onAdded: () -> Unit,
) {
    // Remember how this profile logged the food last time.
    val last = remember(food.id) { vm.usageFor(food.id) }
    val gramsIndex = food.servings.size
    val allowGrams = food.gramsKnown
    val startIndex = when {
        last != null && last.lastUnit == "g" && allowGrams -> gramsIndex
        last != null -> food.servings.indexOfFirst { it.label == last.lastUnit }.takeIf { it >= 0 } ?: 0
        food.servings.isEmpty() -> gramsIndex
        else -> 0
    }
    val defaultPrep = food.preparations.firstOrNull { p -> listOf("raw", "dry").none { p.label.lowercase().contains(it) } }
        ?: food.preparations.firstOrNull()
    val startPrep = food.preparations.indexOfFirst { it.label == last?.lastPrep }.takeIf { it >= 0 }
        ?: food.preparations.indexOf(defaultPrep)

    var unitIndex by rememberSaveable(food.id) { mutableStateOf(startIndex) }
    var amountText by rememberSaveable(food.id) {
        mutableStateOf(last?.lastQuantity?.let { fmt(it) } ?: if (startIndex == gramsIndex) "100" else "1")
    }
    var prepIndex by rememberSaveable(food.id) { mutableStateOf(startPrep) }
    var weighedCooked by rememberSaveable(food.id) { mutableStateOf(last?.lastWeighedCooked ?: true) }
    var meal by rememberSaveable { mutableStateOf(initialMeal) }

    val serving = food.servings.getOrNull(unitIndex)
    val prep = food.preparations.getOrNull(prepIndex)
    val amount = amountText.toDoubleOrNull()
    val weighed = when {
        amount == null -> 0.0
        serving != null -> amount * serving.grams
        else -> amount
    }
    val showWeighToggle = serving == null && Cooking.changesWeight(prep)
    val cooked = showWeighToggle && weighedCooked
    val valid = amount != null && amount > 0 && weighed <= 5000
    val n = Cooking.nutrients(food, weighed, prep, cooked)
    val step = if (serving != null) 0.5 else 10.0

    Column(modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text(food.name, style = MaterialTheme.typography.headlineSmall)
                Text(
                    buildString {
                        append("Source: ${food.source}")
                        if (food.gramsKnown) append(" · ${fmtInt(food.per100g.kcal)} kcal per 100 g")
                        if (food.preparations.isNotEmpty()) append(" (raw)")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (food.warning == "fried") {
                Notice("⚠ Deep-fried recipe: the source data counts all the frying oil as eaten, so calories and fat are likely overestimated. Tap ✏️ to correct the values.")
            }
            if (food.kind == FoodKind.EDITED) Notice("✏️ You edited this food's values.")

            if (food.preparations.isNotEmpty()) {
                SectionCard {
                    Text("How was it cooked?", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        food.preparations.forEachIndexed { i, p ->
                            FilterChip(selected = prepIndex == i, onClick = { prepIndex = i }, label = { Text(p.label) })
                        }
                    }
                    prep?.let { p ->
                        if (Cooking.changesWeight(p) || p.addedFatPer100gRaw > 0) {
                            val cookedPer100 = Cooking.per100gCooked(food, p)
                            Text(
                                buildString {
                                    append("${fmtInt(cookedPer100.kcal)} kcal per 100 g cooked")
                                    if (p.addedFatPer100gRaw > 0) append(" · includes ~${fmt(p.addedFatPer100gRaw)} g oil per 100 g raw")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            }

            SectionCard {
                Text("How much?", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    food.servings.forEachIndexed { i, s ->
                        FilterChip(
                            selected = unitIndex == i,
                            onClick = { if (unitIndex != i) { unitIndex = i; amountText = "1" } },
                            label = { Text(if (food.gramsKnown) "${s.label} (${fmt(s.grams)} g)" else s.label) },
                        )
                    }
                    if (allowGrams) {
                        FilterChip(
                            selected = unitIndex == gramsIndex,
                            onClick = { if (unitIndex != gramsIndex) { unitIndex = gramsIndex; amountText = "100" } },
                            label = { Text("grams") },
                        )
                    }
                }
                if (showWeighToggle) {
                    Spacer(Modifier.height(12.dp))
                    ChoiceRow(listOf(true, false), weighedCooked, { if (it) "Weighed cooked" else "Weighed raw" }) { weighedCooked = it }
                    Text(
                        if (weighedCooked) "Weight of the food as eaten. We convert it back to raw using ${prep?.label?.lowercase()} yield (${fmt(prep?.yieldFactor ?: 1.0)}×)."
                        else "Weight before cooking.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedIconButton(
                        onClick = { amountText = fmt(((amount ?: 0.0) - step).coerceAtLeast(0.0)) },
                        modifier = Modifier.size(48.dp),
                    ) { Text("−", style = MaterialTheme.typography.titleLarge) }
                    NumberField(
                        amountText, { amountText = it.take(6) },
                        label = if (serving != null) "Number of ${serving.label}" else "Grams",
                        modifier = Modifier.weight(1f),
                        suffix = if (serving != null) null else "g",
                        isError = !valid,
                    )
                    OutlinedIconButton(
                        onClick = { amountText = fmt((amount ?: 0.0) + step) },
                        modifier = Modifier.size(48.dp),
                    ) { Text("+", style = MaterialTheme.typography.titleLarge) }
                }
                if (serving != null && valid && food.gramsKnown) {
                    Text(
                        "= ${fmt(weighed)} g" + (if (food.preparations.isNotEmpty()) " raw" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp, start = 60.dp),
                    )
                }
                if (last != null) {
                    Text("Filled in from last time", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
                }
            }

            SectionCard {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(fmtInt(n.kcal), style = MaterialTheme.typography.displaySmall, color = NutrientColors.Calories)
                    Text(" kcal", style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                }
                Spacer(Modifier.height(12.dp))
                MacroSplitBar(n)
            }

            SectionCard {
                Text("Nutrition facts", style = MaterialTheme.typography.titleMedium)
                NutrientTable(n)
            }

            Text("Add to", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 4.dp))
        }
        Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            MealChips(meal) { meal = it }
            Button(
                onClick = {
                    if (valid && amount != null) {
                        vm.addFood(food, meal, amount, serving, prep, cooked)
                        onAdded()
                    }
                },
                enabled = valid,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(56.dp),
            ) { Text("Add to ${meal.label} · ${fmtInt(n.kcal)} kcal") }
        }
    }
}

@Composable
private fun Notice(text: String) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(12.dp))
    }
}

/** Correct a food's main values. Stored per 100 g (per portion for foods without a weight). */
@Composable
private fun EditValuesDialog(food: FoodItem, onSave: (Nutrients) -> Unit, onRestore: (() -> Unit)?, onDismiss: () -> Unit) {
    val base = food.per100g
    var kcal by rememberSaveable { mutableStateOf(fmt(base.kcal)) }
    var protein by rememberSaveable { mutableStateOf(fmt(base.protein)) }
    var carbs by rememberSaveable { mutableStateOf(fmt(base.carbs)) }
    var fat by rememberSaveable { mutableStateOf(fmt(base.fat)) }
    var fibre by rememberSaveable { mutableStateOf(fmt(base.fibre)) }
    var sugar by rememberSaveable { mutableStateOf(fmt(base.sugar)) }
    val values = listOf(kcal, protein, carbs, fat, fibre, sugar).map { it.toDoubleOrNull() }
    val valid = values.all { it != null && it >= 0 } && (values[0] ?: 0.0) <= 1000
    val rawNote = if (food.preparations.isNotEmpty()) " raw" else ""
    val per = if (food.gramsKnown) "per 100 g$rawNote" else "per ${food.servings.firstOrNull()?.label ?: "portion"}"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit values") },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Values $per. Your version is used from now on; past entries don't change.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                NumberField(kcal, { kcal = it.take(6) }, "Calories", suffix = "kcal")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(protein, { protein = it.take(5) }, "Protein", Modifier.weight(1f), suffix = "g")
                    NumberField(carbs, { carbs = it.take(5) }, "Carbs", Modifier.weight(1f), suffix = "g")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(fat, { fat = it.take(5) }, "Fat", Modifier.weight(1f), suffix = "g")
                    NumberField(fibre, { fibre = it.take(5) }, "Fibre", Modifier.weight(1f), suffix = "g")
                }
                NumberField(sugar, { sugar = it.take(5) }, "Sugar", suffix = "g")
                if (onRestore != null) TextButton(onClick = onRestore) { Text("Restore original values") }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(base.copy(
                        kcal = values[0] ?: base.kcal, protein = values[1] ?: base.protein, carbs = values[2] ?: base.carbs,
                        fat = values[3] ?: base.fat, fibre = values[4] ?: base.fibre, sugar = values[5] ?: base.sugar,
                    ))
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
