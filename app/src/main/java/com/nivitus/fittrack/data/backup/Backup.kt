package com.nivitus.fittrack.data.backup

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
import com.nivitus.fittrack.data.model.Nutrients
import org.json.JSONArray
import org.json.JSONObject

/** Everything in the database, as plain rows. */
data class BackupData(
    val profiles: List<ProfileEntity>,
    val log: List<LogEntryEntity>,
    val body: List<BodyEntryEntity>,
    val customFoods: List<CustomFoodEntity>,
    val recipes: List<RecipeEntity>,
    val ingredients: List<RecipeIngredientEntity>,
    val favorites: List<FavoriteEntity>,
    val usage: List<FoodUsageEntity>,
)

/**
 * Backup file format: one JSON object, versioned. Ids are kept as-is, so links between rows
 * (log → profile, favourite → custom food, ...) survive a restore without remapping.
 * Pure functions: unit-tested with the real org.json on the test classpath.
 */
object BackupCodec {
    const val FORMAT = "fittrack-backup"
    const val VERSION = 1

    fun encode(d: BackupData, createdAt: Long): String = JSONObject()
        .put("format", FORMAT)
        .put("version", VERSION)
        .put("createdAt", createdAt)
        .put("profiles", arr(d.profiles) { p ->
            JSONObject().put("id", p.id).put("name", p.name).put("sex", p.sex).put("age", p.age)
                .put("heightCm", p.heightCm).put("weightKg", p.weightKg).put("activity", p.activity)
                .put("goal", p.goal).put("kcalTarget", p.kcalTarget).put("proteinTarget", p.proteinTarget)
                .put("kcalCustom", p.kcalCustom).put("proteinCustom", p.proteinCustom)
                .putOpt("targetWeightKg", p.targetWeightKg).put("createdAt", p.createdAt)
        })
        .put("log", arr(d.log) { e ->
            JSONObject().put("id", e.id).put("profileId", e.profileId).put("date", e.date).put("meal", e.meal)
                .putOpt("foodId", e.foodId).put("name", e.name).put("source", e.source)
                .put("quantity", e.quantity).put("unitLabel", e.unitLabel).put("grams", e.grams)
                .putOpt("prepLabel", e.prepLabel).put("weighedCooked", e.weighedCooked)
                .put("n", nutrients(e.nutrients))
        })
        .put("body", arr(d.body) { b ->
            JSONObject().put("profileId", b.profileId).put("date", b.date).putOpt("weightKg", b.weightKg)
                .putOpt("waistCm", b.waistCm).putOpt("neckCm", b.neckCm).putOpt("hipCm", b.hipCm)
                .putOpt("measuredBodyFatPct", b.measuredBodyFatPct)
        })
        .put("customFoods", arr(d.customFoods) { f ->
            JSONObject().put("id", f.id).put("name", f.name).put("servingLabel", f.servingLabel)
                .putOpt("servingGrams", f.servingGrams).put("n", nutrients(f.perServing))
                .putOpt("overridesId", f.overridesId).put("createdAt", f.createdAt)
        })
        .put("recipes", arr(d.recipes) { r ->
            JSONObject().put("id", r.id).put("name", r.name).put("servings", r.servings)
                .putOpt("cookedWeightG", r.cookedWeightG).put("createdAt", r.createdAt)
        })
        .put("ingredients", arr(d.ingredients) { i ->
            JSONObject().put("id", i.id).put("recipeId", i.recipeId).put("position", i.position)
                .putOpt("foodId", i.foodId).put("name", i.name).put("grams", i.grams).put("n", nutrients(i.nutrients))
        })
        .put("favorites", arr(d.favorites) { f ->
            JSONObject().put("profileId", f.profileId).put("foodId", f.foodId).put("createdAt", f.createdAt)
        })
        .put("usage", arr(d.usage) { u ->
            JSONObject().put("profileId", u.profileId).put("foodId", u.foodId).put("lastQuantity", u.lastQuantity)
                .put("lastUnit", u.lastUnit).putOpt("lastPrep", u.lastPrep)
                .put("lastWeighedCooked", u.lastWeighedCooked).put("lastUsed", u.lastUsed).put("useCount", u.useCount)
        })
        .toString()

    /** @throws IllegalArgumentException if the file is not a FitTrack backup. */
    fun decode(json: String): BackupData {
        val o = try {
            JSONObject(json)
        } catch (e: Exception) {
            throw IllegalArgumentException("This file isn't a FitTrack backup.", e)
        }
        require(o.optString("format") == FORMAT) { "This file isn't a FitTrack backup." }
        require(o.optInt("version") <= VERSION) { "This backup was made by a newer version of FitTrack." }
        return BackupData(
            profiles = list(o, "profiles") { p ->
                ProfileEntity(
                    id = p.getLong("id"), name = p.getString("name"), sex = p.getString("sex"), age = p.getInt("age"),
                    heightCm = p.getDouble("heightCm"), weightKg = p.getDouble("weightKg"),
                    activity = p.getString("activity"), goal = p.getString("goal"),
                    kcalTarget = p.getInt("kcalTarget"), proteinTarget = p.getInt("proteinTarget"),
                    kcalCustom = p.optBoolean("kcalCustom"), proteinCustom = p.optBoolean("proteinCustom"),
                    targetWeightKg = optDouble(p, "targetWeightKg"), createdAt = p.optLong("createdAt"),
                )
            },
            log = list(o, "log") { e ->
                LogEntryEntity(
                    id = e.getLong("id"), profileId = e.getLong("profileId"), date = e.getString("date"),
                    meal = e.getString("meal"), foodId = optString(e, "foodId"), name = e.getString("name"),
                    source = e.optString("source", "Custom"), quantity = e.getDouble("quantity"),
                    unitLabel = e.getString("unitLabel"), grams = e.getDouble("grams"),
                    prepLabel = optString(e, "prepLabel"), weighedCooked = e.optBoolean("weighedCooked"),
                    nutrients = nutrients(e.getJSONObject("n")),
                )
            },
            body = list(o, "body") { b ->
                BodyEntryEntity(
                    profileId = b.getLong("profileId"), date = b.getString("date"),
                    weightKg = optDouble(b, "weightKg"), waistCm = optDouble(b, "waistCm"),
                    neckCm = optDouble(b, "neckCm"), hipCm = optDouble(b, "hipCm"),
                    measuredBodyFatPct = optDouble(b, "measuredBodyFatPct"),
                )
            },
            customFoods = list(o, "customFoods") { f ->
                CustomFoodEntity(
                    id = f.getLong("id"), name = f.getString("name"), servingLabel = f.getString("servingLabel"),
                    servingGrams = optDouble(f, "servingGrams"), perServing = nutrients(f.getJSONObject("n")),
                    overridesId = optString(f, "overridesId"), createdAt = f.optLong("createdAt"),
                )
            },
            recipes = list(o, "recipes") { r ->
                RecipeEntity(r.getLong("id"), r.getString("name"), r.getInt("servings"),
                    optDouble(r, "cookedWeightG"), r.optLong("createdAt"))
            },
            ingredients = list(o, "ingredients") { i ->
                RecipeIngredientEntity(i.getLong("id"), i.getLong("recipeId"), i.getInt("position"),
                    optString(i, "foodId"), i.getString("name"), i.getDouble("grams"), nutrients(i.getJSONObject("n")))
            },
            favorites = list(o, "favorites") { f ->
                FavoriteEntity(f.getLong("profileId"), f.getString("foodId"), f.optLong("createdAt"))
            },
            usage = list(o, "usage") { u ->
                FoodUsageEntity(u.getLong("profileId"), u.getString("foodId"), u.getDouble("lastQuantity"),
                    u.getString("lastUnit"), optString(u, "lastPrep"), u.optBoolean("lastWeighedCooked"),
                    u.optLong("lastUsed"), u.optInt("useCount"))
            },
        )
    }

    private fun nutrients(n: Nutrients) = JSONObject()
        .put("kcal", n.kcal).put("carb", n.carbs).put("prot", n.protein).put("fat", n.fat)
        .put("fib", n.fibre).put("sug", n.sugar).put("sfa", n.satFat).put("chol", n.cholesterolMg)
        .put("na", n.sodiumMg).put("k", n.potassiumMg).put("ca", n.calciumMg).put("fe", n.ironMg)
        .put("vc", n.vitaminCMg)

    private fun nutrients(o: JSONObject) = Nutrients(
        kcal = o.optDouble("kcal", 0.0), carbs = o.optDouble("carb", 0.0), protein = o.optDouble("prot", 0.0),
        fat = o.optDouble("fat", 0.0), fibre = o.optDouble("fib", 0.0), sugar = o.optDouble("sug", 0.0),
        satFat = o.optDouble("sfa", 0.0), cholesterolMg = o.optDouble("chol", 0.0),
        sodiumMg = o.optDouble("na", 0.0), potassiumMg = o.optDouble("k", 0.0),
        calciumMg = o.optDouble("ca", 0.0), ironMg = o.optDouble("fe", 0.0), vitaminCMg = o.optDouble("vc", 0.0),
    )

    private fun <T> arr(items: List<T>, f: (T) -> JSONObject): JSONArray {
        val a = JSONArray()
        items.forEach { a.put(f(it)) }
        return a
    }

    private fun <T> list(o: JSONObject, key: String, f: (JSONObject) -> T): List<T> {
        val a = o.optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).map { f(a.getJSONObject(it)) }
    }

    private fun optDouble(o: JSONObject, key: String): Double? = if (o.has(key) && !o.isNull(key)) o.getDouble(key) else null
    private fun optString(o: JSONObject, key: String): String? = if (o.has(key) && !o.isNull(key)) o.getString(key) else null
}

/** Reads and replaces the whole database. */
class BackupManager(private val db: AppDatabase) {

    suspend fun export(): String {
        val f = db.foods()
        val data = BackupData(
            profiles = db.profiles().all(),
            log = db.log().all(),
            body = db.body().all(),
            customFoods = f.allCustomFoods(),
            recipes = f.allRecipes(),
            ingredients = f.allIngredients(),
            favorites = f.allFavorites(),
            usage = f.allUsage(),
        )
        return BackupCodec.encode(data, System.currentTimeMillis())
    }

    /** Replaces ALL data with the backup's. Validates first, so a bad file changes nothing. */
    suspend fun restore(json: String): BackupData {
        val d = BackupCodec.decode(json)
        db.withTransaction {
            val f = db.foods()
            // Delete parents; CASCADE removes their children.
            db.profiles().all().forEach { db.profiles().delete(it.id) }
            f.allRecipes().forEach { f.deleteRecipe(it.id) }
            f.allCustomFoods().forEach { f.deleteCustomFood(it.id) }

            db.profiles().insertAll(d.profiles)
            db.log().insertAll(d.log)
            db.body().upsertAll(d.body)
            f.insertCustomFoods(d.customFoods)
            f.insertRecipes(d.recipes)
            f.insertIngredients(d.ingredients)
            f.insertFavorites(d.favorites)
            f.upsertUsages(d.usage)
        }
        return d
    }
}
