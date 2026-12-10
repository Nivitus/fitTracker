package com.nivitus.fittrack

import com.nivitus.fittrack.data.model.Nutrients
import com.nivitus.fittrack.domain.Trends
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TrendsTest {
    private val today = LocalDate.of(2026, 12, 10)

    @Test
    fun movingAverage_usesTrailingCalendarWindow() {
        val pts = listOf(
            today.minusDays(8) to 82.0, // outside the window of the last point
            today.minusDays(2) to 80.0,
            today to 79.0,
        )
        val avg = Trends.movingAverage(pts, 7)
        assertEquals(82.0, avg[0].second, 0.001)
        assertEquals(79.5, avg[2].second, 0.001)
    }

    @Test
    fun weeklyWeightChange_comparesWeeklyAverages() {
        val pts = listOf(today.minusDays(10) to 81.0, today.minusDays(8) to 80.0, today.minusDays(1) to 79.0, today to 79.0)
        assertEquals(-1.5, Trends.weeklyWeightChange(pts, today)!!, 0.001)
        assertNull(Trends.weeklyWeightChange(listOf(today to 79.0), today))
    }

    @Test
    fun weeklySummary_countsOnlyLoggedDays() {
        val days = listOf(
            Nutrients(kcal = 2000.0, protein = 130.0),
            Nutrients(),                                // not logged
            Nutrients(kcal = 2400.0, protein = 100.0),
        )
        val s = Trends.weeklySummary(days, kcalTarget = 2200, proteinTarget = 120, tdee = 2500.0,
            weights = emptyList(), today = today)
        assertEquals(2, s.daysLogged)
        assertEquals(2200.0, s.avgKcal!!, 0.001)
        assertEquals(1, s.proteinGoalDays)
        assertEquals(1, s.daysWithinCalories)
        assertEquals(-600.0, s.estimatedBalanceKcal!!, 0.001) // (2000-2500)+(2400-2500)
        assertEquals(-600.0 / 7700.0, s.estimatedFatKg!!, 1e-9)
    }
}
