package com.nivitus.fittrack.domain

import com.nivitus.fittrack.data.model.Nutrients
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Trend and summary maths. Pure functions, unit-tested.
 */
object Trends {

    /**
     * 7-day energy content of fat tissue. ~7,700 kcal/kg (3,500 kcal/lb, Wishnofsky's rule) is a fair
     * figure for the ENERGY STORED in adipose tissue, but a poor predictor of actual weight change:
     * metabolism adapts, early losses are water/glycogen, and some lean mass is lost too.
     * We only use it to label an energy deficit as "≈ x kg of fat", never as a forecast.
     */
    const val KCAL_PER_KG_FAT = 7700.0

    /**
     * Trailing moving average over calendar days (gaps allowed).
     * For each point, averages all values in the [date - window + 1, date] range.
     */
    fun movingAverage(points: List<Pair<LocalDate, Double>>, windowDays: Long = 7): List<Pair<LocalDate, Double>> {
        val sorted = points.sortedBy { it.first }
        return sorted.map { (d, _) ->
            val inWindow = sorted.filter { (x, _) ->
                val diff = ChronoUnit.DAYS.between(x, d)
                diff in 0 until windowDays
            }
            d to inWindow.map { it.second }.average()
        }
    }

    data class WeeklySummary(
        val daysLogged: Int,
        val avgKcal: Double?,
        val avgProtein: Double?,
        val proteinGoalDays: Int,
        val daysWithinCalories: Int,
        val estimatedBalanceKcal: Double?, // intake − expenditure over logged days (negative = deficit)
        val estimatedFatKg: Double?,       // balance / 7700 — rough
        val weightChangeKg: Double?,       // 7-day average now vs 7 days earlier
    )

    /**
     * @param days the 7 days' nutrient totals (oldest first); days with 0 kcal count as "not logged".
     * @param tdee estimated daily expenditure (BMR × activity).
     */
    fun weeklySummary(
        days: List<Nutrients>,
        kcalTarget: Int,
        proteinTarget: Int,
        tdee: Double?,
        weights: List<Pair<LocalDate, Double>>,
        today: LocalDate,
    ): WeeklySummary {
        val logged = days.filter { it.kcal > 0 }
        val balance = if (tdee != null && logged.isNotEmpty()) logged.sumOf { it.kcal - tdee } else null
        return WeeklySummary(
            daysLogged = logged.size,
            avgKcal = logged.takeIf { it.isNotEmpty() }?.map { it.kcal }?.average(),
            avgProtein = logged.takeIf { it.isNotEmpty() }?.map { it.protein }?.average(),
            proteinGoalDays = logged.count { it.protein >= proteinTarget },
            daysWithinCalories = logged.count { it.kcal <= kcalTarget * 1.05 },
            estimatedBalanceKcal = balance,
            estimatedFatKg = balance?.let { it / KCAL_PER_KG_FAT },
            weightChangeKg = weeklyWeightChange(weights, today),
        )
    }

    /** Average of the last 7 days minus average of the 7 days before. Null if either week is empty. */
    fun weeklyWeightChange(weights: List<Pair<LocalDate, Double>>, today: LocalDate): Double? {
        fun avgBetween(fromDaysAgo: Long, toDaysAgo: Long): Double? {
            val xs = weights.filter { (d, _) ->
                val ago = ChronoUnit.DAYS.between(d, today)
                ago in toDaysAgo..fromDaysAgo
            }.map { it.second }
            return if (xs.isEmpty()) null else xs.average()
        }
        val thisWeek = avgBetween(6, 0) ?: return null
        val lastWeek = avgBetween(13, 7) ?: return null
        return thisWeek - lastWeek
    }
}
