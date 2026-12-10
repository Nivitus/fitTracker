package com.nivitus.fittrack

import com.nivitus.fittrack.data.model.Sex
import com.nivitus.fittrack.domain.BodyFatCalculator
import com.nivitus.fittrack.domain.BodyFatCalculator.Method
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BodyFatCalculatorTest {

    @Test
    fun bmi_isWeightOverHeightSquared() {
        assertEquals(24.69, BodyFatCalculator.bmi(80.0, 180.0), 0.01)
    }

    @Test
    fun deurenberg_adultMale() {
        // 1.2*24.69 + 0.23*30 - 10.8 - 5.4 = 20.33
        assertEquals(20.33, BodyFatCalculator.deurenberg(24.6914, 30, Sex.MALE), 0.01)
    }

    @Test
    fun rfm_maleAndFemale() {
        assertEquals(24.0, BodyFatCalculator.rfm(180.0, 90.0, Sex.MALE), 0.001)
        assertEquals(36.0, BodyFatCalculator.rfm(160.0, 80.0, Sex.FEMALE), 0.001)
    }

    @Test
    fun navy_maleAndFemale() {
        assertEquals(19.81, BodyFatCalculator.navy(Sex.MALE, 180.0, 90.0, 38.0, null)!!, 0.01)
        assertEquals(30.81, BodyFatCalculator.navy(Sex.FEMALE, 160.0, 75.0, 33.0, 100.0)!!, 0.01)
    }

    @Test
    fun navy_invalidInputs_returnNull() {
        assertNull(BodyFatCalculator.navy(Sex.MALE, 180.0, 35.0, 38.0, null)) // waist < neck
        assertNull(BodyFatCalculator.navy(Sex.FEMALE, 160.0, 75.0, 33.0, null)) // women need hip
    }

    @Test
    fun best_prefersMeasured_thenWaist_thenBmi() {
        val measured = BodyFatCalculator.best(Sex.MALE, 30, 180.0, 80.0, 90.0, null, null, 18.0)!!
        assertEquals(Method.MEASURED, measured.method)
        val waist = BodyFatCalculator.best(Sex.MALE, 30, 180.0, 80.0, 90.0, null, null, null)!!
        assertEquals(Method.RFM, waist.method)
        assertEquals(24.0, waist.percent, 0.001)
        val bmiOnly = BodyFatCalculator.best(Sex.MALE, 30, 180.0, 80.0, null, null, null, null)!!
        assertEquals(Method.BMI, bmiOnly.method)
        assertNull(BodyFatCalculator.best(Sex.MALE, 30, 180.0, null, null, null, null, null))
    }

    @Test
    fun fatAndLeanMass() {
        val r = BodyFatCalculator.Result(25.0, Method.RFM)
        assertEquals(20.0, r.fatMassKg(80.0), 0.001)
        assertEquals(60.0, r.leanMassKg(80.0), 0.001)
    }

    @Test
    fun categories() {
        assertEquals("Fit", BodyFatCalculator.category(15.0, Sex.MALE))
        assertEquals("Average", BodyFatCalculator.category(28.0, Sex.FEMALE))
        assertEquals("Overweight", BodyFatCalculator.bmiCategory(27.0))
    }
}
