package com.nivitus.fittrack.data.food

import com.nivitus.fittrack.data.model.CustomFood
import com.nivitus.fittrack.data.model.FoodItem
import com.nivitus.fittrack.data.model.FoodKind
import com.nivitus.fittrack.data.model.Recipe
import com.nivitus.fittrack.data.model.Serving

/** Turns the user's own foods and recipes into FoodItems, so search and logging treat them like any food. */
object UserFoods {
    const val MY_FOODS = "My foods"
    const val MY_RECIPES = "My recipes"
    const val EDITED = "Edited by you"

    fun customId(id: Long) = "custom:$id"
    fun recipeId(id: Long) = "recipe:$id"

    /** Custom foods are entered per serving. Without a known weight, 1 serving is treated as 100 "units". */
    fun CustomFood.toFoodItem(): FoodItem {
        val g = servingGrams?.takeIf { it > 0 }
        return FoodItem(
            id = customId(id),
            name = name,
            source = MY_FOODS,
            per100g = if (g != null) perServing * (100.0 / g) else perServing,
            servings = listOf(Serving(servingLabel, g ?: 100.0)),
            kind = FoodKind.CUSTOM,
            gramsKnown = g != null,
        )
    }

    /** Recipe nutrients per 100 g of cooked dish if the cooked weight is known, else of raw ingredients. */
    fun Recipe.toFoodItem(): FoodItem {
        val weight = cookedWeightG?.takeIf { it > 0 } ?: rawWeightG.takeIf { it > 0 && ingredients.all { i -> i.grams > 0 } }
        val servingsCount = servings.coerceAtLeast(1)
        return if (weight != null) {
            FoodItem(
                id = recipeId(id), name = name, source = MY_RECIPES,
                per100g = total * (100.0 / weight),
                servings = listOf(Serving("serving", weight / servingsCount)),
                kind = FoodKind.RECIPE,
            )
        } else {
            FoodItem(
                id = recipeId(id), name = name, source = MY_RECIPES,
                per100g = total * (1.0 / servingsCount),
                servings = listOf(Serving("serving", 100.0)),
                kind = FoodKind.RECIPE, gramsKnown = false,
            )
        }
    }

    /** A database food with the user's corrected values (stored per 100 g). Keeps id, servings and cooking methods. */
    fun FoodItem.withOverride(o: CustomFood): FoodItem =
        copy(per100g = o.perServing * (100.0 / (o.servingGrams ?: 100.0)), source = EDITED, kind = FoodKind.EDITED)
}
