@file:OptIn(ExperimentalMaterial3Api::class)

package com.nivitus.fittrack.ui.profile

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.nivitus.fittrack.ui.AppViewModel
import com.nivitus.fittrack.ui.components.NumberField
import com.nivitus.fittrack.ui.components.SectionCard
import com.nivitus.fittrack.ui.components.SectionTitle
import com.nivitus.fittrack.ui.components.fmt
import com.nivitus.fittrack.ui.components.fmtInt
import com.nivitus.fittrack.ui.onboarding.CalcLine
import com.nivitus.fittrack.ui.onboarding.ProfileForm

private enum class EditTarget { CALORIES, PROTEIN, WEIGHT }

@Composable
fun ProfileScreen(vm: AppViewModel, onEditDetails: () -> Unit) {
    val profile = vm.profile ?: return
    val targets = vm.targets ?: return
    val macros = vm.macroTargets ?: return
    val b = vm.breakdown() ?: return
    var editing by remember { mutableStateOf<EditTarget?>(null) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        profile.name.take(1).uppercase(),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(profile.name, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${profile.age} yrs · ${fmt(profile.heightCm)} cm · ${fmt(profile.weightKg)} kg",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item { SectionTitle("Daily targets") }
        item {
            SectionCard {
                TargetRow("Calories", "${fmtInt(targets.kcal.toDouble())} kcal",
                    if (targets.kcalCustom) "Custom · recommended ${fmtInt(b.recommendedKcal.toDouble())}" else "Recommended") {
                    editing = EditTarget.CALORIES
                }
                TargetRow("Protein", "${targets.protein} g",
                    if (targets.proteinCustom) "Custom" else "1.6 g per kg body weight") {
                    editing = EditTarget.PROTEIN
                }
                TargetRow("Target weight", targets.targetWeightKg?.let { "${fmt(it)} kg" } ?: "Not set", "Optional") {
                    editing = EditTarget.WEIGHT
                }
                Spacer(Modifier.height(8.dp))
                CalcLine("Carbohydrates", "${macros.carbs} g")
                CalcLine("Fat (25% of calories)", "${macros.fat} g")
                CalcLine("Fibre (at least)", "${macros.fibre} g")
                CalcLine("Sugar (at most)", "${macros.sugarMax} g")
            }
        }

        item { SectionTitle("How your target is calculated") }
        item {
            SectionCard {
                CalcLine("Resting energy (BMR)", "${fmtInt(b.bmr)} kcal")
                CalcLine("× ${profile.activity.label.lowercase()} (${profile.activity.factor})", "${fmtInt(b.tdee)} kcal")
                CalcLine(profile.goal.label, (if (b.goalDelta > 0) "+" else "") + "${b.goalDelta} kcal")
                CalcLine("Recommended", "${fmtInt(b.recommendedKcal.toDouble())} kcal")
                Text(
                    "Mifflin-St Jeor equation. It's an estimate: if your weight trend after 2–3 weeks doesn't match your goal, adjust by 100–200 kcal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        item { SectionTitle("Your details") }
        item {
            SectionCard {
                CalcLine("Sex", profile.sex.label)
                CalcLine("Age", "${profile.age} years")
                CalcLine("Height", "${fmt(profile.heightCm)} cm")
                CalcLine("Weight", "${fmt(profile.weightKg)} kg")
                CalcLine("Activity", profile.activity.label)
                CalcLine("Goal", profile.goal.label)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onEditDetails, modifier = Modifier.fillMaxWidth()) { Text("Edit details") }
            }
        }

        item { SectionTitle("About") }
        item {
            SectionCard {
                Text(
                    "Food data: Indian Nutrient Databank (INDB 2024.11) by Anuvaad Solutions, plus common foods with approximate USDA-based values.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "All your data stays on this phone. FitTrack v0.2",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    when (editing) {
        EditTarget.CALORIES -> EditNumberDialog(
            title = "Daily calorie target",
            initial = targets.kcal.toString(),
            suffix = "kcal",
            range = 800.0..6000.0,
            resetLabel = "Use recommended (${b.recommendedKcal})",
            onReset = { vm.resetCalorieTarget(); editing = null },
            onSave = { vm.setCalorieTarget(it.toInt()); editing = null },
            onDismiss = { editing = null },
        )
        EditTarget.PROTEIN -> EditNumberDialog(
            title = "Daily protein target",
            initial = targets.protein.toString(),
            suffix = "g",
            range = 20.0..400.0,
            resetLabel = "Use recommended",
            onReset = { vm.resetProteinTarget(); editing = null },
            onSave = { vm.setProteinTarget(it.toInt()); editing = null },
            onDismiss = { editing = null },
        )
        EditTarget.WEIGHT -> EditNumberDialog(
            title = "Target weight",
            initial = targets.targetWeightKg?.let { fmt(it) } ?: "",
            suffix = "kg",
            range = 25.0..300.0,
            resetLabel = "Clear",
            onReset = { vm.setTargetWeight(null); editing = null },
            onSave = { vm.setTargetWeight(it); editing = null },
            onDismiss = { editing = null },
        )
        null -> Unit
    }
}

@Composable
private fun TargetRow(label: String, value: String, hint: String, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit $label") }
    }
}

@Composable
private fun EditNumberDialog(
    title: String,
    initial: String,
    suffix: String,
    range: ClosedFloatingPointRange<Double>,
    resetLabel: String,
    onReset: () -> Unit,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val v = text.toDoubleOrNull()
    val ok = v != null && v in range
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                NumberField(text, { text = it.take(6) }, title, suffix = suffix, isError = !ok,
                    supportingText = "Between ${fmt(range.start)} and ${fmt(range.endInclusive)} $suffix")
                TextButton(onClick = onReset) { Text(resetLabel) }
            }
        },
        confirmButton = { TextButton(onClick = { if (v != null && ok) onSave(v) }, enabled = ok) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun EditProfileScreen(vm: AppViewModel, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit details") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        ProfileForm(
            initial = vm.profile,
            submitLabel = "Save changes",
            modifier = Modifier.padding(padding),
            onSubmit = { vm.updateProfile(it); onBack() },
        )
    }
}
