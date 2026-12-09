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

/** A named portion, e.g. "chapati" = 36 g. */
data class Serving(val label: String, val grams: Double)

/** A food from any data source. Nutrients are always per 100 g so sources are interchangeable. */
data class FoodItem(
    val id: String,          // namespaced by source, e.g. "indb:ASC096", "basic:003"
    val name: String,
    val source: String,      // human-readable source name shown in the UI
    val per100g: Nutrients,
    val servings: List<Serving> = emptyList(),
    val warning: String? = null, // data-quality flag, e.g. "fried"
) {
    fun nutrientsFor(grams: Double): Nutrients = per100g * (grams / 100.0)
}

enum class MealType(val label: String, val emoji: String) {
    BREAKFAST("Breakfast", "🍳"),
    LUNCH("Lunch", "🍛"),
    SNACKS("Snacks", "🍎"),
    DINNER("Dinner", "🍽️");

    companion object {
        /** Sensible default meal for the current hour. */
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
 * One thing the user ate. Stores a SNAPSHOT of the nutrients, so history never changes
 * when the food database is updated or replaced.
 */
data class LogEntry(
    val id: Long,
    val date: String,        // yyyy-MM-dd
    val meal: MealType,
    val foodId: String?,     // null for custom foods
    val name: String,
    val source: String,
    val quantity: Double,    // e.g. 2.0
    val unitLabel: String,   // e.g. "chapati" or "g"
    val grams: Double,
    val nutrients: Nutrients,
)

data class WeightEntry(val date: String, val kg: Double)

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

data class UserProfile(
    val name: String,
    val sex: Sex,
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val activity: ActivityLevel,
    val goal: Goal,
)

/** What the user aims for each day. Custom flags mean "user overrode the recommendation". */
data class Targets(
    val kcal: Int,
    val protein: Int,
    val kcalCustom: Boolean = false,
    val proteinCustom: Boolean = false,
    val targetWeightKg: Double? = null,
)

/** Targets derived from calories + protein. */
data class MacroTargets(val carbs: Int, val fat: Int, val fibre: Int, val sugarMax: Int)
