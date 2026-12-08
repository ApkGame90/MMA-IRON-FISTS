package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
  @Query("SELECT * FROM custom_fighters ORDER BY name ASC")
  fun observeCustomFighters(): Flow<List<CustomFighterEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCustomFighter(fighter: CustomFighterEntity)

  @Query("DELETE FROM custom_fighters WHERE id = :id")
  suspend fun deleteCustomFighter(id: String)

  @Query("SELECT * FROM profile_progress WHERE id = 1")
  fun observeProfile(): Flow<ProfileEntity?>

  @Query("SELECT * FROM profile_progress WHERE id = 1")
  suspend fun getProfileOnce(): ProfileEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun saveProfile(profile: ProfileEntity)

  @Query("SELECT * FROM career_state WHERE id = 1")
  fun observeCareer(): Flow<CareerEntity?>

  @Query("SELECT * FROM career_state WHERE id = 1")
  suspend fun getCareerOnce(): CareerEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun saveCareer(career: CareerEntity)

  @Query("SELECT * FROM app_settings WHERE id = 1")
  fun observeSettings(): Flow<SettingsEntity?>

  @Query("SELECT * FROM app_settings WHERE id = 1")
  suspend fun getSettingsOnce(): SettingsEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun saveSettings(settings: SettingsEntity)

  @Query("SELECT * FROM achievements ORDER BY rewardCoins ASC")
  fun observeAchievements(): Flow<List<AchievementEntity>>

  @Query("SELECT * FROM achievements")
  suspend fun getAchievementsOnce(): List<AchievementEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAchievements(items: List<AchievementEntity>)

  @Query("SELECT * FROM tournament_state WHERE id = 1")
  fun observeTournament(): Flow<TournamentEntity?>

  @Query("SELECT * FROM tournament_state WHERE id = 1")
  suspend fun getTournamentOnce(): TournamentEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun saveTournament(tournament: TournamentEntity)
}
