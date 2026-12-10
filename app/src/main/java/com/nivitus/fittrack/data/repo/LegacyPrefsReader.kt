package com.nivitus.fittrack.data.repo

import android.content.Context
import android.util.Log
import com.nivitus.fittrack.data.model.ActivityLevel
import com.nivitus.fittrack.data.model.BodyEntry
import com.nivitus.fittrack.data.model.Goal
import com.nivitus.fittrack.data.model.LogEntry
import com.nivitus.fittrack.data.model.MealType
import com.nivitus.fittrack.data.model.Nutrients
import com.nivitus.fittrack.data.model.Sex
import com.nivitus.fittrack.data.model.Targets
import com.nivitus.fittrack.data.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

/**
 * Reads the data stored by v0.1/v0.2 (JSON in SharedPreferences) so it can be copied into the
 * v0.3 database once. Read-only apart from the "already imported" flag.
 */
class LegacyPrefsReader(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("fittrack", Context.MODE_PRIVATE)

    // ---------- Profile ----------

    fun loadProfile(): UserProfile? = read(K_PROFILE) { s ->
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

    fun loadTargets(): Targets? = read(K_TARGETS) { s ->
        val o = JSONObject(s)
        Targets(
            kcal = o.getInt("kcal"),
            protein = o.getInt("protein"),
            kcalCustom = o.optBoolean("kcalCustom", false),
            proteinCustom = o.optBoolean("proteinCustom", false),
            targetWeightKg = if (o.has("targetWeightKg")) o.getDouble("targetWeightKg") else null,
        )
    }

    fun legacyTargetWeight(): Double? =
        prefs.getFloat(K_V1_TARGET_WEIGHT, 0f).toDouble().takeIf { it > 0 }

    // ---------- Food log ----------

    fun loadLog(): List<LogEntry> {
        if (!prefs.contains(K_LOG)) return migrateV1Foods()
        return read(K_LOG) { s ->
            val arr = JSONArray(s)
            (0 until arr.length()).map { i -> entryFromJson(arr.getJSONObject(i)) }
        } ?: emptyList()
    }

    // ---------- Weights (same key and format as v0.1, so old data just works) ----------

    fun loadWeights(): List<BodyEntry> = read(K_WEIGHTS) { s ->
        val arr = JSONArray(s)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            BodyEntry(date = o.getString("date"), weightKg = o.getDouble("kg"))
        }.sortedBy { it.date }
    } ?: emptyList()

    // ---------- Recent foods ----------

    fun loadRecentFoodIds(): List<String> = read(K_RECENT) { s ->
        val arr = JSONArray(s)
        (0 until arr.length()).map { arr.getString(it) }
    } ?: emptyList()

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

    /** True when there is old data that has not been copied into the database yet. */
    fun hasPendingData(): Boolean =
        !prefs.getBoolean(K_IMPORTED, false) && (prefs.contains(K_PROFILE) || prefs.contains(K_V1_FOODS) || prefs.contains(K_WEIGHTS))

    fun markImported() {
        prefs.edit().putBoolean(K_IMPORTED, true).apply()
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
        const val K_IMPORTED = "imported_to_room_v3"
    }
}
