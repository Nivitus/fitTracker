package com.nivitus.fittrack

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class FoodEntry(
    val id: Long,
    val date: String, // yyyy-MM-dd
    val name: String,
    val kcal: Int,
    val protein: Double,
)

data class WeightEntry(
    val date: String, // yyyy-MM-dd
    val kg: Double,
)

fun today(): String = LocalDate.now().toString()

/**
 * Minimal on-device storage: JSON in SharedPreferences.
 * Exposes Compose state so the UI recomposes automatically on change.
 * Good enough for a single-user MVP; move to Room when you need queries/migrations.
 */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("fittrack", Context.MODE_PRIVATE)

    val foods = mutableStateListOf<FoodEntry>()
    val weights = mutableStateListOf<WeightEntry>()

    var kcalGoal by mutableStateOf(prefs.getInt(KEY_KCAL_GOAL, 2000))
        private set
    var proteinGoal by mutableStateOf(prefs.getInt(KEY_PROTEIN_GOAL, 120))
        private set
    var targetWeight by mutableStateOf(prefs.getFloat(KEY_TARGET_WEIGHT, 0f).toDouble())
        private set

    init {
        load()
    }

    // ---- Food ----

    fun addFood(name: String, kcal: Int, protein: Double) {
        foods.add(FoodEntry(System.currentTimeMillis(), today(), name.trim(), kcal, protein))
        saveFoods()
    }

    fun deleteFood(id: Long) {
        foods.removeAll { it.id == id }
        saveFoods()
    }

    /** Most recent distinct foods, for one-tap re-logging. */
    fun recentFoods(limit: Int = 10): List<FoodEntry> =
        foods.reversed().distinctBy { it.name.lowercase() }.take(limit)

    // ---- Weight ----

    /** One weight per day: logging again today replaces today's value. */
    fun addWeight(kg: Double) {
        val d = today()
        val updated = (weights.filter { it.date != d } + WeightEntry(d, kg)).sortedBy { it.date }
        weights.clear()
        weights.addAll(updated)
        saveWeights()
    }

    fun deleteWeight(date: String) {
        weights.removeAll { it.date == date }
        saveWeights()
    }

    // ---- Goals ----

    fun setGoals(kcal: Int, protein: Int, target: Double) {
        kcalGoal = kcal
        proteinGoal = protein
        targetWeight = target
        prefs.edit()
            .putInt(KEY_KCAL_GOAL, kcal)
            .putInt(KEY_PROTEIN_GOAL, protein)
            .putFloat(KEY_TARGET_WEIGHT, target.toFloat())
            .apply()
    }

    // ---- Persistence ----

    private fun load() {
        try {
            val arr = JSONArray(prefs.getString(KEY_FOODS, "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                foods.add(
                    FoodEntry(
                        id = o.getLong("id"),
                        date = o.getString("date"),
                        name = o.getString("name"),
                        kcal = o.getInt("kcal"),
                        protein = o.getDouble("protein"),
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load foods", e)
        }
        try {
            val arr = JSONArray(prefs.getString(KEY_WEIGHTS, "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                weights.add(WeightEntry(o.getString("date"), o.getDouble("kg")))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load weights", e)
        }
    }

    private fun saveFoods() {
        val arr = JSONArray()
        foods.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("date", it.date)
                    .put("name", it.name)
                    .put("kcal", it.kcal)
                    .put("protein", it.protein)
            )
        }
        prefs.edit().putString(KEY_FOODS, arr.toString()).apply()
    }

    private fun saveWeights() {
        val arr = JSONArray()
        weights.forEach { arr.put(JSONObject().put("date", it.date).put("kg", it.kg)) }
        prefs.edit().putString(KEY_WEIGHTS, arr.toString()).apply()
    }

    private companion object {
        const val TAG = "FitTrackStore"
        const val KEY_FOODS = "foods"
        const val KEY_WEIGHTS = "weights"
        const val KEY_KCAL_GOAL = "kcalGoal"
        const val KEY_PROTEIN_GOAL = "proteinGoal"
        const val KEY_TARGET_WEIGHT = "targetWeight"
    }
}
