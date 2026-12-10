@file:OptIn(ExperimentalMaterial3Api::class)

package com.nivitus.fittrack.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nivitus.fittrack.data.model.BodyEntry
import com.nivitus.fittrack.data.model.Profile
import com.nivitus.fittrack.domain.BodyComposition
import com.nivitus.fittrack.domain.BodyFatCalculator
import com.nivitus.fittrack.domain.CalorieCalculator
import com.nivitus.fittrack.ui.AppViewModel
import com.nivitus.fittrack.ui.components.BodyEntryDialog
import com.nivitus.fittrack.ui.components.ConfirmDialog
import com.nivitus.fittrack.ui.components.NumberField
import com.nivitus.fittrack.ui.components.SectionCard
import com.nivitus.fittrack.ui.components.SectionTitle
import com.nivitus.fittrack.ui.components.StatTile
import com.nivitus.fittrack.ui.components.fmt
import com.nivitus.fittrack.ui.components.fmtInt
import com.nivitus.fittrack.ui.home.Avatar
import com.nivitus.fittrack.ui.macroTargets
import com.nivitus.fittrack.ui.onboarding.CalcLine
import com.nivitus.fittrack.ui.onboarding.ProfileForm
import com.nivitus.fittrack.ui.progress.BodyFatSummary
import com.nivitus.fittrack.ui.theme.NutrientColors
import com.nivitus.fittrack.ui.today
import java.time.LocalDate

private enum class EditTarget { CALORIES, PROTEIN, WEIGHT }

@Composable
fun ProfileScreen(
    vm: AppViewModel,
    onEditDetails: () -> Unit,
    onManageProfiles: () -> Unit,
    onAddProfile: () -> Unit,
    onMyFoods: () -> Unit,
) {
    val profile by vm.profile.collectAsState()
    val profiles by vm.profiles.collectAsState()
    val body by vm.body.collectAsState()
    var editing by remember { mutableStateOf<EditTarget?>(null) }
    var measuring by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf<android.net.Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { vm.exportBackup(it) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        confirmRestore = uri
    }

    val p = profile
    if (p == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val d = p.details
    val t = p.targets
    val macros = macroTargets(t)
    val b = CalorieCalculator.breakdown(d)
    val snapshot = BodyComposition.current(d, body)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ---------- Header with profile switcher ----------
        item { ProfileHeader(p, profiles, vm::switchProfile, onAddProfile, onManageProfiles) }

        // ---------- Body composition ----------
        item { SectionTitle("Body composition") }
        item {
            SectionCard {
                BodyFatSummary(snapshot, d.sex, showDetails = true)
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatTile(fmt(snapshot.bmi), "BMI")
                    StatTile(BodyFatCalculator.bmiCategory(snapshot.bmi), "BMI class")
                    StatTile(body.lastOrNull { it.waistCm != null }?.waistCm?.let { "${fmt(it)} cm" } ?: "–", "Waist")
                }
                Text(
                    "For South Asians, BMI 23+ is often treated as overweight and 25+ as obese (lower than the standard 25 / 30).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { measuring = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Update weight & measurements")
                }
            }
        }

        // ---------- Targets ----------
        item { SectionTitle("Daily targets") }
        item {
            SectionCard {
                TargetRow("Calories", "${fmtInt(t.kcal.toDouble())} kcal",
                    if (t.kcalCustom) "Custom · recommended ${fmtInt(b.recommendedKcal.toDouble())}" else "Recommended for you",
                    NutrientColors.Calories) { editing = EditTarget.CALORIES }
                TargetRow("Protein", "${t.protein} g",
                    if (t.proteinCustom) "Custom" else "1.6 g per kg body weight", NutrientColors.Protein) { editing = EditTarget.PROTEIN }
                TargetRow("Target weight", t.targetWeightKg?.let { "${fmt(it)} kg" } ?: "Not set", "Optional",
                    MaterialTheme.colorScheme.primary) { editing = EditTarget.WEIGHT }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatTile("${macros.carbs} g", "Carbs", valueColor = NutrientColors.Carbs)
                    StatTile("${macros.fat} g", "Fat", valueColor = NutrientColors.Fat)
                    StatTile("${macros.fibre}+ g", "Fibre", valueColor = NutrientColors.Fibre)
                    StatTile("≤${macros.sugarMax} g", "Sugar", valueColor = NutrientColors.Sugar)
                }
            }
        }

        // ---------- How it's calculated ----------
        item {
            var open by rememberSaveable { mutableStateOf(false) }
            SectionCard(onClick = { open = !open }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("How your calorie target is calculated", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text(if (open) "▲" else "▼", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (open) {
                    Spacer(Modifier.height(8.dp))
                    CalcLine("Resting energy (BMR)", "${fmtInt(b.bmr)} kcal")
                    CalcLine("× ${d.activity.label.lowercase()} (${d.activity.factor})", "${fmtInt(b.tdee)} kcal")
                    CalcLine(d.goal.label, (if (b.goalDelta > 0) "+" else "") + "${b.goalDelta} kcal")
                    CalcLine("Recommended", "${fmtInt(b.recommendedKcal.toDouble())} kcal")
                    Text(
                        "Mifflin-St Jeor equation. It's an estimate: if your weight trend after 2–3 weeks doesn't match your goal, adjust by 100–200 kcal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }

        // ---------- Details ----------
        item { SectionTitle("Your details") }
        item {
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatTile(d.sex.label, "Sex")
                    StatTile("${d.age}", "Age")
                    StatTile("${fmt(d.heightCm)} cm", "Height")
                    StatTile("${fmt(d.weightKg)} kg", "Weight")
                }
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                CalcLine("Activity", d.activity.label)
                CalcLine("Goal", d.goal.label)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onEditDetails, modifier = Modifier.fillMaxWidth()) { Text("Edit details") }
            }
        }

        // ---------- Foods & data ----------
        item { SectionTitle("Foods & data") }
        item {
            SectionCard {
                MenuRow("🍲  My foods & recipes", "Saved foods, recipes and corrected values", onMyFoods)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MenuRow("💾  Back up data", "Save every profile's data to a file") {
                    exportLauncher.launch("fittrack-backup-${LocalDate.now()}.json")
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MenuRow("📂  Restore from backup", "Replaces all data on this phone") {
                    importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }
            }
        }

        item {
            Text(
                "Food data: Indian Nutrient Databank (INDB 2024.11, Anuvaad Solutions) plus common foods with approximate USDA-based values. " +
                    "All data stays on this phone. FitTrack v0.3",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    when (editing) {
        EditTarget.CALORIES -> EditNumberDialog(
            title = "Daily calorie target", initial = t.kcal.toString(), suffix = "kcal", range = 800.0..6000.0,
            resetLabel = "Use recommended (${b.recommendedKcal})",
            onReset = { vm.resetCalorieTarget(); editing = null },
            onSave = { vm.setCalorieTarget(it.toInt()); editing = null },
            onDismiss = { editing = null },
        )
        EditTarget.PROTEIN -> EditNumberDialog(
            title = "Daily protein target", initial = t.protein.toString(), suffix = "g", range = 20.0..400.0,
            resetLabel = "Use recommended",
            onReset = { vm.resetProteinTarget(); editing = null },
            onSave = { vm.setProteinTarget(it.toInt()); editing = null },
            onDismiss = { editing = null },
        )
        EditTarget.WEIGHT -> EditNumberDialog(
            title = "Target weight", initial = t.targetWeightKg?.let { fmt(it) } ?: "", suffix = "kg", range = 25.0..300.0,
            resetLabel = "Clear",
            onReset = { vm.setTargetWeight(null); editing = null },
            onSave = { vm.setTargetWeight(it); editing = null },
            onDismiss = { editing = null },
        )
        null -> Unit
    }

    if (measuring) {
        val todayEntry = body.firstOrNull { it.date == today() }
        BodyEntryDialog(
            initial = todayEntry ?: BodyEntry(today(), weightKg = snapshot.weightKg),
            sex = d.sex,
            onSave = { vm.saveBodyEntry(it); measuring = false },
            onDismiss = { measuring = false },
        )
    }

    confirmRestore?.let { uri ->
        ConfirmDialog(
            title = "Restore backup?",
            text = "This replaces ALL profiles and data on this phone with the backup's contents. This can't be undone.",
            confirmLabel = "Restore",
            destructive = true,
            onConfirm = { vm.importBackup(uri); confirmRestore = null },
            onDismiss = { confirmRestore = null },
        )
    }
}

@Composable
private fun ProfileHeader(
    p: Profile,
    profiles: List<Profile>,
    onSwitch: (Long) -> Unit,
    onAdd: () -> Unit,
    onManage: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(scheme.primary, scheme.primary.copy(alpha = 0.75f))))
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(p.details.name, size = 60)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(p.details.name, style = MaterialTheme.typography.headlineSmall, color = scheme.onPrimary)
                Text(
                    "${p.details.age} yrs · ${fmt(p.details.heightCm)} cm · ${p.details.goal.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onPrimary.copy(alpha = 0.85f),
                )
            }
            TextButton(onClick = onManage) { Text("Manage", color = scheme.onPrimary) }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            profiles.filter { it.id != p.id }.take(4).forEach { other ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onSwitch(other.id) }) {
                    Avatar(other.details.name, size = 36)
                    Text(other.details.name.substringBefore(' ').take(8), style = MaterialTheme.typography.labelSmall,
                        color = scheme.onPrimary)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onAdd)) {
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.25f)).padding(6.dp),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Add, contentDescription = "Add new user", tint = scheme.onPrimary) }
                Text("Add user", style = MaterialTheme.typography.labelSmall, color = scheme.onPrimary)
            }
        }
    }
}

@Composable
private fun TargetRow(label: String, value: String, hint: String, color: Color, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(40.dp).clip(RoundedCornerShape(50)).background(color))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit $label") }
    }
}

@Composable
private fun MenuRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

// =========================================================================================
// Edit details & manage profiles
// =========================================================================================

@Composable
fun EditProfileScreen(vm: AppViewModel, onBack: () -> Unit) {
    val profile by vm.profile.collectAsState()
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
        val p = profile
        if (p == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            ProfileForm(
                initial = p.details,
                submitLabel = "Save changes",
                modifier = Modifier.padding(padding),
                onSubmit = { details, _ -> vm.updateDetails(details); onBack() },
            )
        }
    }
}

@Composable
fun ManageProfilesScreen(vm: AppViewModel, onBack: () -> Unit, onAdd: () -> Unit, onEdit: () -> Unit) {
    val profiles by vm.profiles.collectAsState()
    val active by vm.profile.collectAsState()
    var confirmDelete by remember { mutableStateOf<Profile?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profiles") },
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    "Each profile has its own details, targets, food log, weight and body fat history. Saved foods and recipes are shared.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(profiles, key = { it.id }) { p ->
                val isActive = p.id == active?.id
                SectionCard(onClick = { if (!isActive) vm.switchProfile(p.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(p.details.name, size = 44)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.details.name + if (isActive) "  ✓" else "", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${fmt(p.details.weightKg)} kg · ${fmtInt(p.targets.kcal.toDouble())} kcal/day · ${p.details.goal.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(if (isActive) "Active" else "Tap to switch", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary)
                        }
                        if (isActive) {
                            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit ${p.details.name}") }
                        }
                        IconButton(onClick = { confirmDelete = p }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete ${p.details.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text("  Add new user")
                }
            }
        }
    }

    confirmDelete?.let { p ->
        ConfirmDialog(
            title = "Delete ${p.details.name}?",
            text = "This permanently deletes ${p.details.name}'s details, food log, weight and body fat history. Saved foods and recipes stay. " +
                "Tip: back up first from Profile → Back up data.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = { vm.deleteProfile(p.id); confirmDelete = null },
            onDismiss = { confirmDelete = null },
        )
    }
}
