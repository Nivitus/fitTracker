package com.nivitus.fittrack

import com.nivitus.fittrack.data.backup.BackupCodec
import com.nivitus.fittrack.data.backup.BackupData
import com.nivitus.fittrack.data.db.BodyEntryEntity
import com.nivitus.fittrack.data.db.CustomFoodEntity
import com.nivitus.fittrack.data.db.FavoriteEntity
import com.nivitus.fittrack.data.db.FoodUsageEntity
import com.nivitus.fittrack.data.db.LogEntryEntity
import com.nivitus.fittrack.data.db.ProfileEntity
import com.nivitus.fittrack.data.db.RecipeEntity
import com.nivitus.fittrack.data.db.RecipeIngredientEntity
import com.nivitus.fittrack.data.model.Nutrients
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCodecTest {

    private fun profile(id: Long, name: String) = ProfileEntity(
        id, name, "MALE", 30, 180.0, 80.0, "MODERATE", "LOSE", 2260, 128,
        kcalCustom = false, proteinCustom = false, targetWeightKg = if (id == 1L) 75.0 else null, createdAt = id,
    )

    private val data = BackupData(
        profiles = listOf(profile(1, "Maria"), profile(2, "Guest")),
        log = listOf(
            LogEntryEntity(10, 1, "2026-12-10", "LUNCH", "indb:ASC096", "Chapati", "INDB", 2.0, "chapati", 72.0,
                null, false, Nutrients(kcal = 146.0, protein = 4.2)),
            LogEntryEntity(11, 2, "2026-12-10", "DINNER", null, "Soup", "Custom", 1.0, "serving", 0.0,
                "Boiled", true, Nutrients(kcal = 90.0)),
        ),
        body = listOf(BodyEntryEntity(1, "2026-12-10", 80.0, 90.0, null, null, null)),
        customFoods = listOf(CustomFoodEntity(5, "Protein bar", "bar", 60.0, Nutrients(kcal = 220.0), null, 1)),
        recipes = listOf(RecipeEntity(3, "Chicken curry", 4, 1200.0, 1)),
        ingredients = listOf(RecipeIngredientEntity(7, 3, 0, "base:chicken_breast_skinless", "Chicken", 500.0, Nutrients(kcal = 600.0))),
        favorites = listOf(FavoriteEntity(1, "custom:5", 1)),
        usage = listOf(FoodUsageEntity(2, "indb:ASC096", 2.0, "chapati", null, false, 5, 3)),
    )

    @Test
    fun roundTrip_preservesEverything() {
        val decoded = BackupCodec.decode(BackupCodec.encode(data, createdAt = 42))
        assertEquals(data, decoded)
    }

    @Test
    fun profilesStaySeparate_afterRoundTrip() {
        val decoded = BackupCodec.decode(BackupCodec.encode(data, createdAt = 42))
        assertEquals(listOf("Chapati"), decoded.log.filter { it.profileId == 1L }.map { it.name })
        assertEquals(listOf("Soup"), decoded.log.filter { it.profileId == 2L }.map { it.name })
    }

    @Test
    fun rejectsOtherFiles() {
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode("{\"hello\": 1}") }
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode("not json") }
    }
}
