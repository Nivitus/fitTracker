package com.nivitus.fittrack.domain

import com.nivitus.fittrack.data.model.Goal
import com.nivitus.fittrack.data.model.MacroTargets
import com.nivitus.fittrack.data.model.Sex
import com.nivitus.fittrack.data.model.UserProfile
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Daily calorie estimate using the Mifflin-St Jeor equation (the most widely used BMR formula):
 *   BMR  = 10 × weight(kg) + 6.25 × height(cm) − 5 × age + (5 for men, −161 for women)
 *   TDEE = BMR × activity factor
 *   Target = TDEE + goal adjustment, never below a safety floor.
 * Pure Kotlin with no Android dependencies, so it is unit-tested on the JVM.
 */
object CalorieCalculator {

    const val MIN_KCAL_MALE = 1500
    const val MIN_KCAL_FEMALE = 1200
    const val PROTEIN_G_PER_KG = 1.6       // common guidance for people who train
    const val MAX_PROTEIN_KCAL_SHARE = 0.35
    const val FAT_KCAL_SHARE = 0.25
    const val FIBRE_G_PER_1000_KCAL = 14.0
    const val SUGAR_MAX_KCAL_SHARE = 0.10   // WHO free-sugar guidance

    data class Breakdown(
        val bmr: Double,
        val tdee: Double,
        val goalDelta: Int,
        val recommendedKcal: Int,
        val hitSafetyFloor: Boolean,
        val deficitSkippedForAge: Boolean,
    )

    fun bmr(p: UserProfile): Double =
        10 * p.weightKg + 6.25 * p.heightCm - 5 * p.age + if (p.sex == Sex.MALE) 5 else -161

    fun breakdown(p: UserProfile): Breakdown {
        val bmr = bmr(p)
        val tdee = bmr * p.activity.factor
        // Calorie deficits are not recommended for under-18s without professional guidance.
        val skipDeficit = p.age < 18 && p.goal.kcalDelta < 0
        val delta = if (skipDeficit) 0 else p.goal.kcalDelta
        val raw = tdee + delta
        val floor = if (p.sex == Sex.MALE) MIN_KCAL_MALE else MIN_KCAL_FEMALE
        val target = max(raw, floor.toDouble())
        return Breakdown(
            bmr = bmr,
            tdee = tdee,
            goalDelta = delta,
            recommendedKcal = roundTo10(target),
            hitSafetyFloor = raw < floor,
            deficitSkippedForAge = skipDeficit,
        )
    }

    /** Protein from body weight, capped so it never dominates the calorie budget. */
    fun proteinTarget(weightKg: Double, kcal: Int): Int {
        val byWeight = weightKg * PROTEIN_G_PER_KG
        val cap = kcal * MAX_PROTEIN_KCAL_SHARE / 4.0
        return minOf(byWeight, cap).roundToInt()
    }

    fun macros(kcal: Int, protein: Int): MacroTargets {
        val fat = (kcal * FAT_KCAL_SHARE / 9.0).roundToInt()
        val carbs = max(0, ((kcal - protein * 4 - fat * 9) / 4.0).roundToInt())
        val fibre = (kcal / 1000.0 * FIBRE_G_PER_1000_KCAL).roundToInt()
        val sugarMax = (kcal * SUGAR_MAX_KCAL_SHARE / 4.0).roundToInt()
        return MacroTargets(carbs = carbs, fat = fat, fibre = fibre, sugarMax = sugarMax)
    }

    fun defaultGoalFor(age: Int): Goal = if (age < 18) Goal.MAINTAIN else Goal.LOSE

    private fun roundTo10(x: Double): Int = (x / 10.0).roundToInt() * 10
}
