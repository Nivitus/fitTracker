package com.nivitus.fittrack.data.repo

import androidx.room.withTransaction
import com.nivitus.fittrack.data.db.AppDatabase
import com.nivitus.fittrack.data.db.BodyEntryEntity
import com.nivitus.fittrack.data.db.CustomFoodEntity
import com.nivitus.fittrack.data.db.FavoriteEntity
import com.nivitus.fittrack.data.db.FoodUsageEntity
import com.nivitus.fittrack.data.db.LogEntryEntity
import com.nivitus.fittrack.data.db.ProfileEntity
import com.nivitus.fittrack.data.db.RecipeEntity
import com.nivitus.fittrack.data.db.RecipeIngredientEntity
import com.nivitus.fittrack.data.db.RecipeWithIngredients
import com.nivitus.fittrack.data.model.ActivityLevel
import com.nivitus.fittrack.data.model.BodyEntry
import com.nivitus.fittrack.data.model.CustomFood
import com.nivitus.fittrack.data.model.FoodUsage
import com.nivitus.fittrack.data.model.Goal
import com.nivitus.fittrack.data.model.LogEntry
import com.nivitus.fittrack.data.model.MealType
import com.nivitus.fittrack.data.model.Profile
import com.nivitus.fittrack.data.model.Recipe
import com.nivitus.fittrack.data.model.RecipeIngredient
import com.nivitus.fittrack.data.model.Sex
import com.nivitus.fittrack.data.model.Targets
import com.nivitus.fittrack.data.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The only place that knows about database rows. Screens and the ViewModel work with
 * app models (Profile, LogEntry, ...). Every per-user query takes a profileId, which is
 * what keeps each profile's data separate.
 */
class FitRepository(private val db: AppDatabase) {

    private val profiles = db.profiles()
    private val log = db.log()
    private val body = db.body()
    private val foods = db.foods()

    // ---------- Profiles ----------

    fun observeProfiles(): Flow<List<Profile>> = profiles.observeAll().map { list -> list.map { it.toModel() } }

    suspend fun allProfiles(): List<Profile> = profiles.all().map { it.toModel() }

    suspend fun createProfile(details: UserProfile, targets: Targets): Long =
        profiles.insert(details.toEntity(0, targets, System.currentTimeMillis()))

    suspend fun updateProfile(profile: Profile) {
        val existing = profiles.get(profile.id) ?: return
        profiles.update(profile.details.toEntity(profile.id, profile.targets, existing.createdAt))
    }

    /** Deletes the profile and (via CASCADE) all of its log, body, favourite and usage rows. */
    suspend fun deleteProfile(id: Long) = profiles.delete(id)

    // ---------- Food log ----------

    fun observeLog(profileId: Long): Flow<List<LogEntry>> = log.observe(profileId).map { list -> list.map { it.toModel() } }

    suspend fun addLogEntry(profileId: Long, entry: LogEntry): Long = log.insert(entry.toEntity(profileId))

    suspend fun addLogEntries(profileId: Long, entries: List<LogEntry>) =
        log.insertAll(entries.map { it.toEntity(profileId) })

    suspend fun deleteLogEntry(id: Long) = log.delete(id)

    // ---------- Body ----------

    fun observeBody(profileId: Long): Flow<List<BodyEntry>> = body.observe(profileId).map { list -> list.map { it.toModel() } }

    suspend fun bodyEntry(profileId: Long, date: String): BodyEntry? = body.get(profileId, date)?.toModel()

    suspend fun saveBodyEntry(profileId: Long, e: BodyEntry) {
        if (e.weightKg == null && e.waistCm == null && e.neckCm == null && e.hipCm == null && e.measuredBodyFatPct == null) {
            body.delete(profileId, e.date)
        } else {
            body.upsert(BodyEntryEntity(profileId, e.date, e.weightKg, e.waistCm, e.neckCm, e.hipCm, e.measuredBodyFatPct))
        }
    }

    suspend fun deleteBodyEntry(profileId: Long, date: String) = body.delete(profileId, date)

    // ---------- Custom foods / edited values ----------

    fun observeCustomFoods(): Flow<List<CustomFood>> = foods.observeCustomFoods().map { list -> list.map { it.toModel() } }

    suspend fun saveCustomFood(f: CustomFood): Long {
        val entity = CustomFoodEntity(f.id, f.name, f.servingLabel, f.servingGrams, f.perServing, f.overridesId, System.currentTimeMillis())
        return if (f.id == 0L) foods.insertCustomFood(entity) else { foods.updateCustomFood(entity); f.id }
    }

    suspend fun overrideFor(foodId: String): CustomFood? = foods.overrideFor(foodId)?.toModel()

    suspend fun deleteCustomFood(id: Long) = foods.deleteCustomFood(id)

    // ---------- Recipes ----------

    fun observeRecipes(): Flow<List<Recipe>> = foods.observeRecipes().map { list -> list.map { it.toModel() } }

    suspend fun saveRecipe(r: Recipe): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val id = if (r.id == 0L) {
            foods.insertRecipe(RecipeEntity(0, r.name, r.servings, r.cookedWeightG, now))
        } else {
            foods.updateRecipe(RecipeEntity(r.id, r.name, r.servings, r.cookedWeightG, now))
            foods.deleteIngredients(r.id)
            r.id
        }
        foods.insertIngredients(r.ingredients.mapIndexed { i, ing ->
            RecipeIngredientEntity(0, id, i, ing.foodId, ing.name, ing.grams, ing.nutrients)
        })
        id
    }

    suspend fun deleteRecipe(id: Long) = foods.deleteRecipe(id)

    // ---------- Favourites & usage ----------

    fun observeFavorites(profileId: Long): Flow<List<String>> =
        foods.observeFavorites(profileId).map { list -> list.map { it.foodId } }

    suspend fun setFavorite(profileId: Long, foodId: String, favorite: Boolean) {
        if (favorite) foods.insertFavorite(FavoriteEntity(profileId, foodId, System.currentTimeMillis()))
        else foods.deleteFavorite(profileId, foodId)
    }

    fun observeUsage(profileId: Long): Flow<List<FoodUsage>> =
        foods.observeUsage(profileId).map { list -> list.map { it.toModel() } }

    suspend fun recordUsage(profileId: Long, foodId: String, quantity: Double, unit: String, prep: String?, weighedCooked: Boolean) {
        val old = foods.usage(profileId, foodId)
        foods.upsertUsage(
            FoodUsageEntity(profileId, foodId, quantity, unit, prep, weighedCooked,
                System.currentTimeMillis(), (old?.useCount ?: 0) + 1)
        )
    }

    // ---------- Mapping ----------

    companion object {
        inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
            enumValues<E>().firstOrNull { it.name == name } ?: fallback

        fun ProfileEntity.toModel() = Profile(
            id = id,
            details = UserProfile(
                name = name,
                sex = enumOr(sex, Sex.MALE),
                age = age,
                heightCm = heightCm,
                weightKg = weightKg,
                activity = enumOr(activity, ActivityLevel.MODERATE),
                goal = enumOr(goal, Goal.MAINTAIN),
            ),
            targets = Targets(kcalTarget, proteinTarget, kcalCustom, proteinCustom, targetWeightKg),
        )

        fun UserProfile.toEntity(id: Long, t: Targets, createdAt: Long) = ProfileEntity(
            id = id, name = name, sex = sex.name, age = age, heightCm = heightCm, weightKg = weightKg,
            activity = activity.name, goal = goal.name, kcalTarget = t.kcal, proteinTarget = t.protein,
            kcalCustom = t.kcalCustom, proteinCustom = t.proteinCustom, targetWeightKg = t.targetWeightKg,
            createdAt = createdAt,
        )

        fun LogEntryEntity.toModel() = LogEntry(
            id = id, date = date, meal = MealType.parse(meal), foodId = foodId, name = name, source = source,
            quantity = quantity, unitLabel = unitLabel, grams = grams, nutrients = nutrients,
            prepLabel = prepLabel, weighedCooked = weighedCooked,
        )

        fun LogEntry.toEntity(profileId: Long) = LogEntryEntity(
            id = 0, profileId = profileId, date = date, meal = meal.name, foodId = foodId, name = name,
            source = source, quantity = quantity, unitLabel = unitLabel, grams = grams,
            prepLabel = prepLabel, weighedCooked = weighedCooked, nutrients = nutrients,
        )

        fun BodyEntryEntity.toModel() = BodyEntry(date, weightKg, waistCm, neckCm, hipCm, measuredBodyFatPct)

        fun CustomFoodEntity.toModel() = CustomFood(id, name, servingLabel, servingGrams, perServing, overridesId)

        fun RecipeWithIngredients.toModel() = Recipe(
            id = recipe.id,
            name = recipe.name,
            servings = recipe.servings,
            cookedWeightG = recipe.cookedWeightG,
            ingredients = ingredients.sortedBy { it.position }.map { RecipeIngredient(it.foodId, it.name, it.grams, it.nutrients) },
        )

        fun FoodUsageEntity.toModel() = FoodUsage(foodId, lastQuantity, lastUnit, lastPrep, lastWeighedCooked, lastUsed, useCount)
    }
}
