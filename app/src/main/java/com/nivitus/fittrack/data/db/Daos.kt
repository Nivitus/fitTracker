package com.nivitus.fittrack.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY createdAt")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY createdAt")
    suspend fun all(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun get(id: Long): ProfileEntity?

    @Insert
    suspend fun insert(profile: ProfileEntity): Long

    @Insert
    suspend fun insertAll(profiles: List<ProfileEntity>)

    @Update
    suspend fun update(profile: ProfileEntity)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface LogDao {
    @Query("SELECT * FROM log_entries WHERE profileId = :profileId ORDER BY date, id")
    fun observe(profileId: Long): Flow<List<LogEntryEntity>>

    @Query("SELECT * FROM log_entries ORDER BY id")
    suspend fun all(): List<LogEntryEntity>

    @Insert
    suspend fun insert(entry: LogEntryEntity): Long

    @Insert
    suspend fun insertAll(entries: List<LogEntryEntity>)

    @Query("DELETE FROM log_entries WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface BodyDao {
    @Query("SELECT * FROM body_entries WHERE profileId = :profileId ORDER BY date")
    fun observe(profileId: Long): Flow<List<BodyEntryEntity>>

    @Query("SELECT * FROM body_entries WHERE profileId = :profileId AND date = :date")
    suspend fun get(profileId: Long, date: String): BodyEntryEntity?

    @Query("SELECT * FROM body_entries ORDER BY profileId, date")
    suspend fun all(): List<BodyEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: BodyEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<BodyEntryEntity>)

    @Query("DELETE FROM body_entries WHERE profileId = :profileId AND date = :date")
    suspend fun delete(profileId: Long, date: String)
}

@Dao
interface FoodDao {
    // ----- Custom foods & edited values (shared by all profiles) -----
    @Query("SELECT * FROM custom_foods ORDER BY name")
    fun observeCustomFoods(): Flow<List<CustomFoodEntity>>

    @Query("SELECT * FROM custom_foods ORDER BY id")
    suspend fun allCustomFoods(): List<CustomFoodEntity>

    @Query("SELECT * FROM custom_foods WHERE overridesId = :foodId LIMIT 1")
    suspend fun overrideFor(foodId: String): CustomFoodEntity?

    @Insert
    suspend fun insertCustomFood(food: CustomFoodEntity): Long

    @Insert
    suspend fun insertCustomFoods(foods: List<CustomFoodEntity>)

    @Update
    suspend fun updateCustomFood(food: CustomFoodEntity)

    @Query("DELETE FROM custom_foods WHERE id = :id")
    suspend fun deleteCustomFood(id: Long)

    // ----- Recipes (shared) -----
    @Transaction
    @Query("SELECT * FROM recipes ORDER BY name")
    fun observeRecipes(): Flow<List<RecipeWithIngredients>>

    @Query("SELECT * FROM recipes ORDER BY id")
    suspend fun allRecipes(): List<RecipeEntity>

    @Query("SELECT * FROM recipe_ingredients ORDER BY recipeId, position")
    suspend fun allIngredients(): List<RecipeIngredientEntity>

    @Insert
    suspend fun insertRecipe(recipe: RecipeEntity): Long

    @Insert
    suspend fun insertRecipes(recipes: List<RecipeEntity>)

    @Update
    suspend fun updateRecipe(recipe: RecipeEntity)

    @Query("DELETE FROM recipes WHERE id = :id")
    suspend fun deleteRecipe(id: Long)

    @Insert
    suspend fun insertIngredients(ingredients: List<RecipeIngredientEntity>)

    @Query("DELETE FROM recipe_ingredients WHERE recipeId = :recipeId")
    suspend fun deleteIngredients(recipeId: Long)

    // ----- Favourites (per profile) -----
    @Query("SELECT * FROM favorites WHERE profileId = :profileId ORDER BY createdAt DESC")
    fun observeFavorites(profileId: Long): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites")
    suspend fun allFavorites(): List<FavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFavorite(favorite: FavoriteEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFavorites(favorites: List<FavoriteEntity>)

    @Query("DELETE FROM favorites WHERE profileId = :profileId AND foodId = :foodId")
    suspend fun deleteFavorite(profileId: Long, foodId: String)

    // ----- Usage: recent foods + remembered portions (per profile) -----
    @Query("SELECT * FROM food_usage WHERE profileId = :profileId ORDER BY lastUsed DESC")
    fun observeUsage(profileId: Long): Flow<List<FoodUsageEntity>>

    @Query("SELECT * FROM food_usage")
    suspend fun allUsage(): List<FoodUsageEntity>

    @Query("SELECT * FROM food_usage WHERE profileId = :profileId AND foodId = :foodId")
    suspend fun usage(profileId: Long, foodId: String): FoodUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsage(usage: FoodUsageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsages(usages: List<FoodUsageEntity>)
}
