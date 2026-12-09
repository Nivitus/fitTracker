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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.unit.dp
import com.nivitus.fittrack.data.model.FoodItem
import com.nivitus.fittrack.data.model.MealType
import com.nivitus.fittrack.ui.AppViewModel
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
) {
    var food by remember { mutableStateOf<FoodItem?>(null) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(foodId) {
        food = vm.food(foodId)
        loaded = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Food details") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        val f = food
        when {
            f != null -> FoodDetailContent(vm, f, initialMeal, Modifier.padding(padding), onAdded)
            !loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("This food isn't in the database any more.")
            }
        }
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
    // Unit options: each typical serving, plus grams (index == servings.size).
    val gramsIndex = food.servings.size
    var unitIndex by rememberSaveable { mutableStateOf(0) }
    var amountText by rememberSaveable { mutableStateOf(if (food.servings.isEmpty()) "100" else "1") }
    var meal by rememberSaveable { mutableStateOf(initialMeal) }

    val serving = food.servings.getOrNull(unitIndex)
    val amount = amountText.toDoubleOrNull()
    val grams = when {
        amount == null -> 0.0
        serving != null -> amount * serving.grams
        else -> amount
    }
    val valid = amount != null && amount > 0 && grams <= 5000
    val n = food.nutrientsFor(grams)
    val step = if (serving != null) 0.5 else 10.0

    Column(modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text(food.name, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Source: ${food.source} · ${fmtInt(food.per100g.kcal)} kcal per 100 g",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (food.warning == "fried") {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
                    Text(
                        "⚠ Deep-fried recipe: the source data counts all the frying oil as eaten, so calories and fat are likely overestimated.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            SectionCard {
                Text("How much?", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    food.servings.forEachIndexed { i, s ->
                        FilterChip(
                            selected = unitIndex == i,
                            onClick = {
                                if (unitIndex != i) { unitIndex = i; amountText = "1" }
                            },
                            label = { Text("${s.label} (${fmt(s.grams)} g)") },
                        )
                    }
                    FilterChip(
                        selected = unitIndex == gramsIndex,
                        onClick = {
                            if (unitIndex != gramsIndex) { unitIndex = gramsIndex; amountText = "100" }
                        },
                        label = { Text("grams") },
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
                if (serving != null && valid) {
                    Text(
                        "= ${fmt(grams)} g",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp, start = 60.dp),
                    )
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
                        vm.addFood(food, meal, amount, serving)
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
