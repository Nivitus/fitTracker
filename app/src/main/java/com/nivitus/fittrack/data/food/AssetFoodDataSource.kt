package com.nivitus.fittrack.data.food

import android.content.Context
import android.util.Log
import com.nivitus.fittrack.data.model.FoodItem
import com.nivitus.fittrack.data.model.Nutrients
import com.nivitus.fittrack.data.model.Preparation
import com.nivitus.fittrack.data.model.Serving
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Loads foods from a JSON file bundled in app/src/main/assets (built by tools/build_food_db.py).
 * Loaded lazily on a background thread the first time it is needed, then kept in memory.
 */
class AssetFoodDataSource(
    context: Context,
    private val assetName: String = "foods.json",
) : FoodDataSource {

    private val appContext = context.applicationContext
    private val delegate: InMemoryFoodDataSource by lazy { InMemoryFoodDataSource(loadFoods()) }

    override suspend fun search(query: String, limit: Int): List<FoodItem> =
        withContext(Dispatchers.Default) { delegate.searchSync(query, limit) }

    override suspend fun getById(id: String): FoodItem? =
        withContext(Dispatchers.Default) { delegate.getById(id) }

    /** All foods (used to resolve ids in bulk, e.g. favourites). */
    suspend fun all(): List<FoodItem> = withContext(Dispatchers.Default) { delegate.all }

    /** Call early (e.g. at app start) so the first search is instant. */
    suspend fun warmUp() = withContext(Dispatchers.IO) { delegate; Unit }

    private fun loadFoods(): List<FoodItem> = try {
        val text = appContext.assets.open(assetName).bufferedReader().use { it.readText() }
        parse(text).also { Log.i(TAG, "Loaded ${it.size} foods from $assetName") }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to load $assetName", e)
        emptyList()
    }

    companion object {
        private const val TAG = "AssetFoodDataSource"

        fun parse(json: String): List<FoodItem> {
            val arr = JSONObject(json).getJSONArray("foods")
            val out = ArrayList<FoodItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val n = o.getJSONObject("n")
                val servings = o.optJSONArray("sv")?.let { sv ->
                    (0 until sv.length()).map { j ->
                        val s = sv.getJSONObject(j)
                        Serving(s.getString("l"), s.getDouble("g"))
                    }
                } ?: emptyList()
                val preparations = o.optJSONArray("pr")?.let { pr ->
                    (0 until pr.length()).map { j ->
                        val p = pr.getJSONObject(j)
                        Preparation(p.getString("l"), p.getDouble("y"), p.optDouble("f", 0.0))
                    }
                } ?: emptyList()
                out.add(
                    FoodItem(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        source = o.optString("src", "Unknown"),
                        per100g = Nutrients(
                            kcal = n.optDouble("kcal", 0.0),
                            carbs = n.optDouble("carb", 0.0),
                            protein = n.optDouble("prot", 0.0),
                            fat = n.optDouble("fat", 0.0),
                            fibre = n.optDouble("fib", 0.0),
                            sugar = n.optDouble("sug", 0.0),
                            satFat = n.optDouble("sfa", 0.0),
                            cholesterolMg = n.optDouble("chol", 0.0),
                            sodiumMg = n.optDouble("na", 0.0),
                            potassiumMg = n.optDouble("k", 0.0),
                            calciumMg = n.optDouble("ca", 0.0),
                            ironMg = n.optDouble("fe", 0.0),
                            vitaminCMg = n.optDouble("vc", 0.0),
                        ),
                        servings = servings,
                        warning = o.optString("warn", "").ifBlank { null },
                        preparations = preparations,
                    )
                )
            }
            return out
        }
    }
}
