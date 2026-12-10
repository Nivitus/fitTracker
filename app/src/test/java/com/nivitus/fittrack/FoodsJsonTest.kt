package com.nivitus.fittrack

import com.nivitus.fittrack.data.food.AssetFoodDataSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the bundled food database itself (uses the real org.json on the test classpath). */
class FoodsJsonTest {
    private val foods = AssetFoodDataSource.parse(File("src/main/assets/foods.json").readText())

    @Test
    fun loadsAllFoods_withUniqueIds() {
        assertTrue("expected 1000+ foods, got ${foods.size}", foods.size > 1000)
        assertEquals(foods.size, foods.map { it.id }.toSet().size)
    }

    @Test
    fun everyFoodHasEnergy_andValidServingsAndPreparations() {
        for (f in foods) {
            assertTrue("${f.name} has no kcal", f.per100g.kcal > 0)
            assertTrue("${f.name} bad serving", f.servings.all { it.grams in 1.0..1000.0 })
            assertTrue("${f.name} bad yield", f.preparations.all { it.yieldFactor in 0.3..5.0 })
        }
    }

    @Test
    fun rawStaples_haveCookingMethods() {
        val chicken = foods.first { it.id == "base:chicken_breast_skinless" }
        assertTrue(chicken.preparations.any { it.label.contains("Grilled") })
        val rice = foods.first { it.id == "base:rice_white" }
        assertEquals(2.6, rice.preparations.first { it.label.startsWith("Boiled") }.yieldFactor, 0.001)
    }
}
