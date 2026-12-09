package com.nivitus.fittrack.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nivitus.fittrack.data.food.AssetFoodDataSource
import com.nivitus.fittrack.data.food.FoodDataSource
import com.nivitus.fittrack.data.model.FoodItem
import com.nivitus.fittrack.data.model.LogEntry
import com.nivitus.fittrack.data.model.MacroTargets
import com.nivitus.fittrack.data.model.MealType
import com.nivitus.fittrack.data.model.Nutrients
import com.nivitus.fittrack.data.model.Serving
import com.nivitus.fittrack.data.model.Targets
import com.nivitus.fittrack.data.model.UserProfile
import com.nivitus.fittrack.data.model.WeightEntry
import com.nivitus.fittrack.data.repo.FitRepository
import com.nivitus.fittrack.data.repo.PrefsFitRepository
import com.nivitus.fittrack.domain.CalorieCalculator
import kotlinx.coroutines.launch
import java.time.LocalDate

fun today(): String = LocalDate.now().toString()

/**
 * Single source of truth for the UI. Screens read Compose state from here and call
 * functions to change it; every change is persisted through the repository immediately.
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo: FitRepository = PrefsFitRepository(app)
    private val assetFoods = AssetFoodDataSource(app, "foods.json")
    private val foods: FoodDataSource = assetFoods // later: CompositeFoodDataSource(listOf(assetFoods, remote))

    var profile by mutableStateOf(repo.loadProfile())
        private set
    var targets by mutableStateOf(repo.loadTargets())
        private set

    val log = mutableStateListOf<LogEntry>().apply { addAll(repo.loadLog()) }
    val weights = mutableStateListOf<WeightEntry>().apply { addAll(repo.loadWeights()) }
    private val recentFoodIds = mutableStateListOf<String>().apply { addAll(repo.loadRecentFoodIds()) }

    init {
        viewModelScope.launch { assetFoods.warmUp() }
    }

    // ---------- Derived values ----------

    val macroTargets: MacroTargets?
        get() = targets?.let { CalorieCalculator.macros(it.kcal, it.protein) }

    fun breakdown(): CalorieCalculator.Breakdown? = profile?.let { CalorieCalculator.breakdown(it) }

    fun entriesFor(date: String): List<LogEntry> = log.filter { it.date == date }

    fun totalsFor(date: String): Nutrients =
        entriesFor(date).fold(Nutrients.ZERO) { acc, e -> acc + e.nutrients }

    // ---------- Onboarding & profile ----------

    fun completeOnboarding(p: UserProfile, chosenKcal: Int) {
        val recommended = CalorieCalculator.breakdown(p).recommendedKcal
        val t = Targets(
            kcal = chosenKcal,
            protein = CalorieCalculator.proteinTarget(p.weightKg, chosenKcal),
            kcalCustom = chosenKcal != recommended,
            proteinCustom = false,
            targetWeightKg = targets?.targetWeightKg ?: repo.legacyTargetWeight(),
        )
        saveProfile(p)
        saveTargets(t)
        if (weights.none { it.date == today() }) upsertWeight(p.weightKg)
    }

    fun updateProfile(p: UserProfile) {
        val weightChanged = profile?.weightKg != p.weightKg
        saveProfile(p)
        if (weightChanged) upsertWeight(p.weightKg)
        recomputeTargets()
    }

    // ---------- Targets ----------

    fun setCalorieTarget(kcal: Int) {
        val t = targets ?: return
        val rec = profile?.let { CalorieCalculator.breakdown(it).recommendedKcal }
        val protein = if (t.proteinCustom) t.protein
        else CalorieCalculator.proteinTarget(profile?.weightKg ?: 70.0, kcal)
        saveTargets(t.copy(kcal = kcal, protein = protein, kcalCustom = kcal != rec))
    }

    fun resetCalorieTarget() {
        targets?.let { saveTargets(it.copy(kcalCustom = false)) }
        recomputeTargets()
    }

    fun setProteinTarget(grams: Int) {
        targets?.let { saveTargets(it.copy(protein = grams, proteinCustom = true)) }
    }

    fun resetProteinTarget() {
        targets?.let { saveTargets(it.copy(proteinCustom = false)) }
        recomputeTargets()
    }

    fun setTargetWeight(kg: Double?) {
        targets?.let { saveTargets(it.copy(targetWeightKg = kg)) }
    }

    /** Re-derive any target the user has not customised. */
    private fun recomputeTargets() {
        val p = profile ?: return
        val t = targets ?: return
        val kcal = if (t.kcalCustom) t.kcal else CalorieCalculator.breakdown(p).recommendedKcal
        val protein = if (t.proteinCustom) t.protein else CalorieCalculator.proteinTarget(p.weightKg, kcal)
        saveTargets(t.copy(kcal = kcal, protein = protein))
    }

    // ---------- Food search ----------

    suspend fun search(query: String): List<FoodItem> = foods.search(query, 60)

    suspend fun food(id: String): FoodItem? = foods.getById(id)

    suspend fun recentFoods(): List<FoodItem> = recentFoodIds.toList().mapNotNull { foods.getById(it) }

    // ---------- Food log ----------

    /** [serving] null means [quantity] is in grams. */
    fun addFood(food: FoodItem, meal: MealType, quantity: Double, serving: Serving?) {
        val grams = serving?.let { quantity * it.grams } ?: quantity
        val entry = LogEntry(
            id = System.currentTimeMillis(),
            date = today(),
            meal = meal,
            foodId = food.id,
            name = food.name,
            source = food.source,
            quantity = quantity,
            unitLabel = serving?.label ?: "g",
            grams = grams,
            nutrients = food.nutrientsFor(grams),
        )
        log.add(entry)
        repo.saveLog(log.toList())

        val recent = (listOf(food.id) + recentFoodIds.filter { it != food.id }).take(MAX_RECENT)
        recentFoodIds.clear()
        recentFoodIds.addAll(recent)
        repo.saveRecentFoodIds(recent)
    }

    fun addCustomFood(name: String, meal: MealType, nutrients: Nutrients) {
        log.add(
            LogEntry(
                id = System.currentTimeMillis(),
                date = today(),
                meal = meal,
                foodId = null,
                name = name.trim(),
                source = "Custom",
                quantity = 1.0,
                unitLabel = "serving",
                grams = 0.0,
                nutrients = nutrients,
            )
        )
        repo.saveLog(log.toList())
    }

    fun deleteEntry(id: Long) {
        val keep = log.filter { it.id != id }
        log.clear()
        log.addAll(keep)
        repo.saveLog(keep)
    }

    // ---------- Weight ----------

    /** Logs today's weight and keeps the profile (and so the calorie estimate) up to date. */
    fun logWeight(kg: Double) {
        upsertWeight(kg)
        profile?.let { saveProfile(it.copy(weightKg = kg)) }
        recomputeTargets()
    }

    fun deleteWeight(date: String) {
        val keep = weights.filter { it.date != date }
        weights.clear()
        weights.addAll(keep)
        repo.saveWeights(keep)
    }

    private fun upsertWeight(kg: Double) {
        val d = today()
        val updated = (weights.filter { it.date != d } + WeightEntry(d, kg)).sortedBy { it.date }
        weights.clear()
        weights.addAll(updated)
        repo.saveWeights(updated)
    }

    private fun saveProfile(p: UserProfile) {
        profile = p
        repo.saveProfile(p)
    }

    private fun saveTargets(t: Targets) {
        targets = t
        repo.saveTargets(t)
    }

    private companion object {
        const val MAX_RECENT = 20
    }
}
