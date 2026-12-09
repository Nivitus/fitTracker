package com.nivitus.fittrack.data.food

import com.nivitus.fittrack.data.model.FoodItem

/**
 * Anything that can find foods. v0.2 uses a bundled INDB file (AssetFoodDataSource).
 * Future sources (Open Food Facts, USDA via our backend, ...) implement this same interface,
 * and CompositeFoodDataSource merges them — the UI never changes.
 */
interface FoodDataSource {
    suspend fun search(query: String, limit: Int = 50): List<FoodItem>
    suspend fun getById(id: String): FoodItem?
}

/** Search over a list held in memory. Pure Kotlin, so it is unit-tested. */
class InMemoryFoodDataSource(private val foods: List<FoodItem>) : FoodDataSource {
    private val byId: Map<String, FoodItem> = foods.associateBy { it.id }

    override suspend fun search(query: String, limit: Int): List<FoodItem> = searchSync(query, limit)

    fun searchSync(query: String, limit: Int = 50): List<FoodItem> {
        if (query.isBlank()) return emptyList()
        return foods
            .mapNotNull { food -> FoodSearch.score(food.name, query)?.let { food to it } }
            .sortedWith(compareByDescending<Pair<FoodItem, Int>> { it.second }.thenBy { it.first.name.length })
            .take(limit)
            .map { it.first }
    }

    override suspend fun getById(id: String): FoodItem? = byId[id]
}

/** Merges several sources; earlier sources win on equal relevance. */
class CompositeFoodDataSource(private val sources: List<FoodDataSource>) : FoodDataSource {
    override suspend fun search(query: String, limit: Int): List<FoodItem> =
        sources.flatMap { it.search(query, limit) }.distinctBy { it.id }.take(limit)

    override suspend fun getById(id: String): FoodItem? =
        sources.firstNotNullOfOrNull { it.getById(id) }
}

/**
 * Ranking: every query word must appear in the name. Better matches score higher:
 * whole name starts with the query > a word starts with the query > all words are
 * word-prefixes > plain substring match.
 */
object FoodSearch {
    private val nonAlnum = Regex("[^a-z0-9]+")

    fun normalize(s: String): String = s.lowercase().replace(nonAlnum, " ").trim()

    fun score(name: String, query: String): Int? {
        val n = normalize(name)
        val q = normalize(query)
        if (q.isEmpty()) return null
        val tokens = q.split(' ')
        if (!tokens.all { n.contains(it) }) return null
        val words = n.split(' ')
        return when {
            n.startsWith(q) -> 100
            n.contains(" $q") -> 80
            tokens.all { t -> words.any { it.startsWith(t) } } -> 60
            else -> 40
        }
    }
}
