package com.nivitus.fittrack.data.food

/**
 * Search vocabulary for Indian and English food names. Each group is a set of interchangeable words.
 * Add new groups freely: everything is lowercase, single words.
 */
object Synonyms {

    private val groups: List<Set<String>> = listOf(
        setOf("egg", "eggs", "anda", "ande", "muttai"),
        setOf("curd", "dahi", "yogurt", "yoghurt", "thayir"),
        setOf("chickpea", "chickpeas", "chana", "channa", "chole"),
        setOf("kidney", "rajma"),
        setOf("chapati", "chapathi", "chappati", "roti", "phulka"),
        setOf("paneer", "cottage"),
        setOf("potato", "potatoes", "aloo", "alu"),
        setOf("spinach", "palak", "keerai"),
        setOf("lentil", "lentils", "dal", "daal", "dhal", "paruppu"),
        setOf("rice", "chawal", "bhaat", "sadam", "annam"),
        setOf("mutton", "goat", "lamb", "gosht"),
        setOf("prawn", "prawns", "shrimp", "jhinga", "eral"),
        setOf("fish", "machli", "machhli", "meen", "rohu"),
        setOf("chicken", "murgh", "murg", "kozhi", "koli"),
        setOf("peas", "matar", "mutter"),
        setOf("cauliflower", "gobi", "gobhi"),
        setOf("okra", "bhindi", "ladyfinger", "vendakkai"),
        setOf("brinjal", "baingan", "eggplant", "kathirikai"),
        setOf("milk", "doodh", "paal"),
        setOf("buttermilk", "chaas", "chhachh", "mor", "lassi"),
        setOf("tea", "chai"),
        setOf("semolina", "rava", "sooji", "suji"),
        setOf("flattened", "poha", "aval", "chiwda", "avalakki"),
        setOf("vermicelli", "semiya", "sevai", "seviyan"),
        setOf("soya", "soy", "soyabean", "soybean"),
        setOf("peanut", "peanuts", "groundnut", "moongphali", "kadalai"),
        setOf("banana", "kela", "pazham"),
        setOf("ghee", "neyyi"),
        setOf("oats", "oatmeal", "porridge"),
        setOf("whey", "protein"),
        setOf("sprouts", "sprouted", "sprout"),
        setOf("sweetpotato", "shakarkandi"),
    )

    private val index: Map<String, Set<String>> = buildMap {
        for (g in groups) for (w in g) put(w, (get(w) ?: emptySet()) + g)
    }

    /** The word plus its synonyms. */
    fun expand(word: String): Set<String> = index[word] ?: setOf(word)

    /** Cooking words, mapped to fragments of preparation labels they should match. */
    private val cooking: Map<String, List<String>> = mapOf(
        "grilled" to listOf("grill", "tandoori", "tikka"),
        "grill" to listOf("grill", "tandoori", "tikka"),
        "tandoori" to listOf("tandoori", "grill"),
        "roasted" to listOf("roast", "grill", "tandoori"),
        "baked" to listOf("roast", "grill"),
        "tikka" to listOf("tikka", "grill"),
        "boiled" to listOf("boil", "poach", "steam", "cooked", "soak"),
        "steamed" to listOf("steam", "boil"),
        "poached" to listOf("poach", "boil"),
        "cooked" to listOf("cooked", "boil", "steam"),
        "fried" to listOf("fried", "omelette"),
        "omelette" to listOf("omelette"),
        "omelet" to listOf("omelette"),
        "scrambled" to listOf("scrambled", "bhurji"),
        "bhurji" to listOf("bhurji", "scrambled"),
        "curry" to listOf("curry", "sabzi", "tadka"),
        "sabzi" to listOf("sabzi", "curry"),
        "tadka" to listOf("tadka"),
        "raw" to listOf("raw", "dry", "plain"),
        "dry" to listOf("dry", "raw"),
        "plain" to listOf("plain", "raw"),
    )

    fun cookingKeywords(word: String): List<String>? = cooking[word]
}
