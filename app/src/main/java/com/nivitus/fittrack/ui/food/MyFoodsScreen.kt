@file:OptIn(ExperimentalMaterial3Api::class)

package com.nivitus.fittrack.ui.food

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nivitus.fittrack.data.food.UserFoods.toFoodItem
import com.nivitus.fittrack.data.model.FoodItem
import com.nivitus.fittrack.data.model.Nutrients
import com.nivitus.fittrack.data.model.Recipe
import com.nivitus.fittrack.data.model.RecipeIngredient
import com.nivitus.fittrack.ui.AppViewModel
import com.nivitus.fittrack.ui.components.ConfirmDialog
import com.nivitus.fittrack.ui.components.MacroSplitBar
import com.nivitus.fittrack.ui.components.NumberField
import com.nivitus.fittrack.ui.components.SectionCard
import com.nivitus.fittrack.ui.components.SectionTitle
import com.nivitus.fittrack.ui.components.digitsInput
import com.nivitus.fittrack.ui.components.fmt
import com.nivitus.fittrack.ui.components.fmtInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// =========================================================================================
// My foods & recipes
// =========================================================================================

@Composable
fun MyFoodsScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onOpenFood: (String) -> Unit,
    onEditRecipe: (Long) -> Unit,
) {
    val customFoods by vm.customFoods.collectAsState()
    val recipes by vm.recipes.collectAsState()
    var confirmDelete by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val mine = customFoods.filter { it.overridesId == null }
    val edited = customFoods.filter { it.overridesId != null }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My foods & recipes") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    "Shared by everyone on this phone. Recipes and saved foods appear in search like any other food.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Recipes", Modifier.weight(1f))
                    TextButton(onClick = { onEditRecipe(0L) }) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Text("New recipe")
                    }
                }
            }
            if (recipes.isEmpty()) {
                item { EmptyHint("Build a home recipe once (e.g. your chicken curry), then log a serving in one tap.") }
            }
            items(recipes, key = { "recipe-${it.id}" }) { r ->
                val f = r.toFoodItem()
                val perServing = f.nutrientsFor(f.servings.first().grams)
                ItemRow(
                    title = r.name,
                    subtitle = "${r.servings} servings · ${fmtInt(perServing.kcal)} kcal, P ${fmt(perServing.protein)} g per serving",
                    onClick = { onEditRecipe(r.id) },
                    onDelete = { confirmDelete = "recipe \"${r.name}\"" to { vm.deleteRecipe(r.id) } },
                )
            }

            item { SectionTitle("Saved foods") }
            if (mine.isEmpty()) item { EmptyHint("Custom foods you save while logging appear here.") }
            items(mine, key = { "food-${it.id}" }) { c ->
                ItemRow(
                    title = c.name,
                    subtitle = "1 ${c.servingLabel}${c.servingGrams?.let { " (${fmt(it)} g)" } ?: ""} · ${fmtInt(c.perServing.kcal)} kcal",
                    onClick = { onOpenFood(c.toFoodItem().id) },
                    onDelete = { confirmDelete = "\"${c.name}\"" to { vm.deleteCustomFood(c.id) } },
                )
            }

            if (edited.isNotEmpty()) {
                item { SectionTitle("Foods with your corrected values") }
                items(edited, key = { "edit-${it.id}" }) { c ->
                    ItemRow(
                        title = c.name,
                        subtitle = "${fmtInt(c.perServing.kcal)} kcal per 100 g (edited)",
                        onClick = { c.overridesId?.let(onOpenFood) },
                        onDelete = { confirmDelete = "your edits to \"${c.name}\"" to { vm.deleteCustomFood(c.id) } },
                    )
                }
            }
        }
    }

    confirmDelete?.let { (what, action) ->
        ConfirmDialog(
            title = "Delete?",
            text = "Delete $what? Entries you already logged are not affected.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = { action(); confirmDelete = null },
            onDismiss = { confirmDelete = null },
        )
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp))
}

@Composable
private fun ItemRow(title: String, subtitle: String, onClick: () -> Unit, onDelete: () -> Unit) {
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete $title", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// =========================================================================================
// Recipe editor
// =========================================================================================

@Composable
fun RecipeEditorScreen(vm: AppViewModel, recipeId: Long, onBack: () -> Unit) {
    val recipes by vm.recipes.collectAsState()
    val existing = recipes.firstOrNull { it.id == recipeId }
    val scope = rememberCoroutineScope()

    var initialized by remember { mutableStateOf(recipeId == 0L) }
    var name by rememberSaveable { mutableStateOf("") }
    var servings by rememberSaveable { mutableStateOf("4") }
    var cookedWeight by rememberSaveable { mutableStateOf("") }
    val ingredients = remember { mutableStateListOf<RecipeIngredient>() }
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    // Load the saved recipe once it arrives from the database.
    LaunchedEffect(existing) {
        if (!initialized && existing != null) {
            name = existing.name
            servings = existing.servings.toString()
            cookedWeight = existing.cookedWeightG?.let { fmt(it) } ?: ""
            ingredients.clear()
            ingredients.addAll(existing.ingredients)
            initialized = true
        }
    }

    val servingsVal = servings.toIntOrNull()
    val cookedVal = cookedWeight.toDoubleOrNull()
    val valid = name.isNotBlank() && ingredients.isNotEmpty() && servingsVal != null && servingsVal in 1..50 &&
        (cookedWeight.isBlank() || (cookedVal != null && cookedVal > 0))
    val total = ingredients.fold(Nutrients.ZERO) { acc, i -> acc + i.nutrients }
    val perServing = total * (1.0 / (servingsVal ?: 1).coerceAtLeast(1))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (recipeId == 0L) "New recipe" else "Edit recipe") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    if (recipeId != 0L) IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete recipe")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it.take(50) }, label = { Text("Recipe name") },
                        placeholder = { Text("e.g. My chicken curry") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NumberField(servings, { servings = digitsInput(it).take(2) }, "Servings", Modifier.weight(1f),
                            decimal = false, isError = servingsVal == null || servingsVal !in 1..50)
                        NumberField(cookedWeight, { cookedWeight = it.take(5) }, "Cooked weight", Modifier.weight(1f),
                            suffix = "g", supportingText = "Optional")
                    }
                }
                item {
                    Text(
                        "Add ingredients with their RAW weights, including oil and ghee. Weighing the finished dish (cooked weight) lets you log it by grams too.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Ingredients (${ingredients.size})", Modifier.weight(1f))
                        TextButton(onClick = { picking = true }) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Text("Add")
                        }
                    }
                }
                items(ingredients.toList().withIndex().toList(), key = { "${it.index}-${it.value.name}" }) { (i, ing) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(ing.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                (if (ing.grams > 0) "${fmt(ing.grams)} g · " else "") + "${fmtInt(ing.nutrients.kcal)} kcal · P ${fmt(ing.nutrients.protein)} g",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { ingredients.removeAt(i) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove ${ing.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                if (ingredients.isNotEmpty()) {
                    item {
                        SectionCard {
                            Text("Per serving", style = MaterialTheme.typography.titleMedium)
                            Text("${fmtInt(perServing.kcal)} kcal", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(8.dp))
                            MacroSplitBar(perServing)
                            Spacer(Modifier.height(8.dp))
                            Text("Whole recipe: ${fmtInt(total.kcal)} kcal · ${fmt(ingredients.sumOf { it.grams })} g raw",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Button(
                onClick = {
                    if (valid && servingsVal != null) {
                        scope.launch {
                            vm.saveRecipe(Recipe(recipeId, name.trim(), servingsVal, cookedVal, ingredients.toList()))
                            onBack()
                        }
                    }
                },
                enabled = valid,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
            ) { Text("Save recipe") }
        }
    }

    if (picking) {
        IngredientPicker(vm, onDismiss = { picking = false }, onPick = { ingredients.add(it); picking = false })
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete recipe?",
            text = "Delete \"$name\"? Entries you already logged are not affected.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = { confirmDelete = false; vm.deleteRecipe(recipeId); onBack() },
            onDismiss = { confirmDelete = false },
        )
    }
}

/** Search a food and enter its raw weight. */
@Composable
private fun IngredientPicker(vm: AppViewModel, onDismiss: () -> Unit, onPick: (RecipeIngredient) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<FoodItem>>(emptyList()) }
    var chosen by remember { mutableStateOf<FoodItem?>(null) }
    var amount by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(query) {
        if (query.isBlank()) results = emptyList() else {
            delay(150)
            results = vm.search(query).filter { !it.id.startsWith("recipe:") }.take(20)
        }
    }

    val c = chosen
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (c == null) "Add ingredient" else c.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            if (c == null) {
                Column {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        placeholder = { Text("Search ingredient") }, modifier = Modifier.fillMaxWidth(),
                    )
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(results, key = { it.id }) { f ->
                            Column(Modifier.fillMaxWidth().clickable {
                                chosen = f
                                amount = if (f.gramsKnown) "" else "1"
                            }.padding(vertical = 10.dp)) {
                                Text(f.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (f.gramsKnown) "${fmtInt(f.per100g.kcal)} kcal per 100 g" else "${fmtInt(f.per100g.kcal)} kcal per ${f.servings.firstOrNull()?.label ?: "portion"}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(amount, { amount = it.take(6) }, if (c.gramsKnown) "Raw weight" else "Portions",
                        suffix = if (c.gramsKnown) "g" else null)
                    if (c.gramsKnown && c.servings.isNotEmpty()) {
                        Text(c.servings.joinToString(" · ") { "${it.label} = ${fmt(it.grams)} g" },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { chosen = null }) { Text("Choose another food") }
                }
            }
        },
        confirmButton = {
            val a = amount.toDoubleOrNull()
            TextButton(
                enabled = c != null && a != null && a > 0,
                onClick = {
                    if (c != null && a != null) {
                        val units = if (c.gramsKnown) a else a * 100.0
                        onPick(RecipeIngredient(c.id, c.name, if (c.gramsKnown) a else 0.0, c.nutrientsFor(units)))
                    }
                },
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
