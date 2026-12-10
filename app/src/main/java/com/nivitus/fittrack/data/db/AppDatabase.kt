package com.nivitus.fittrack.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        LogEntryEntity::class,
        BodyEntryEntity::class,
        CustomFoodEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        FavoriteEntity::class,
        FoodUsageEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profiles(): ProfileDao
    abstract fun log(): LogDao
    abstract fun body(): BodyDao
    abstract fun foods(): FoodDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** One database per app process. Future schema changes need a Migration (version 2, ...). */
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "fittrack.db")
                .build()
                .also { instance = it }
        }
    }
}
