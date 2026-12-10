package com.nivitus.fittrack

import com.nivitus.fittrack.data.model.ActivityLevel
import com.nivitus.fittrack.data.model.BodyEntry
import com.nivitus.fittrack.data.model.Goal
import com.nivitus.fittrack.data.model.Sex
import com.nivitus.fittrack.data.model.UserProfile
import com.nivitus.fittrack.domain.BodyComposition
import com.nivitus.fittrack.domain.BodyFatCalculator.Method
import org.junit.Assert.assertEquals
import org.junit.Test

class BodyCompositionTest {
    private val me = UserProfile("Test", Sex.MALE, 30, 180.0, 82.0, ActivityLevel.MODERATE, Goal.LOSE)

    @Test
    fun noEntries_usesProfileWeight_andBmi() {
        val s = BodyComposition.current(me, emptyList())
        assertEquals(Method.BMI, s.result.method)
        assertEquals(82.0, s.weightKg, 0.001)
    }

    @Test
    fun waistFromLastWeek_stillUsed_withTodaysWeight() {
        val entries = listOf(
            BodyEntry("2026-12-01", weightKg = 81.0, waistCm = 90.0),
            BodyEntry("2026-12-08", weightKg = 80.0),
        )
        val s = BodyComposition.current(me, entries)
        assertEquals(Method.RFM, s.result.method)
        assertEquals(24.0, s.result.percent, 0.001)
        assertEquals(80.0, s.weightKg, 0.001)
        assertEquals(19.2, s.fatMassKg, 0.001) // 80 * 24%
    }

    @Test
    fun newerWaist_beatsOlderMeasurement() {
        val entries = listOf(
            BodyEntry("2026-12-01", measuredBodyFatPct = 20.0),
            BodyEntry("2026-12-05", waistCm = 90.0),
        )
        assertEquals(Method.RFM, BodyComposition.current(me, entries).result.method)
        val newer = entries + BodyEntry("2026-12-09", measuredBodyFatPct = 21.0)
        val s = BodyComposition.current(me, newer)
        assertEquals(Method.MEASURED, s.result.method)
        assertEquals(21.0, s.result.percent, 0.001)
    }

    @Test
    fun series_neverMixesMethods() {
        val entries = listOf(
            BodyEntry("2026-12-01", weightKg = 82.0),
            BodyEntry("2026-12-03", weightKg = 81.5, waistCm = 92.0),
            BodyEntry("2026-12-07", weightKg = 81.0, waistCm = 90.0),
        )
        val s = BodyComposition.series(me, entries)
        assertEquals(Method.RFM, s.method)
        assertEquals(listOf("2026-12-03", "2026-12-07"), s.points.map { it.date })
    }

    @Test
    fun series_fallsBackToBmi_withOneWaistEntry() {
        val entries = listOf(BodyEntry("2026-12-01", weightKg = 82.0), BodyEntry("2026-12-03", weightKg = 81.0, waistCm = 90.0))
        val s = BodyComposition.series(me, entries)
        assertEquals(Method.BMI, s.method)
        assertEquals(2, s.points.size)
    }
}
