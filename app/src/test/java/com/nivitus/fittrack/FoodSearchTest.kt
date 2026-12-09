package com.nivitus.fittrack

import com.nivitus.fittrack.data.food.FoodSearch
import com.nivitus.fittrack.data.food.InMemoryFoodDataSource
import com.nivitus.fittrack.data.model.FoodItem
import com.nivitus.fittrack.data.model.Nutrients
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodSearchTest {

    private fun food(name: String) = FoodItem(name, name, "test", Nutrients(kcal = 100.0))

    private val source = InMemoryFoodDataSource(
        listOf(
            food("Curd rice (Dahi bhaat/Dahi chawal)"),
            food("Boiled rice (Uble chawal)"),
            food("Lemon rice (Pulihora, Chitranna)"),
            food("Rice flakes (Chiwda/Aval)"),
            food("Paneer pulao"),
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
        val results = source.searchSync("DAHI-CHAWAL")
        assertTrue(results.any { it.name.startsWith("Curd rice") })
    }

    @Test
    fun blankQuery_returnsNothing() {
        assertTrue(source.searchSync("   ").isEmpty())
    }

    @Test
    fun nutrientsScaleWithGrams() {
        val f = FoodItem("x", "x", "test", Nutrients(kcal = 200.0, protein = 10.0))
        val n = f.nutrientsFor(50.0)
        assertEquals(100.0, n.kcal, 0.001)
        assertEquals(5.0, n.protein, 0.001)
    }
}
