package com.nivitus.fittrack.data.model

/** Nutrient amounts. Used both "per 100 g" (in FoodItem) and "as eaten" (in LogEntry). */
data class Nutrients(
    val kcal: Double = 0.0,
    val carbs: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val fibre: Double = 0.0,
    val sugar: Double = 0.0,
    val satFat: Double = 0.0,
    val cholesterolMg: Double = 0.0,
    val sodiumMg: Double = 0.0,
    val potassiumMg: Double = 0.0,
    val calciumMg: Double = 0.0,
    val ironMg: Double = 0.0,
    val vitaminCMg: Double = 0.0,
) {
    operator fun plus(o: Nutrients) = Nutrients(
        kcal + o.kcal, carbs + o.carbs, protein + o.protein, fat + o.fat, fibre + o.fibre,
        sugar + o.sugar, satFat + o.satFat, cholesterolMg + o.cholesterolMg, sodiumMg + o.sodiumMg,
        potassiumMg + o.potassiumMg, calciumMg + o.calciumMg, ironMg + o.ironMg, vitaminCMg + o.vitaminCMg,
    )

    operator fun times(f: Double) = Nutrients(
        kcal * f, carbs * f, protein * f, fat * f, fibre * f, sugar * f, satFat * f,
        cholesterolMg * f, sodiumMg * f, potassiumMg * f, calciumMg * f, ironMg * f, vitaminCMg * f,
    )

    companion object {
        val ZERO = Nutrients()
    }
}

/** A named portion, e.g. "chapati" = 36 g. For foods with cooking methods, grams are RAW weight. */
data class Serving(val label: String, val grams: Double)

/**
 * A cooking method for a raw ingredient.
 * yieldFactor = cooked weight ÷ raw weight (grilled chicken ≈ 0.72, boiled rice ≈ 2.6).
 * addedFatPer100gRaw = oil/ghee absorbed, in grams per 100 g of raw food.
 */
data class Preparation(val label: String, val yieldFactor: Double, val addedFatPer100gRaw: Double)

/** Where a food comes from; affects badges and what the user may edit. */
enum class FoodKind { DATABASE, CUSTOM, RECIPE, EDITED }

/** A food from any data source. Nutrients are always per 100 g (raw weight if it has preparations). */
data class FoodItem(
    val id: String,          // namespaced: "indb:ASC096", "base:egg_whole", "custom:12", "recipe:3"
    val name: String,
    val source: String,      // human-readable source name shown in the UI
    val per100g: Nutrients,
    val servings: List<Serving> = emptyList(),
    val warning: String? = null, // data-quality flag, e.g. "fried"
    val preparations: List<Preparation> = emptyList(),
    val kind: FoodKind = FoodKind.DATABASE,
    val gramsKnown: Boolean = true, // false for custom foods entered "per portion" without a weight
) {
    fun nutrientsFor(grams: Double): Nutrients = per100g * (grams / 100.0)
}

enum class MealType(val label: String, val emoji: String) {
    BREAKFAST("Breakfast", "🍳"),
    LUNCH("Lunch", "🍛"),
    SNACKS("Snacks", "🍎"),
    DINNER("Dinner", "🍽️");

    companion object {
        fun forHour(hour: Int): MealType = when (hour) {
            in 4..10 -> BREAKFAST
            in 11..15 -> LUNCH
            in 16..18 -> SNACKS
            else -> DINNER
        }

        fun parse(s: String?): MealType = entries.firstOrNull { it.name == s } ?: SNACKS
    }
}

/**
 * One thing a user ate. Stores a SNAPSHOT of the nutrients, so history never changes
 * when the food database is updated or replaced.
 */
data class LogEntry(
    val id: Long,
    val date: String,        // yyyy-MM-dd
    val meal: MealType,
    val foodId: String?,
    val name: String,
    val source: String,
    val quantity: Double,
    val unitLabel: String,   // e.g. "chapati" or "g"
    val grams: Double,       // as weighed by the user (see weighedCooked)
    val nutrients: Nutrients,
    val prepLabel: String? = null,
    val weighedCooked: Boolean = false,
)

/** One day's body record for a profile. Any field may be missing. */
data class BodyEntry(
    val date: String,
    val weightKg: Double? = null,
    val waistCm: Double? = null,
    val neckCm: Double? = null,
    val hipCm: Double? = null,
    val measuredBodyFatPct: Double? = null, // from DEXA, smart scale, calipers...
)

enum class Sex(val label: String) { MALE("Male"), FEMALE("Female") }

enum class ActivityLevel(val label: String, val description: String, val factor: Double) {
    SEDENTARY("Desk job", "Mostly sitting, little exercise", 1.2),
    LIGHT("Lightly active", "Light exercise 1–3 days a week", 1.375),
    MODERATE("Moderately active", "Gym or sport 3–5 days a week", 1.55),
    VERY("Very active", "Hard training 6–7 days a week", 1.725),
    EXTRA("Extremely active", "Physical job plus daily training", 1.9),
}

enum class Goal(val label: String, val description: String, val kcalDelta: Int) {
    LOSE("Lose fat", "About 0.5 kg per week", -500),
    LOSE_SLOW("Lose fat slowly", "About 0.25 kg per week", -250),
    MAINTAIN("Maintain", "Stay at your current weight", 0),
    GAIN("Build muscle", "Lean bulk, small surplus", 300),
}

/** Body details used by the calculators. */
data class UserProfile(
    val name: String,
    val sex: Sex,
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val activity: ActivityLevel,
    val goal: Goal,
)

/** What a user aims for each day. Custom flags mean "user overrode the recommendation". */
data class Targets(
    val kcal: Int,
    val protein: Int,
    val kcalCustom: Boolean = false,
    val proteinCustom: Boolean = false,
    val targetWeightKg: Double? = null,
)

/** A user of the app: details + targets. Each profile's data is stored separately. */
data class Profile(
    val id: Long,
    val details: UserProfile,
    val targets: Targets,
)

/** Targets derived from calories + protein. */
data class MacroTargets(val carbs: Int, val fat: Int, val fibre: Int, val sugarMax: Int)

/** A user-created food, or an edited copy of a database food (overridesId set). */
data class CustomFood(
    val id: Long,
    val name: String,
    val servingLabel: String,
    val servingGrams: Double?,    // null = weight unknown, log by portion only
    val perServing: Nutrients,
    val overridesId: String? = null,
)

data class RecipeIngredient(
    val foodId: String?,
    val name: String,
    val grams: Double,
    val nutrients: Nutrients,     // snapshot for this amount
)

/** Home recipe: ingredients ÷ servings. cookedWeightG lets the user log by cooked grams too. */
data class Recipe(
    val id: Long,
    val name: String,
    val servings: Int,
    val cookedWeightG: Double?,
    val ingredients: List<RecipeIngredient>,
) {
    val total: Nutrients get() = ingredients.fold(Nutrients.ZERO) { acc, i -> acc + i.nutrients }
    val rawWeightG: Double get() = ingredients.sumOf { it.grams }
}

/** Remembers how a profile last logged a food: drives "recent" and "remember last portion". */
data class FoodUsage(
    val foodId: String,
    val lastQuantity: Double,
    val lastUnit: String,
    val lastPrep: String?,
    val lastWeighedCooked: Boolean,
    val lastUsed: Long,
    val useCount: Int,
)
