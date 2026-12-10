package com.nivitus.fittrack.domain

import com.nivitus.fittrack.data.model.FoodItem
import com.nivitus.fittrack.data.model.Nutrients
import com.nivitus.fittrack.data.model.Preparation

/**
 * Turns "what the user weighed" into nutrients, handling cooking.
 *
 * Foods with preparations store RAW nutrients. Cooking mostly changes water, not calories:
 *   raw grams = cooked grams ÷ yield
 *   nutrients = raw nutrients for raw grams + absorbed oil
 */
object Cooking {
    const val OIL_KCAL_PER_G = 8.84

    /** Raw-equivalent grams for what the user weighed. */
    fun rawGrams(weighedGrams: Double, prep: Preparation?, weighedCooked: Boolean): Double =
        if (prep != null && weighedCooked && prep.yieldFactor > 0) weighedGrams / prep.yieldFactor else weighedGrams

    fun nutrients(food: FoodItem, weighedGrams: Double, prep: Preparation?, weighedCooked: Boolean): Nutrients {
        val raw = rawGrams(weighedGrams, prep, weighedCooked)
        val base = food.nutrientsFor(raw)
        val oil = (prep?.addedFatPer100gRaw ?: 0.0) * raw / 100.0
        return if (oil <= 0) base else base + Nutrients(kcal = oil * OIL_KCAL_PER_G, fat = oil, satFat = oil * 0.15)
    }

    /** Per-100 g of the COOKED food, shown so users can compare with labels. */
    fun per100gCooked(food: FoodItem, prep: Preparation): Nutrients = nutrients(food, 100.0, prep, weighedCooked = true)

    /** Whether "weighed raw / cooked" matters for this preparation. */
    fun changesWeight(prep: Preparation?): Boolean = prep != null && kotlin.math.abs(prep.yieldFactor - 1.0) > 0.01
}
