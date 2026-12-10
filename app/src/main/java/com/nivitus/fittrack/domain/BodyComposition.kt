package com.nivitus.fittrack.domain

import com.nivitus.fittrack.data.model.BodyEntry
import com.nivitus.fittrack.data.model.UserProfile
import com.nivitus.fittrack.domain.BodyFatCalculator.Method
import com.nivitus.fittrack.domain.BodyFatCalculator.Result

/**
 * Body composition over time for one profile. Pure Kotlin, unit-tested.
 *
 * Trend rule: a chart must not mix methods (switching from a BMI estimate to a waist estimate
 * would look like a sudden change in fat). So the trend uses ONE method: measured values if the
 * user has at least two, else waist-based (RFM) if there are two waist entries, else BMI-based.
 */
object BodyComposition {

    data class Snapshot(
        val date: String?,
        val weightKg: Double,
        val result: Result,
        val bmi: Double,
        val allEstimates: List<Result>,
    ) {
        val fatMassKg get() = result.fatMassKg(weightKg)
        val leanMassKg get() = result.leanMassKg(weightKg)
    }

    data class Point(val date: String, val percent: Double, val fatMassKg: Double?)

    data class Series(val method: Method, val points: List<Point>)

    /** Latest weight on record, falling back to the profile's weight. */
    fun latestWeight(profile: UserProfile, entries: List<BodyEntry>): Double =
        entries.filter { it.weightKg != null }.maxByOrNull { it.date }?.weightKg ?: profile.weightKg

    /**
     * Best current estimate. Uses the most recent measurements (within the log) for each input,
     * so a waist measured last week still counts today.
     */
    fun current(profile: UserProfile, entries: List<BodyEntry>): Snapshot {
        val sorted = entries.sortedBy { it.date }
        val weight = latestWeight(profile, sorted)
        val lastWaist = sorted.lastOrNull { it.waistCm != null }
        val lastMeasured = sorted.lastOrNull { it.measuredBodyFatPct != null }
        // A measurement only wins if it's at least as recent as the latest waist measurement.
        val measured = lastMeasured?.takeIf { m -> lastWaist == null || m.date >= lastWaist.date }
        val neck = lastWaist?.let { w -> sorted.lastOrNull { it.neckCm != null && it.date >= w.date } ?: sorted.lastOrNull { it.neckCm != null } }
        val hip = sorted.lastOrNull { it.hipCm != null }
        val args = Args(profile, weight, lastWaist?.waistCm, neck?.neckCm, hip?.hipCm, measured?.measuredBodyFatPct)
        val best = BodyFatCalculator.best(profile.sex, profile.age, profile.heightCm, args.weight, args.waist, args.neck, args.hip, args.measured)
            ?: Result(BodyFatCalculator.deurenberg(BodyFatCalculator.bmi(weight, profile.heightCm), profile.age, profile.sex), Method.BMI)
        val date = when (best.method) {
            Method.MEASURED -> measured?.date
            Method.RFM, Method.NAVY -> lastWaist?.date
            Method.BMI -> sorted.lastOrNull { it.weightKg != null }?.date
        }
        return Snapshot(
            date = date,
            weightKg = weight,
            result = best,
            bmi = BodyFatCalculator.bmi(weight, profile.heightCm),
            allEstimates = BodyFatCalculator.all(profile.sex, profile.age, profile.heightCm, args.weight, args.waist, args.neck, args.hip, args.measured),
        )
    }

    private data class Args(val p: UserProfile, val weight: Double, val waist: Double?, val neck: Double?, val hip: Double?, val measured: Double?)

    /** One consistent series for the trend chart (see rule above). */
    fun series(profile: UserProfile, entries: List<BodyEntry>): Series {
        val sorted = entries.sortedBy { it.date }
        // Weight on or before each date, for fat-mass calculation.
        fun weightOn(date: String): Double? = sorted.lastOrNull { it.date <= date && it.weightKg != null }?.weightKg

        val measured = sorted.filter { it.measuredBodyFatPct != null }
        if (measured.size >= 2) {
            return Series(Method.MEASURED, measured.map { e ->
                val pct = e.measuredBodyFatPct ?: 0.0
                val w = e.weightKg ?: weightOn(e.date)
                Point(e.date, pct, w?.let { it * pct / 100 })
            })
        }
        val waist = sorted.filter { it.waistCm != null }
        if (waist.size >= 2) {
            return Series(Method.RFM, waist.map { e ->
                val pct = BodyFatCalculator.rfm(profile.heightCm, e.waistCm ?: 0.0, profile.sex).coerceIn(2.0, 70.0)
                val w = e.weightKg ?: weightOn(e.date)
                Point(e.date, pct, w?.let { it * pct / 100 })
            })
        }
        val weights = sorted.filter { it.weightKg != null }
        return Series(Method.BMI, weights.map { e ->
            val kg = e.weightKg ?: 0.0
            val pct = BodyFatCalculator.deurenberg(BodyFatCalculator.bmi(kg, profile.heightCm), profile.age, profile.sex)
                .coerceIn(2.0, 70.0)
            Point(e.date, pct, kg * pct / 100)
        })
    }
}
