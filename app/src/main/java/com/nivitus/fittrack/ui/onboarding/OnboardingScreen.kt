@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

package com.nivitus.fittrack.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nivitus.fittrack.data.model.ActivityLevel
import com.nivitus.fittrack.data.model.Goal
import com.nivitus.fittrack.data.model.Sex
import com.nivitus.fittrack.data.model.UserProfile
import com.nivitus.fittrack.domain.CalorieCalculator
import com.nivitus.fittrack.ui.components.ChoiceRow
import com.nivitus.fittrack.ui.components.NumberField
import com.nivitus.fittrack.ui.components.OptionCard
import com.nivitus.fittrack.ui.components.SectionCard
import com.nivitus.fittrack.ui.components.SectionTitle
import com.nivitus.fittrack.ui.components.digitsInput
import com.nivitus.fittrack.ui.components.fmt
import com.nivitus.fittrack.ui.components.fmtInt
import com.nivitus.fittrack.ui.theme.NutrientColors
import kotlinx.coroutines.launch

private enum class Stage { INTRO, DETAILS, RESULT }

private data class IntroPage(val emoji: String, val title: String, val body: String)

private val introPages = listOf(
    IntroPage("🥗", "Welcome to FitTrack",
        "Your personal food and nutrition tracker, built for Indian meals and gym goals."),
    IntroPage("🔍", "Just add what you eat",
        "Search 1,000+ Indian dishes and everyday foods. Calories, protein, carbs, fat, fibre and sugar are worked out for you."),
    IntroPage("📊", "Watch your progress",
        "Get a daily calorie target made for your body, and see at a glance how today's eating compares."),
)

/**
 * First-run onboarding, also used for "Add new user" ([addingUser] skips the intro and can be cancelled).
 */
@Composable
fun OnboardingScreen(
    onFinish: (UserProfile, Int, Double?) -> Unit,
    addingUser: Boolean = false,
    onCancel: (() -> Unit)? = null,
) {
    var stage by rememberSaveable { mutableStateOf(if (addingUser) Stage.DETAILS else Stage.INTRO) }
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var waist by rememberSaveable { mutableStateOf<Double?>(null) }

    BackHandler(enabled = stage != Stage.INTRO) {
        when {
            stage == Stage.RESULT -> stage = Stage.DETAILS
            addingUser -> onCancel?.invoke()
            else -> stage = Stage.INTRO
        }
    }

    AnimatedContent(targetState = stage, label = "onboarding") { s ->
        when (s) {
            Stage.INTRO -> IntroStage(onDone = { stage = Stage.DETAILS })
            Stage.DETAILS -> Column(Modifier.fillMaxSize()) {
                StageHeader(
                    if (addingUser) "New user" else "About you",
                    if (addingUser) "Each user gets their own targets, food log and progress."
                    else "We use this to estimate how much energy your body needs each day.",
                )
                ProfileForm(
                    initial = profile,
                    submitLabel = "Calculate target",
                    modifier = Modifier.weight(1f),
                    askWaist = true,
                    initialWaist = waist,
                    onSubmit = { p, w -> profile = p; waist = w; stage = Stage.RESULT },
                )
            }
            Stage.RESULT -> {
                val p = profile
                if (p == null) {
                    // Profile is lost after process death; go back and ask again.
                    LaunchedEffect(Unit) { stage = Stage.DETAILS }
                } else {
                    ResultStage(
                        p,
                        startLabel = if (addingUser) "Create profile" else "Start tracking",
                        onBack = { stage = Stage.DETAILS },
                        onStart = { kcal -> onFinish(p, kcal, waist) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StageHeader(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 8.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------- Stage 1: intro ----------

@Composable
private fun IntroStage(onDone: () -> Unit) {
    val pager = rememberPagerState(pageCount = { introPages.size })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == introPages.lastIndex

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (!last) TextButton(onClick = onDone) { Text("Skip") } else Spacer(Modifier.height(48.dp))
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            val item = introPages[page]
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier.size(160.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Text(item.emoji, fontSize = 72.sp) }
                Spacer(Modifier.height(40.dp))
                Text(item.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(
                    item.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalArrangement = Arrangement.Center) {
            repeat(introPages.size) { i ->
                val active = i == pager.currentPage
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .height(8.dp)
                        .width(if (active) 24.dp else 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }
        Button(
            onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text(if (last) "Get started" else "Next") }
    }
}

// ---------- Stage 2: profile form (reused by Profile > Edit) ----------

@Composable
fun ProfileForm(
    initial: UserProfile?,
    submitLabel: String,
    modifier: Modifier = Modifier,
    askWaist: Boolean = false,
    initialWaist: Double? = null,
    onSubmit: (UserProfile, Double?) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var sex by rememberSaveable { mutableStateOf(initial?.sex) }
    var age by rememberSaveable { mutableStateOf(initial?.age?.toString() ?: "") }
    var height by rememberSaveable { mutableStateOf(initial?.heightCm?.let { fmt(it) } ?: "") }
    var weight by rememberSaveable { mutableStateOf(initial?.weightKg?.let { fmt(it) } ?: "") }
    var activity by rememberSaveable { mutableStateOf(initial?.activity) }
    var goal by rememberSaveable { mutableStateOf(initial?.goal) }
    var waist by rememberSaveable { mutableStateOf(initialWaist?.let { fmt(it) } ?: "") }
    var showErrors by remember { mutableStateOf(false) }

    val ageVal = age.toIntOrNull()
    val heightVal = height.toDoubleOrNull()
    val weightVal = weight.toDoubleOrNull()
    val ageOk = ageVal != null && ageVal in 13..100
    val heightOk = heightVal != null && heightVal in 100.0..250.0
    val weightOk = weightVal != null && weightVal in 25.0..300.0
    val waistVal = waist.toDoubleOrNull()
    val waistOk = waist.isBlank() || (waistVal != null && waistVal in 40.0..200.0)
    val valid = waistOk && name.isNotBlank() && sex != null && ageOk && heightOk && weightOk && activity != null && goal != null

    Column(modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(30) },
                label = { Text("Your name") },
                singleLine = true,
                isError = showErrors && name.isBlank(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Sex (used in the calorie formula)", style = MaterialTheme.typography.labelLarge,
                color = if (showErrors && sex == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            ChoiceRow(Sex.entries, sex, { it.label }) { sex = it }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(age, { age = digitsInput(it).take(3) }, "Age", Modifier.weight(1f),
                    suffix = "yrs", decimal = false, isError = showErrors && !ageOk)
                NumberField(height, { height = it.take(5) }, "Height", Modifier.weight(1f),
                    suffix = "cm", isError = showErrors && !heightOk)
            }
            NumberField(weight, { weight = it.take(5) }, "Current weight", suffix = "kg",
                isError = showErrors && !weightOk)
            if (askWaist) {
                NumberField(waist, { waist = it.take(5) }, "Waist (optional)", suffix = "cm",
                    isError = !waistOk,
                    supportingText = "For a better body fat estimate. Measure at belly-button level, relaxed.")
            }

            SectionTitle("Activity level")
            ActivityLevel.entries.forEach { a ->
                OptionCard(a.label, a.description, activity == a, { activity = a })
            }
            if (showErrors && activity == null) ErrorText("Choose your activity level")

            SectionTitle("Your goal")
            Goal.entries.forEach { g ->
                OptionCard(g.label, g.description, goal == g, { goal = g })
            }
            if (showErrors && goal == null) ErrorText("Choose a goal")
            if (ageVal != null && ageVal < 18) {
                Text(
                    "Under 18: we won't set a calorie deficit. Please talk to a doctor or dietitian before trying to lose weight.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        Button(
            onClick = {
                if (valid) {
                    onSubmit(UserProfile(name.trim(), sex!!, ageVal!!, heightVal!!, weightVal!!, activity!!, goal!!),
                        if (askWaist) waistVal else null)
                } else {
                    showErrors = true
                }
            },
            modifier = Modifier.fillMaxWidth().padding(24.dp).height(56.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text(submitLabel) }
    }
}

@Composable
private fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

// ---------- Stage 3: calorie result ----------

@Composable
private fun ResultStage(profile: UserProfile, startLabel: String, onBack: () -> Unit, onStart: (Int) -> Unit) {
    val b = remember(profile) { CalorieCalculator.breakdown(profile) }
    var kcalText by rememberSaveable { mutableStateOf(b.recommendedKcal.toString()) }
    val kcal = kcalText.toIntOrNull()
    val kcalOk = kcal != null && kcal in 800..6000
    val protein = CalorieCalculator.proteinTarget(profile.weightKg, kcal ?: b.recommendedKcal)
    val macros = CalorieCalculator.macros(kcal ?: b.recommendedKcal, protein)

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Text("Hi ${profile.name.substringBefore(' ')} 👋", style = MaterialTheme.typography.headlineMedium)
            Text("Here's your estimated daily calorie target:",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

            SectionCard {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fmtInt(b.recommendedKcal.toDouble()), fontSize = 56.sp,
                        style = MaterialTheme.typography.displaySmall, color = NutrientColors.Calories)
                    Text("kcal per day (recommended)", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(16.dp))
                CalcLine("Resting energy (BMR)", "${fmtInt(b.bmr)} kcal")
                CalcLine("× ${profile.activity.label.lowercase()} (${profile.activity.factor})", "${fmtInt(b.tdee)} kcal")
                CalcLine(profile.goal.label, (if (b.goalDelta > 0) "+" else "") + "${b.goalDelta} kcal")
                if (b.hitSafetyFloor) Note("Raised to a safe minimum. Eating less than this isn't recommended without medical supervision.")
                if (b.deficitSkippedForAge) Note("No deficit applied because you're under 18.")
            }

            SectionCard {
                Text("Want a different target?", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                NumberField(kcalText, { kcalText = it.take(4) }, "Daily calorie target", suffix = "kcal",
                    decimal = false, isError = !kcalOk,
                    supportingText = if (!kcalOk) "Enter a value between 800 and 6000" else "You can change this any time in Profile")
                if (kcal != b.recommendedKcal) {
                    TextButton(onClick = { kcalText = b.recommendedKcal.toString() }) { Text("Use recommended") }
                }
            }

            SectionCard {
                Text("Daily nutrition goals", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                CalcLine("Protein", "$protein g")
                CalcLine("Carbohydrates", "${macros.carbs} g")
                CalcLine("Fat", "${macros.fat} g")
                CalcLine("Fibre (at least)", "${macros.fibre} g")
                CalcLine("Sugar (at most)", "${macros.sugarMax} g")
            }
            Text(
                "These are estimates from the Mifflin-St Jeor equation, not medical advice. Check your weight trend after 2–3 weeks and adjust.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
        }
        Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onBack, modifier = Modifier.height(56.dp)) { Text("Back") }
            Button(
                onClick = { if (kcalOk) onStart(kcal!!) },
                enabled = kcalOk,
                modifier = Modifier.weight(1f).height(56.dp),
                shape = MaterialTheme.shapes.medium,
            ) { Text(startLabel) }
        }
    }
}

@Composable
fun CalcLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(top = 8.dp))
}
