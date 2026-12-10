package com.nivitus.fittrack.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.nivitus.fittrack.data.model.Nutrients

/*
 * Database tables. Everything personal is keyed by profileId and deleted with the profile
 * (ForeignKey CASCADE). Custom foods and recipes are shared by all profiles on the phone.
 * Enums are stored as their names (String) so renaming a label never breaks old data.
 */

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sex: String,
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val activity: String,
    val goal: String,
    val kcalTarget: Int,
    val proteinTarget: Int,
    val kcalCustom: Boolean,
    val proteinCustom: Boolean,
    val targetWeightKg: Double?,
    val createdAt: Long,
)

@Entity(
    tableName = "log_entries",
    indices = [Index(value = ["profileId", "date"])],
    foreignKeys = [ForeignKey(
        entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class LogEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val date: String,
    val meal: String,
    val foodId: String?,
    val name: String,
    val source: String,
    val quantity: Double,
    val unitLabel: String,
    val grams: Double,
    val prepLabel: String?,
    val weighedCooked: Boolean,
    @Embedded(prefix = "n_") val nutrients: Nutrients,
)

@Entity(
    tableName = "body_entries",
    primaryKeys = ["profileId", "date"],
    foreignKeys = [ForeignKey(
        entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class BodyEntryEntity(
    val profileId: Long,
    val date: String,
    val weightKg: Double?,
    val waistCm: Double?,
    val neckCm: Double?,
    val hipCm: Double?,
    val measuredBodyFatPct: Double?,
)

@Entity(tableName = "custom_foods", indices = [Index(value = ["overridesId"])])
data class CustomFoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val servingLabel: String,
    val servingGrams: Double?,
    @Embedded(prefix = "n_") val perServing: Nutrients,
    val overridesId: String?,
    val createdAt: Long,
)

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val servings: Int,
    val cookedWeightG: Double?,
    val createdAt: Long,
)

@Entity(
    tableName = "recipe_ingredients",
    indices = [Index(value = ["recipeId"])],
    foreignKeys = [ForeignKey(
        entity = RecipeEntity::class, parentColumns = ["id"], childColumns = ["recipeId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class RecipeIngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val position: Int,
    val foodId: String?,
    val name: String,
    val grams: Double,
    @Embedded(prefix = "n_") val nutrients: Nutrients,
)

data class RecipeWithIngredients(
    @Embedded val recipe: RecipeEntity,
    @Relation(parentColumn = "id", entityColumn = "recipeId")
    val ingredients: List<RecipeIngredientEntity>,
)

@Entity(
    tableName = "favorites",
    primaryKeys = ["profileId", "foodId"],
    foreignKeys = [ForeignKey(
        entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class FavoriteEntity(
    val profileId: Long,
    val foodId: String,
    val createdAt: Long,
)

@Entity(
    tableName = "food_usage",
    primaryKeys = ["profileId", "foodId"],
    foreignKeys = [ForeignKey(
        entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class FoodUsageEntity(
    val profileId: Long,
    val foodId: String,
    val lastQuantity: Double,
    val lastUnit: String,
    val lastPrep: String?,
    val lastWeighedCooked: Boolean,
    val lastUsed: Long,
    val useCount: Int,
)
