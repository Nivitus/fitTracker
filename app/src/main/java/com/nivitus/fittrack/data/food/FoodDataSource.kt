package com.nivitus.fittrack.data.food

import com.nivitus.fittrack.data.model.FoodItem
import com.nivitus.fittrack.data.model.Preparation

/**
 * Anything that can find foods. v0.3 uses the bundled INDB file (AssetFoodDataSource) plus the
 * user's own foods and recipes (InMemoryFoodDataSource built from the database).
 * Future sources (Open Food Facts, an LLM parser in v0.4, ...) implement the same interface.
 */
interface FoodDataSource {
    suspend fun search(query: String, limit: Int = 50): List<FoodItem>
    suspend fun getById(id: String): FoodItem?
}

/** Search over a list held in memory. Pure Kotlin, so it is unit-tested. */
class InMemoryFoodDataSource(private val foods: List<FoodItem>) : FoodDataSource {
    val all: List<FoodItem> get() = foods
    private val byId: Map<String, FoodItem> = foods.associateBy { it.id }

    override suspend fun search(query: String, limit: Int): List<FoodItem> = searchSync(query, limit)

    fun searchSync(query: String, limit: Int = 50): List<FoodItem> {
        if (query.isBlank()) return emptyList()
        return foods
            .mapNotNull { food -> FoodSearch.score(food.name, query, food.preparations.map { it.label })?.let { food to it } }
            .sortedWith(compareByDescending<Pair<FoodItem, Int>> { it.second }.thenBy { it.first.name.length })
            .take(limit)
            .map { it.first }
    }

    override suspend fun getById(id: String): FoodItem? = byId[id]
}

/** Merges several sources; earlier sources come first. */
class CompositeFoodDataSource(private val sources: List<FoodDataSource>) : FoodDataSource {
    override suspend fun search(query: String, limit: Int): List<FoodItem> =
        sources.flatMap { it.search(query, limit) }.distinctBy { it.id }.take(limit)

    override suspend fun getById(id: String): FoodItem? =
        sources.firstNotNullOfOrNull { it.getById(id) }
}

/**
 * Ranking. Every query word must match the food name, through:
 *  - exact word / word prefix / substring (best to worst),
 *  - a synonym ("anda" → egg, "dahi" → curd),
 *  - a cooking word that matches one of the food's preparations ("grilled" → Grilled / Tandoori),
 *  - a small typo ("chiken" → chicken).
 * Cooking words are optional: "grilled chicken" still finds foods without a Grilled option.
 */
object FoodSearch {
    private val nonAlnum = Regex("[^a-z0-9]+")

    fun normalize(s: String): String = s.lowercase().replace(nonAlnum, " ").trim()

    fun score(name: String, query: String, prepLabels: List<String> = emptyList()): Int? {
        val n = normalize(name)
        val q = normalize(query)
        if (q.isEmpty()) return null
        val words = n.split(' ')
        val tokens = q.split(' ').filter { it.isNotEmpty() }
        var total = 0
        var matchedNonCooking = false
        for (t in tokens) {
            val s = tokenScore(t, n, words, prepLabels)
            if (s == null) {
                if (Synonyms.cookingKeywords(t) != null) continue // optional cooking word
                return null
            }
            total += s
            if (Synonyms.cookingKeywords(t) == null || s >= 10) matchedNonCooking = true
        }
        if (!matchedNonCooking) return null
        if (n.startsWith(q)) total += 50
        return total
    }

    /** The preparation that a query asks for, e.g. "grilled chicken" → "Grilled / Tandoori". */
    fun suggestedPreparation(query: String, preparations: List<Preparation>): Preparation? {
        val tokens = normalize(query).split(' ')
        for (t in tokens) {
            val keys = Synonyms.cookingKeywords(t) ?: continue
            preparations.firstOrNull { p -> val l = p.label.lowercase(); keys.any { l.contains(it) } }?.let { return it }
        }
        return null
    }

    private fun tokenScore(t: String, n: String, words: List<String>, prepLabels: List<String>): Int? {
        val alts = Synonyms.expand(t)
        if (alts.any { a -> words.any { it == a } }) return 30
        if (alts.any { a -> words.any { it.startsWith(a) } }) return 20
        if (alts.any { a -> n.contains(a) }) return 10
        val cook = Synonyms.cookingKeywords(t)
        if (cook != null && words.any { w -> cook.any { w.startsWith(it) } }) return 15
        if (cook != null && prepLabels.any { p -> val l = p.lowercase(); cook.any { l.contains(it) } }) return 15
        val d = fuzzyDistance(t, words) ?: return null
        return if (d <= 1) 8 else 5
    }

    /** One typo allowed for 4-letter words, two for longer ones. Shorter words must match exactly. */
    fun fuzzyMatch(token: String, words: List<String>): Boolean = fuzzyDistance(token, words) != null

    /** Smallest edit distance to any word (or word prefix) within the allowed budget, else null. */
    fun fuzzyDistance(token: String, words: List<String>): Int? {
        if (token.length < 4) return null
        val allowed = if (token.length >= 5) 2 else 1
        var best: Int? = null
        for (w in words) {
            if (w.length < 3) continue
            var d = editDistance(token, w)
            if (w.length > token.length) d = minOf(d, editDistance(token, w.take(token.length)))
            if (d <= allowed && (best == null || d < best)) best = d
        }
        return best
    }

    /** Levenshtein distance. */
    fun editDistance(a: String, b: String): Int {
        val prev = IntArray(b.length + 1) { it }
        val cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            cur.copyInto(prev)
        }
        return prev[b.length]
    }
}
