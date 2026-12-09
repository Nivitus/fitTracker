package com.nivitus.fittrack.data.repo

import android.content.Context
import android.util.Log
import com.nivitus.fittrack.data.model.ActivityLevel
import com.nivitus.fittrack.data.model.Goal
import com.nivitus.fittrack.data.model.LogEntry
import com.nivitus.fittrack.data.model.MealType
import com.nivitus.fittrack.data.model.Nutrients
import com.nivitus.fittrack.data.model.Sex
import com.nivitus.fittrack.data.model.Targets
import com.nivitus.fittrack.data.model.UserProfile
import com.nivitus.fittrack.data.model.WeightEntry
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

/**
 * Where the user's own data lives. The UI only talks to this interface, so we can later
 * swap SharedPreferences for Room (or add cloud sync) without touching screens.
 */
interface FitRepository {
    fun loadProfile(): UserProfile?
    fun saveProfile(profile: UserProfile)
    fun loadTargets(): Targets?
    fun saveTargets(targets: Targets)
    fun loadLog(): List<LogEntry>
    fun saveLog(entries: List<LogEntry>)
    fun loadWeights(): List<WeightEntry>
    fun saveWeights(weights: List<WeightEntry>)
    fun loadRecentFoodIds(): List<String>
    fun saveRecentFoodIds(ids: List<String>)

    /** v0.1 stored a target weight; reused when creating v0.2 targets. */
    fun legacyTargetWeight(): Double?
}

/** JSON-in-SharedPreferences implementation. Fine for one user's data; move to Room when it grows. */
class PrefsFitRepository(context: Context) : FitRepository {

    private val prefs = context.applicationContext.getSharedPreferences("fittrack", Context.MODE_PRIVATE)

    // ---------- Profile ----------

    override fun loadProfile(): UserProfile? = read(K_PROFILE) { s ->
        val o = JSONObject(s)
        UserProfile(
            name = o.getString("name"),
            sex = enumOr(o.optString("sex"), Sex.MALE),
            age = o.getInt("age"),
            heightCm = o.getDouble("heightCm"),
            weightKg = o.getDouble("weightKg"),
            activity = enumOr(o.optString("activity"), ActivityLevel.MODERATE),
            goal = enumOr(o.optString("goal"), Goal.MAINTAIN),
        )
    }

    override fun saveProfile(profile: UserProfile) = write(
        K_PROFILE,
        JSONObject()
            .put("name", profile.name)
            .put("sex", profile.sex.name)
            .put("age", profile.age)
            .put("heightCm", profile.heightCm)
            .put("weightKg", profile.weightKg)
            .put("activity", profile.activity.name)
            .put("goal", profile.goal.name)
            .toString(),
    )

    // ---------- Targets ----------

    override fun loadTargets(): Targets? = read(K_TARGETS) { s ->
        val o = JSONObject(s)
        Targets(
            kcal = o.getInt("kcal"),
            protein = o.getInt("protein"),
            kcalCustom = o.optBoolean("kcalCustom", false),
            proteinCustom = o.optBoolean("proteinCustom", false),
            targetWeightKg = if (o.has("targetWeightKg")) o.getDouble("targetWeightKg") else null,
        )
    }

    override fun saveTargets(targets: Targets) {
        val o = JSONObject()
            .put("kcal", targets.kcal)
            .put("protein", targets.protein)
            .put("kcalCustom", targets.kcalCustom)
            .put("proteinCustom", targets.proteinCustom)
        targets.targetWeightKg?.let { o.put("targetWeightKg", it) }
        write(K_TARGETS, o.toString())
    }

    override fun legacyTargetWeight(): Double? =
        prefs.getFloat(K_V1_TARGET_WEIGHT, 0f).toDouble().takeIf { it > 0 }

    // ---------- Food log ----------

    override fun loadLog(): List<LogEntry> {
        if (!prefs.contains(K_LOG)) {
            val migrated = migrateV1Foods()
            if (migrated.isNotEmpty()) saveLog(migrated)
            return migrated
        }
        return read(K_LOG) { s ->
            val arr = JSONArray(s)
            (0 until arr.length()).map { i -> entryFromJson(arr.getJSONObject(i)) }
        } ?: emptyList()
    }

    override fun saveLog(entries: List<LogEntry>) {
        val arr = JSONArray()
        entries.forEach { arr.put(entryToJson(it)) }
        write(K_LOG, arr.toString())
    }

    // ---------- Weights (same key and format as v0.1, so old data just works) ----------

    override fun loadWeights(): List<WeightEntry> = read(K_WEIGHTS) { s ->
        val arr = JSONArray(s)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            WeightEntry(o.getString("date"), o.getDouble("kg"))
        }.sortedBy { it.date }
    } ?: emptyList()

    override fun saveWeights(weights: List<WeightEntry>) {
        val arr = JSONArray()
        weights.forEach { arr.put(JSONObject().put("date", it.date).put("kg", it.kg)) }
        write(K_WEIGHTS, arr.toString())
    }

    // ---------- Recent foods ----------

    override fun loadRecentFoodIds(): List<String> = read(K_RECENT) { s ->
        val arr = JSONArray(s)
        (0 until arr.length()).map { arr.getString(it) }
    } ?: emptyList()

    override fun saveRecentFoodIds(ids: List<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        write(K_RECENT, arr.toString())
    }

    // ---------- Migration from v0.1 ----------

    /** v0.1 stored {id, date, name, kcal, protein}. Convert to v0.2 entries, guessing the meal from the time. */
    private fun migrateV1Foods(): List<LogEntry> = read(K_V1_FOODS) { s ->
        val arr = JSONArray(s)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val id = o.getLong("id")
            val hour = Instant.ofEpochMilli(id).atZone(ZoneId.systemDefault()).hour
            LogEntry(
                id = id,
                date = o.getString("date"),
                meal = MealType.forHour(hour),
                foodId = null,
                name = o.getString("name"),
                source = "Custom",
                quantity = 1.0,
                unitLabel = "serving",
                grams = 0.0,
                nutrients = Nutrients(kcal = o.getDouble("kcal"), protein = o.getDouble("protein")),
            )
        }.also { Log.i(TAG, "Migrated ${it.size} entries from v0.1") }
    } ?: emptyList()

    // ---------- JSON helpers ----------

    private fun entryToJson(e: LogEntry): JSONObject {
        val o = JSONObject()
            .put("id", e.id)
            .put("date", e.date)
            .put("meal", e.meal.name)
            .put("name", e.name)
            .put("source", e.source)
            .put("quantity", e.quantity)
            .put("unit", e.unitLabel)
            .put("grams", e.grams)
            .put("n", nutrientsToJson(e.nutrients))
        e.foodId?.let { o.put("foodId", it) }
        return o
    }

    private fun entryFromJson(o: JSONObject) = LogEntry(
        id = o.getLong("id"),
        date = o.getString("date"),
        meal = MealType.parse(o.optString("meal")),
        foodId = if (o.has("foodId")) o.getString("foodId") else null,
        name = o.getString("name"),
        source = o.optString("source", "Custom"),
        quantity = o.optDouble("quantity", 1.0),
        unitLabel = o.optString("unit", "serving"),
        grams = o.optDouble("grams", 0.0),
        nutrients = nutrientsFromJson(o.getJSONObject("n")),
    )

    private fun nutrientsToJson(n: Nutrients) = JSONObject()
        .put("kcal", n.kcal).put("carb", n.carbs).put("prot", n.protein).put("fat", n.fat)
        .put("fib", n.fibre).put("sug", n.sugar).put("sfa", n.satFat).put("chol", n.cholesterolMg)
        .put("na", n.sodiumMg).put("k", n.potassiumMg).put("ca", n.calciumMg).put("fe", n.ironMg)
        .put("vc", n.vitaminCMg)

    private fun nutrientsFromJson(o: JSONObject) = Nutrients(
        kcal = o.optDouble("kcal", 0.0), carbs = o.optDouble("carb", 0.0),
        protein = o.optDouble("prot", 0.0), fat = o.optDouble("fat", 0.0),
        fibre = o.optDouble("fib", 0.0), sugar = o.optDouble("sug", 0.0),
        satFat = o.optDouble("sfa", 0.0), cholesterolMg = o.optDouble("chol", 0.0),
        sodiumMg = o.optDouble("na", 0.0), potassiumMg = o.optDouble("k", 0.0),
        calciumMg = o.optDouble("ca", 0.0), ironMg = o.optDouble("fe", 0.0),
        vitaminCMg = o.optDouble("vc", 0.0),
    )

    private inline fun <T> read(key: String, parse: (String) -> T): T? {
        val raw = prefs.getString(key, null) ?: return null
        return try {
            parse(raw)
        } catch (e: Exception) {
            Log.e(TAG, "Corrupt data under '$key'; ignoring it", e)
            null
        }
    }

    private fun write(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: fallback

    private companion object {
        const val TAG = "FitRepository"
        const val K_PROFILE = "profile_v2"
        const val K_TARGETS = "targets_v2"
        const val K_LOG = "log_v2"
        const val K_WEIGHTS = "weights"
        const val K_RECENT = "recent_foods_v2"
        const val K_V1_FOODS = "foods"
        const val K_V1_TARGET_WEIGHT = "targetWeight"
    }
}
