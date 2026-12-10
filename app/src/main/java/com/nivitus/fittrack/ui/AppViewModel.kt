package com.nivitus.fittrack.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nivitus.fittrack.data.backup.BackupManager
import com.nivitus.fittrack.data.db.AppDatabase
import com.nivitus.fittrack.data.food.AssetFoodDataSource
import com.nivitus.fittrack.data.food.InMemoryFoodDataSource
import com.nivitus.fittrack.data.food.UserFoods
import com.nivitus.fittrack.data.food.UserFoods.toFoodItem
import com.nivitus.fittrack.data.food.UserFoods.withOverride
import com.nivitus.fittrack.data.model.BodyEntry
import com.nivitus.fittrack.data.model.CustomFood
import com.nivitus.fittrack.data.model.FoodItem
import com.nivitus.fittrack.data.model.FoodKind
import com.nivitus.fittrack.data.model.FoodUsage
import com.nivitus.fittrack.data.model.LogEntry
import com.nivitus.fittrack.data.model.MacroTargets
import com.nivitus.fittrack.data.model.MealType
import com.nivitus.fittrack.data.model.Nutrients
import com.nivitus.fittrack.data.model.Preparation
import com.nivitus.fittrack.data.model.Profile
import com.nivitus.fittrack.data.model.Recipe
import com.nivitus.fittrack.data.model.Serving
import com.nivitus.fittrack.data.model.Targets
import com.nivitus.fittrack.data.model.UserProfile
import com.nivitus.fittrack.data.repo.AppSettings
import com.nivitus.fittrack.data.repo.FitRepository
import com.nivitus.fittrack.data.repo.LegacyPrefsReader
import com.nivitus.fittrack.domain.CalorieCalculator
import com.nivitus.fittrack.domain.Cooking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

fun today(): String = LocalDate.now().toString()

fun entriesFor(log: List<LogEntry>, date: String): List<LogEntry> = log.filter { it.date == date }

fun totalsFor(log: List<LogEntry>, date: String): Nutrients =
    entriesFor(log, date).fold(Nutrients.ZERO) { acc, e -> acc + e.nutrients }

fun macroTargets(t: Targets): MacroTargets = CalorieCalculator.macros(t.kcal, t.protein)

/**
 * Single source of truth for the UI. Everything per-user is read for the ACTIVE profile only:
 * switching profile switches every stream (log, body, favourites, usage) at once.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)
    private val repo = FitRepository(db)
    private val settings = AppSettings(app)
    private val legacy = LegacyPrefsReader(app)
    private val backup = BackupManager(db)
    private val assetFoods = AssetFoodDataSource(app, "foods.json")

    /** Decided once at launch: does this phone have a user yet (including v0.2 data to import)? */
    val startWithOnboarding: Boolean = settings.activeProfileId == null && legacy.loadProfile() == null

    private val activeId = MutableStateFlow(settings.activeProfileId)
    private val importDone = MutableStateFlow(false)
    private val loadedProfiles: StateFlow<List<Profile>?> =
        repo.observeProfiles().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val profiles: StateFlow<List<Profile>> =
        loadedProfiles.map { it ?: emptyList() }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val profile: StateFlow<Profile?> = combine(loadedProfiles, activeId) { list, id -> list?.firstOrNull { it.id == id } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** True when every profile has been deleted (or none exists): the UI shows onboarding. */
    val needsOnboarding: StateFlow<Boolean> = combine(loadedProfiles, importDone, activeId) { list, done, id ->
        // id == null guards against the brief moment after creating a profile, before the list re-emits.
        done && id == null && list != null && list.isEmpty()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val log: StateFlow<List<LogEntry>> = activeId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repo.observeLog(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val body: StateFlow<List<BodyEntry>> = activeId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repo.observeBody(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favoriteIds: StateFlow<List<String>> = activeId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repo.observeFavorites(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val usage: StateFlow<List<FoodUsage>> = activeId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repo.observeUsage(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val customFoods: StateFlow<List<CustomFood>> =
        repo.observeCustomFoods().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recipes: StateFlow<List<Recipe>> =
        repo.observeRecipes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    /** One-off messages shown as snackbars. */
    val messages: SharedFlow<String> = _messages

    init {
        viewModelScope.launch { assetFoods.warmUp() }
        viewModelScope.launch { importLegacyIfNeeded() }
        // Keep the active profile valid (e.g. after a delete or a restore).
        viewModelScope.launch {
            loadedProfiles.collect { list ->
                if (list != null && list.isNotEmpty() && list.none { it.id == activeId.value }) setActive(list.first().id)
            }
        }
    }

    private fun say(msg: String) {
        _messages.tryEmit(msg)
    }

    // =====================================================================================
    // Profiles
    // =====================================================================================

    private fun setActive(id: Long?) {
        settings.activeProfileId = id
        activeId.value = id
    }

    fun switchProfile(id: Long) {
        setActive(id)
        profiles.value.firstOrNull { it.id == id }?.let { say("Switched to ${it.details.name}") }
    }

    /** Creates a profile from onboarding and makes it active. Copies v0.1/v0.2 data into the first profile. */
    fun completeOnboarding(details: UserProfile, chosenKcal: Int, waistCm: Double?) {
        viewModelScope.launch {
            val first = repo.allProfiles().isEmpty()
            val recommended = CalorieCalculator.breakdown(details).recommendedKcal
            val targets = Targets(
                kcal = chosenKcal,
                protein = CalorieCalculator.proteinTarget(details.weightKg, chosenKcal),
                kcalCustom = chosenKcal != recommended,
                targetWeightKg = if (first) legacy.legacyTargetWeight() else null,
            )
            val id = repo.createProfile(details, targets)
            if (first && legacy.hasPendingData()) copyLegacyData(id)
            val existing = repo.bodyEntry(id, today())
            repo.saveBodyEntry(id, (existing ?: BodyEntry(today())).copy(weightKg = details.weightKg, waistCm = waistCm ?: existing?.waistCm))
            setActive(id)
        }
    }

    fun updateDetails(details: UserProfile) {
        val p = profile.value ?: return
        viewModelScope.launch {
            repo.updateProfile(recompute(p.copy(details = details)))
            if (p.details.weightKg != details.weightKg) {
                val existing = repo.bodyEntry(p.id, today())
                repo.saveBodyEntry(p.id, (existing ?: BodyEntry(today())).copy(weightKg = details.weightKg))
            }
        }
    }

    fun deleteProfile(id: Long) {
        viewModelScope.launch {
            val name = profiles.value.firstOrNull { it.id == id }?.details?.name
            repo.deleteProfile(id)
            if (activeId.value == id) setActive(repo.allProfiles().firstOrNull()?.id)
            name?.let { say("Deleted $it") }
        }
    }

    private fun updateActive(transform: (Profile) -> Profile) {
        val p = profile.value ?: return
        viewModelScope.launch { repo.updateProfile(transform(p)) }
    }

    /** Re-derive any target the user has not customised. */
    private fun recompute(p: Profile): Profile {
        val kcal = if (p.targets.kcalCustom) p.targets.kcal else CalorieCalculator.breakdown(p.details).recommendedKcal
        val protein = if (p.targets.proteinCustom) p.targets.protein else CalorieCalculator.proteinTarget(p.details.weightKg, kcal)
        return p.copy(targets = p.targets.copy(kcal = kcal, protein = protein))
    }

    fun setCalorieTarget(kcal: Int) = updateActive { p ->
        val rec = CalorieCalculator.breakdown(p.details).recommendedKcal
        val protein = if (p.targets.proteinCustom) p.targets.protein else CalorieCalculator.proteinTarget(p.details.weightKg, kcal)
        p.copy(targets = p.targets.copy(kcal = kcal, protein = protein, kcalCustom = kcal != rec))
    }

    fun resetCalorieTarget() = updateActive { recompute(it.copy(targets = it.targets.copy(kcalCustom = false))) }

    fun setProteinTarget(grams: Int) = updateActive { it.copy(targets = it.targets.copy(protein = grams, proteinCustom = true)) }

    fun resetProteinTarget() = updateActive { recompute(it.copy(targets = it.targets.copy(proteinCustom = false))) }

    fun setTargetWeight(kg: Double?) = updateActive { it.copy(targets = it.targets.copy(targetWeightKg = kg)) }

    // =====================================================================================
    // Body: weight, measurements, body fat
    // =====================================================================================

    suspend fun bodyEntryFor(date: String): BodyEntry? = profile.value?.let { repo.bodyEntry(it.id, date) }

    /** Saves a day's body record. If it's the newest weight, the profile (and calorie estimate) follows it. */
    fun saveBodyEntry(entry: BodyEntry) {
        val p = profile.value ?: return
        viewModelScope.launch {
            repo.saveBodyEntry(p.id, entry)
            val kg = entry.weightKg
            val newestOther = body.value.filter { it.weightKg != null && it.date != entry.date }.maxOfOrNull { it.date }
            if (kg != null && (newestOther == null || entry.date >= newestOther) && kg != p.details.weightKg) {
                repo.updateProfile(recompute(p.copy(details = p.details.copy(weightKg = kg))))
            }
            say("Saved")
        }
    }

    fun deleteBodyEntry(date: String) {
        val p = profile.value ?: return
        viewModelScope.launch { repo.deleteBodyEntry(p.id, date) }
    }

    // =====================================================================================
    // Food search
    // =====================================================================================

    private fun overrides(): Map<String, CustomFood> =
        customFoods.value.mapNotNull { c -> c.overridesId?.let { it to c } }.toMap()

    private fun userFoodItems(): List<FoodItem> =
        customFoods.value.filter { it.overridesId == null }.map { it.toFoodItem() } + recipes.value.map { it.toFoodItem() }

    /** User foods first, then the database (with the user's edits applied). */
    suspend fun search(query: String): List<FoodItem> {
        val ov = overrides()
        val mine = InMemoryFoodDataSource(userFoodItems()).searchSync(query, 30)
        val database = assetFoods.search(query, 80).map { f -> ov[f.id]?.let { f.withOverride(it) } ?: f }
        return (mine + database).distinctBy { it.id }.take(60)
    }

    suspend fun food(id: String): FoodItem? = when {
        id.startsWith("custom:") -> customFoods.value.firstOrNull { UserFoods.customId(it.id) == id }?.toFoodItem()
        id.startsWith("recipe:") -> recipes.value.firstOrNull { UserFoods.recipeId(it.id) == id }?.toFoodItem()
        else -> assetFoods.getById(id)?.let { f -> overrides()[f.id]?.let { f.withOverride(it) } ?: f }
    }

    suspend fun foods(ids: List<String>): List<FoodItem> = ids.mapNotNull { food(it) }

    fun usageFor(foodId: String): FoodUsage? = usage.value.firstOrNull { it.foodId == foodId }

    // =====================================================================================
    // Logging
    // =====================================================================================

    /**
     * Logs a food. [serving] null means [quantity] is in grams. Serving weights are raw weights,
     * so "weighed cooked" only applies to grams.
     */
    fun addFood(food: FoodItem, meal: MealType, quantity: Double, serving: Serving?, prep: Preparation?, weighedCooked: Boolean) {
        val p = profile.value ?: return
        val weighed = serving?.let { quantity * it.grams } ?: quantity
        val cooked = serving == null && weighedCooked && Cooking.changesWeight(prep)
        val entry = LogEntry(
            id = 0,
            date = today(),
            meal = meal,
            foodId = food.id,
            name = food.name,
            source = food.source,
            quantity = quantity,
            unitLabel = serving?.label ?: "g",
            grams = if (food.gramsKnown) weighed else 0.0,
            nutrients = Cooking.nutrients(food, weighed, prep, cooked),
            prepLabel = prep?.label,
            weighedCooked = cooked,
        )
        viewModelScope.launch {
            repo.addLogEntry(p.id, entry)
            repo.recordUsage(p.id, food.id, quantity, serving?.label ?: "g", prep?.label, cooked)
        }
    }

    /** Custom food from the quick dialog. If [save], it's kept in My foods for next time. */
    fun addCustomFood(name: String, meal: MealType, perServing: Nutrients, servingLabel: String, servingGrams: Double?, save: Boolean) {
        val p = profile.value ?: return
        viewModelScope.launch {
            if (save) {
                val id = repo.saveCustomFood(CustomFood(0, name.trim(), servingLabel.ifBlank { "serving" }, servingGrams, perServing))
                val food = CustomFood(id, name.trim(), servingLabel.ifBlank { "serving" }, servingGrams, perServing).toFoodItem()
                val serving = food.servings.first()
                repo.addLogEntry(p.id, LogEntry(0, today(), meal, food.id, food.name, food.source, 1.0, serving.label,
                    if (food.gramsKnown) serving.grams else 0.0, perServing))
                repo.recordUsage(p.id, food.id, 1.0, serving.label, null, false)
                say("Saved to My foods")
            } else {
                repo.addLogEntry(p.id, LogEntry(0, today(), meal, null, name.trim(), "Custom", 1.0, servingLabel.ifBlank { "serving" },
                    servingGrams ?: 0.0, perServing))
            }
        }
    }

    fun deleteEntry(id: Long) {
        viewModelScope.launch { repo.deleteLogEntry(id) }
    }

    /** Copies a meal from another day (e.g. yesterday's breakfast) to today. */
    fun repeatMeal(fromDate: String, meal: MealType) {
        val p = profile.value ?: return
        val source = log.value.filter { it.date == fromDate && it.meal == meal }
        if (source.isEmpty()) return
        viewModelScope.launch {
            repo.addLogEntries(p.id, source.map { it.copy(id = 0, date = today()) })
            say("Added ${source.size} item${if (source.size > 1) "s" else ""} to ${meal.label}")
        }
    }

    // =====================================================================================
    // Favourites, custom foods, edited values, recipes
    // =====================================================================================

    fun toggleFavorite(foodId: String) {
        val p = profile.value ?: return
        val fav = foodId in favoriteIds.value
        viewModelScope.launch { repo.setFavorite(p.id, foodId, !fav) }
    }

    /** Saves corrected values (per 100 g, or per serving for foods without a weight). */
    fun editFoodValues(food: FoodItem, per100g: Nutrients) {
        viewModelScope.launch {
            when (food.kind) {
                FoodKind.CUSTOM -> {
                    val c = customFoods.value.firstOrNull { UserFoods.customId(it.id) == food.id } ?: return@launch
                    val g = c.servingGrams ?: 100.0
                    repo.saveCustomFood(c.copy(perServing = per100g * (g / 100.0)))
                }
                FoodKind.DATABASE, FoodKind.EDITED -> {
                    val existing = repo.overrideFor(food.id)
                    repo.saveCustomFood(CustomFood(existing?.id ?: 0, food.name, "100 g", 100.0, per100g, overridesId = food.id))
                }
                FoodKind.RECIPE -> return@launch
            }
            say("Values updated")
        }
    }

    fun resetFoodValues(foodId: String) {
        viewModelScope.launch {
            repo.overrideFor(foodId)?.let { repo.deleteCustomFood(it.id) }
            say("Original values restored")
        }
    }

    fun deleteCustomFood(id: Long) {
        viewModelScope.launch { repo.deleteCustomFood(id) }
    }

    suspend fun saveRecipe(recipe: Recipe): Long = repo.saveRecipe(recipe).also { say("Recipe saved") }

    fun deleteRecipe(id: Long) {
        viewModelScope.launch { repo.deleteRecipe(id) }
    }

    // =====================================================================================
    // Backup
    // =====================================================================================

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = backup.export()
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                        ?: error("Couldn't open the file")
                }
                say("Backup saved")
            } catch (e: Exception) {
                Log.e(TAG, "Export failed", e)
                say("Backup failed: ${e.message}")
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                        ?: error("Couldn't open the file")
                }
                val data = backup.restore(json)
                setActive(data.profiles.firstOrNull()?.id)
                say("Restored ${data.profiles.size} profile${if (data.profiles.size == 1) "" else "s"}")
            } catch (e: Exception) {
                Log.e(TAG, "Import failed", e)
                say(e.message ?: "Restore failed")
            }
        }
    }

    // =====================================================================================
    // v0.1 / v0.2 data import (runs once)
    // =====================================================================================

    private suspend fun importLegacyIfNeeded() {
        try {
            if (legacy.hasPendingData() && repo.allProfiles().isEmpty()) {
                val details = legacy.loadProfile()
                if (details != null) {
                    val t = legacy.loadTargets() ?: Targets(
                        kcal = CalorieCalculator.breakdown(details).recommendedKcal,
                        protein = CalorieCalculator.proteinTarget(details.weightKg, CalorieCalculator.breakdown(details).recommendedKcal),
                    )
                    val id = repo.createProfile(details, t.copy(targetWeightKg = t.targetWeightKg ?: legacy.legacyTargetWeight()))
                    copyLegacyData(id)
                    setActive(id)
                }
                // No v0.2 profile (v0.1 user): data is attached when onboarding creates the first profile.
            }
        } catch (e: Exception) {
            Log.e(TAG, "Importing old data failed", e)
        } finally {
            importDone.value = true
        }
    }

    private suspend fun copyLegacyData(profileId: Long) {
        repo.addLogEntries(profileId, legacy.loadLog())
        legacy.loadWeights().forEach { repo.saveBodyEntry(profileId, it) }
        legacy.markImported()
        Log.i(TAG, "Imported v0.1/v0.2 data into profile $profileId")
    }

    private companion object {
        const val TAG = "AppViewModel"
    }
}
