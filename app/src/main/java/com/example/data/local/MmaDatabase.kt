package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    CustomFighterEntity::class,
    ProfileEntity::class,
    CareerEntity::class,
    SettingsEntity::class,
    AchievementEntity::class,
    TournamentEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class MmaDatabase : RoomDatabase() {
  abstract fun gameDao(): GameDao

  companion object {
    @Volatile private var INSTANCE: MmaDatabase? = null

    fun getInstance(context: Context): MmaDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
              context.applicationContext,
              MmaDatabase::class.java,
              "mma_iron_fists.db",
            )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { INSTANCE = it }
        }
  }
}
