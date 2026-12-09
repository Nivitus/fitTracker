package com.nivitus.fittrack

import com.nivitus.fittrack.data.model.ActivityLevel
import com.nivitus.fittrack.data.model.Goal
import com.nivitus.fittrack.data.model.Sex
import com.nivitus.fittrack.data.model.UserProfile
import com.nivitus.fittrack.domain.CalorieCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalorieCalculatorTest {

    private fun profile(
        sex: Sex = Sex.MALE, age: Int = 30, height: Double = 180.0, weight: Double = 80.0,
        activity: ActivityLevel = ActivityLevel.MODERATE, goal: Goal = Goal.LOSE,
    ) = UserProfile("Test", sex, age, height, weight, activity, goal)

    @Test
    fun bmr_matchesMifflinStJeor_male() {
        // 10*80 + 6.25*180 - 5*30 + 5 = 1780
        assertEquals(1780.0, CalorieCalculator.bmr(profile()), 0.001)
    }

    @Test
    fun bmr_matchesMifflinStJeor_female() {
        // 10*55 + 6.25*160 - 5*25 - 161 = 1264
        assertEquals(1264.0, CalorieCalculator.bmr(profile(Sex.FEMALE, 25, 160.0, 55.0)), 0.001)
    }

    @Test
    fun target_appliesActivityAndGoal_roundedTo10() {
        // 1780 * 1.55 = 2759 ; -500 = 2259 -> 2260
        val b = CalorieCalculator.breakdown(profile())
        assertEquals(2260, b.recommendedKcal)
        assertFalse(b.hitSafetyFloor)
    }

    @Test
    fun target_neverBelowSafetyFloor() {
        // 1264 * 1.2 = 1516.8 ; -500 = 1016.8 -> floored to 1200
        val b = CalorieCalculator.breakdown(
            profile(Sex.FEMALE, 25, 160.0, 55.0, ActivityLevel.SEDENTARY, Goal.LOSE)
        )
        assertEquals(CalorieCalculator.MIN_KCAL_FEMALE, b.recommendedKcal)
        assertTrue(b.hitSafetyFloor)
    }

    @Test
    fun under18_noDeficitApplied() {
        val b = CalorieCalculator.breakdown(profile(age = 16, goal = Goal.LOSE))
        assertEquals(0, b.goalDelta)
        assertTrue(b.deficitSkippedForAge)
    }

    @Test
    fun protein_isPerKg_butCappedByCalories() {
        assertEquals(128, CalorieCalculator.proteinTarget(80.0, 2500)) // 80 * 1.6
        assertEquals(105, CalorieCalculator.proteinTarget(150.0, 1200)) // capped at 35% of 1200 kcal
    }

    @Test
    fun macros_addUpToCalories() {
        val kcal = 2200
        val protein = 128
        val m = CalorieCalculator.macros(kcal, protein)
        val total = protein * 4 + m.carbs * 4 + m.fat * 9
        assertTrue("macros should sum to ~kcal, got $total", kotlin.math.abs(total - kcal) <= 10)
    }
}
