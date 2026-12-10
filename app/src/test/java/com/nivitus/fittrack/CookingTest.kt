package com.nivitus.fittrack

import com.nivitus.fittrack.data.model.FoodItem
import com.nivitus.fittrack.data.model.Nutrients
import com.nivitus.fittrack.data.model.Preparation
import com.nivitus.fittrack.domain.Cooking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CookingTest {
    private val chicken = FoodItem("base:chicken", "Chicken breast", "test",
        Nutrients(kcal = 120.0, protein = 22.5, fat = 2.6))
    private val grilled = Preparation("Grilled", 0.72, 0.0)
    private val curry = Preparation("Curry", 0.75, 6.0)

    @Test
    fun weighedCooked_convertsBackToRaw() {
        // 100 g grilled = 100/0.72 = 138.9 g raw -> 166.7 kcal
        val n = Cooking.nutrients(chicken, 100.0, grilled, weighedCooked = true)
        assertEquals(166.67, n.kcal, 0.01)
        assertEquals(31.25, n.protein, 0.01)
    }

    @Test
    fun weighedRaw_usesRawValues() {
        val n = Cooking.nutrients(chicken, 100.0, grilled, weighedCooked = false)
        assertEquals(120.0, n.kcal, 0.001)
    }

    @Test
    fun addedOil_isCounted() {
        // 100 g raw in curry: 120 + 6 g oil * 8.84 = 173.04 kcal, fat 2.6 + 6
        val n = Cooking.nutrients(chicken, 100.0, curry, weighedCooked = false)
        assertEquals(173.04, n.kcal, 0.01)
        assertEquals(8.6, n.fat, 0.001)
    }

    @Test
    fun noPreparation_isPlainScaling() {
        assertEquals(60.0, Cooking.nutrients(chicken, 50.0, null, weighedCooked = true).kcal, 0.001)
    }

    @Test
    fun changesWeight_onlyWhenYieldDiffersFromOne() {
        assertTrue(Cooking.changesWeight(grilled))
        assertFalse(Cooking.changesWeight(Preparation("Plain", 1.0, 0.0)))
        assertFalse(Cooking.changesWeight(null))
    }
}
