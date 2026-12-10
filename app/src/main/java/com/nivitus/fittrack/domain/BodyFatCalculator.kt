package com.nivitus.fittrack.domain

import com.nivitus.fittrack.data.model.Sex
import kotlin.math.log10

/**
 * Body fat % ESTIMATES. None of these measure body fat; each predicts it from body size.
 * Typical error is roughly ±3–5 percentage points against DXA.
 *
 * Priority (best available wins):
 *  1. MEASURED: user-entered value from DEXA, smart scale or calipers.
 *  2. RFM, Relative Fat Mass (Woolcott & Bergman 2018): height + waist. Validated against DXA,
 *     more accurate than BMI-based estimates.
 *  3. NAVY (Hodgdon & Beckett 1984): height + neck + waist (+ hip for women). Shown as a
 *     second opinion when neck is available.
 *  4. BMI-based (Deurenberg 1991): BMI + age + sex. Weakest; known to UNDERESTIMATE body fat
 *     in South Asians by roughly 3–5 points at the same BMI.
 */
object BodyFatCalculator {

    enum class Method(val label: String, val short: String, val isEstimate: Boolean) {
        MEASURED("Measured (your entry)", "Measured", false),
        RFM("Relative Fat Mass (height + waist)", "Waist-based estimate", true),
        NAVY("US Navy formula (neck + waist)", "Navy estimate", true),
        BMI("BMI-based (Deurenberg)", "BMI-based estimate", true),
    }

    data class Result(val percent: Double, val method: Method) {
        fun fatMassKg(weightKg: Double) = weightKg * percent / 100.0
        fun leanMassKg(weightKg: Double) = weightKg - fatMassKg(weightKg)
    }

    fun bmi(weightKg: Double, heightCm: Double): Double {
        val m = heightCm / 100.0
        return weightKg / (m * m)
    }

    /** Deurenberg et al. 1991, adults: BF% = 1.20·BMI + 0.23·age − 10.8·sex − 5.4 (male = 1). SEE ≈ 4.1%. */
    fun deurenberg(bmi: Double, age: Int, sex: Sex): Double =
        1.20 * bmi + 0.23 * age - 10.8 * (if (sex == Sex.MALE) 1 else 0) - 5.4

    /** Woolcott & Bergman 2018: RFM = 64 − 20·(height/waist) + 12·sex (female = 1). */
    fun rfm(heightCm: Double, waistCm: Double, sex: Sex): Double =
        64 - 20 * (heightCm / waistCm) + 12 * (if (sex == Sex.FEMALE) 1 else 0)

    /** US Navy circumference equations (metric). Returns null when the measurements are invalid. */
    fun navy(sex: Sex, heightCm: Double, waistCm: Double, neckCm: Double, hipCm: Double?): Double? {
        if (sex == Sex.MALE) {
            val d = waistCm - neckCm
            if (d <= 0) return null
            return 495 / (1.0324 - 0.19077 * log10(d) + 0.15456 * log10(heightCm)) - 450
        }
        val hip = hipCm ?: return null
        val d = waistCm + hip - neckCm
        if (d <= 0) return null
        return 495 / (1.29579 - 0.35004 * log10(d) + 0.22100 * log10(heightCm)) - 450
    }

    /** Best available value for one day's data. */
    fun best(
        sex: Sex, age: Int, heightCm: Double, weightKg: Double?,
        waistCm: Double?, neckCm: Double?, hipCm: Double?, measuredPct: Double?,
    ): Result? {
        measuredPct?.let { return Result(it, Method.MEASURED) }
        if (waistCm != null && waistCm > 0) return Result(clamp(rfm(heightCm, waistCm, sex)), Method.RFM)
        if (weightKg != null && weightKg > 0) {
            return Result(clamp(deurenberg(bmi(weightKg, heightCm), age, sex)), Method.BMI)
        }
        return null
    }

    /** All estimates we can compute, for the "how is this calculated" breakdown. */
    fun all(
        sex: Sex, age: Int, heightCm: Double, weightKg: Double?,
        waistCm: Double?, neckCm: Double?, hipCm: Double?, measuredPct: Double?,
    ): List<Result> = buildList {
        measuredPct?.let { add(Result(it, Method.MEASURED)) }
        if (waistCm != null && waistCm > 0) {
            add(Result(clamp(rfm(heightCm, waistCm, sex)), Method.RFM))
            if (neckCm != null && neckCm > 0) {
                navy(sex, heightCm, waistCm, neckCm, hipCm)?.let { add(Result(clamp(it), Method.NAVY)) }
            }
        }
        if (weightKg != null && weightKg > 0) {
            add(Result(clamp(deurenberg(bmi(weightKg, heightCm), age, sex)), Method.BMI))
        }
    }

    /** General categories (American Council on Exercise). Indicative only. */
    fun category(percent: Double, sex: Sex): String {
        val bands = if (sex == Sex.MALE) listOf(6.0 to "Essential fat", 14.0 to "Athletic", 18.0 to "Fit", 25.0 to "Average")
        else listOf(14.0 to "Essential fat", 21.0 to "Athletic", 25.0 to "Fit", 32.0 to "Average")
        return bands.firstOrNull { percent < it.first }?.second ?: "Above average"
    }

    /** WHO BMI classes, with the lower Asian cut-offs (23 / 25) noted in the UI. */
    fun bmiCategory(bmi: Double): String = when {
        bmi < 18.5 -> "Underweight"
        bmi < 25.0 -> "Normal"
        bmi < 30.0 -> "Overweight"
        else -> "Obese"
    }

    private fun clamp(p: Double) = p.coerceIn(2.0, 70.0)
}
