package com.nivitus.fittrack

import com.nivitus.fittrack.data.food.FoodSearch
import com.nivitus.fittrack.data.food.InMemoryFoodDataSource
import com.nivitus.fittrack.data.model.FoodItem
import com.nivitus.fittrack.data.model.Nutrients
import com.nivitus.fittrack.data.model.Preparation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodSearchTest {

    private fun food(name: String, preps: List<Preparation> = emptyList()) =
        FoodItem(name, name, "test", Nutrients(kcal = 100.0), preparations = preps)

    private val grilled = Preparation("Grilled / Tandoori", 0.72, 0.0)

    private val source = InMemoryFoodDataSource(
        listOf(
            food("Curd rice (Dahi bhaat/Dahi chawal)"),
            food("Boiled rice (Uble chawal)"),
            food("Lemon rice (Pulihora, Chitranna)"),
            food("Rice flakes (Chiwda/Aval)"),
            food("Paneer pulao"),
            food("Egg, whole", listOf(Preparation("Boiled / Poached", 1.0, 0.0))),
            food("Chicken breast (skinless)", listOf(Preparation("Raw", 1.0, 0.0), grilled)),
            food("Soya chikki"),
        )
    )

    @Test
    fun allQueryWordsMustMatch() {
        assertNull(FoodSearch.score("Paneer pulao", "paneer rice"))
    }

    @Test
    fun nameStartingWithQuery_ranksFirst() {
        val results = source.searchSync("rice")
        assertEquals("Rice flakes (Chiwda/Aval)", results.first().name)
        assertEquals(4, results.size)
    }

    @Test
    fun searchIsCaseAndPunctuationInsensitive() {
        assertTrue(source.searchSync("DAHI-CHAWAL").any { it.name.startsWith("Curd rice") })
    }

    @Test
    fun blankQuery_returnsNothing() {
        assertTrue(source.searchSync("   ").isEmpty())
    }

    @Test
    fun synonyms_findEnglishNames() {
        assertEquals("Egg, whole", source.searchSync("anda").first().name)
        assertTrue(source.searchSync("murgh").any { it.name.startsWith("Chicken") })
    }

    @Test
    fun typos_areTolerated_andCloserTyposRankHigher() {
        assertEquals("Chicken breast (skinless)", source.searchSync("chiken").first().name)
        assertTrue(source.searchSync("panner").any { it.name == "Paneer pulao" })
    }

    @Test
    fun cookingWords_matchPreparations_andAreOptional() {
        assertEquals("Chicken breast (skinless)", source.searchSync("grilled chicken").first().name)
        assertEquals(grilled, FoodSearch.suggestedPreparation("grilled chicken", listOf(grilled)))
        assertTrue(source.searchSync("boiled egg").any { it.name == "Egg, whole" })
    }

    @Test
    fun shortWords_needExactMatch() {
        assertNull(FoodSearch.fuzzyDistance("dal", listOf("dad")))
    }

    @Test
    fun editDistance_basic() {
        assertEquals(1, FoodSearch.editDistance("chiken", "chicken"))
        assertEquals(0, FoodSearch.editDistance("roti", "roti"))
    }

    @Test
    fun nutrientsScaleWithGrams() {
        val f = FoodItem("x", "x", "test", Nutrients(kcal = 200.0, protein = 10.0))
        val n = f.nutrientsFor(50.0)
        assertEquals(100.0, n.kcal, 0.001)
        assertEquals(5.0, n.protein, 0.001)
    }
}
