package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "protocol_settings")

@Entity(tableName = "stage_progress")
data class StageClearEntity(
  @PrimaryKey val key: String, // "{worldId}_{stage}"
  val worldId: Int,
  val stage: Int,
  val cleared: Boolean,
  val bestQuizScore: Int,
  val factsDiscoveredCount: Int,
)

@Entity(tableName = "discovered_notes")
data class DiscoveredNoteEntity(
  @PrimaryKey val key: String, // "{worldId}_{factId}"
  val worldId: Int,
  val factId: Int,
  val domainIndex: Int,
  val summary: String,
  val status: String,
  val pairFactId: Int,
)

@Entity(tableName = "active_run")
data class ActiveRunEntity(
  @PrimaryKey val id: Int = 1,
  val worldId: Int,
  val stage: Int,
  val remainingSeconds: Int,
  val trust: Int,
  val stress: Int,
  val transcriptJson: String,
  val updatedAtMs: Long,
)

@Dao
interface GameProgressDao {
  @Query("SELECT * FROM stage_progress")
  fun observeAllStageProgress(): Flow<List<StageClearEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertStageProgress(item: StageClearEntity)

  @Query("SELECT * FROM discovered_notes WHERE worldId = :worldId")
  fun observeDiscoveredNotes(worldId: Int): Flow<List<DiscoveredNoteEntity>>

  @Query("SELECT * FROM discovered_notes WHERE worldId = :worldId")
  suspend fun getDiscoveredNotesOnce(worldId: Int): List<DiscoveredNoteEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertNote(note: DiscoveredNoteEntity)

  @Query("UPDATE discovered_notes SET status = :newStatus WHERE worldId = :worldId AND factId = :factId")
  suspend fun updateNoteStatus(worldId: Int, factId: Int, newStatus: String)

  @Query("SELECT * FROM stage_progress WHERE key = :key")
  suspend fun getStageProgress(key: String): StageClearEntity?

  @Query("SELECT * FROM active_run WHERE id = 1")
  suspend fun getActiveRun(): ActiveRunEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun saveActiveRun(run: ActiveRunEntity)

  @Query("DELETE FROM active_run WHERE id = 1")
  suspend fun clearActiveRun()
}

@Database(
  entities = [StageClearEntity::class, DiscoveredNoteEntity::class, ActiveRunEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class ProgressDatabase : RoomDatabase() {
  abstract fun dao(): GameProgressDao

  companion object {
    @Volatile
    private var INSTANCE: ProgressDatabase? = null

    fun getInstance(context: Context): ProgressDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          ProgressDatabase::class.java,
          "protocol_verify_progress.db"
        ).build().also { INSTANCE = it }
      }
    }
  }
}

class SaveProgressRepository(private val context: Context) {
  private val dao = ProgressDatabase.getInstance(context).dao()

  private val KEY_CRT = booleanPreferencesKey("crt_scanlines")
  private val KEY_SFX = booleanPreferencesKey("sfx_enabled")
  private val KEY_INSTANT = booleanPreferencesKey("instant_text")
  private val KEY_RELAXED = booleanPreferencesKey("relaxed_timer")

  val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
    UserSettings(
      crtScanlines = prefs[KEY_CRT] ?: true,
      sfxEnabled = prefs[KEY_SFX] ?: true,
      instantText = prefs[KEY_INSTANT] ?: false,
      relaxedTimer = prefs[KEY_RELAXED] ?: false,
    )
  }

  val stageProgressFlow: Flow<List<StageClearEntity>> = dao.observeAllStageProgress()

  fun observeWorldNotes(worldId: Int): Flow<List<DiscoveredNoteEntity>> =
    dao.observeDiscoveredNotes(worldId)

  suspend fun getWorldNotesOnce(worldId: Int): List<DiscoveredNoteEntity> =
    dao.getDiscoveredNotesOnce(worldId)

  suspend fun recordDiscoveredNote(worldId: Int, fact: CharacterFact) {
    dao.upsertNote(
      DiscoveredNoteEntity(
        key = "${worldId}_${fact.id}",
        worldId = worldId,
        factId = fact.id,
        domainIndex = fact.domainIndex,
        summary = fact.summary,
        status = fact.claimStatus.name,
        pairFactId = fact.pairFactId,
      )
    )
  }

  suspend fun markContradictionExposed(worldId: Int, claimedFactId: Int) {
    dao.updateNoteStatus(worldId, claimedFactId, ClaimStatus.CONTRADICTION.name)
  }

  suspend fun recordStageClear(worldId: Int, stage: Int, score: Int, notesCount: Int) {
    val key = "${worldId}_$stage"
    val existing = dao.getStageProgress(key)
    dao.upsertStageProgress(
      StageClearEntity(
        key = key,
        worldId = worldId,
        stage = stage,
        cleared = true,
        bestQuizScore = maxOf(existing?.bestQuizScore ?: 0, score),
        factsDiscoveredCount = maxOf(existing?.factsDiscoveredCount ?: 0, notesCount),
      )
    )
  }

  suspend fun loadActiveRun(): ActiveRunEntity? = dao.getActiveRun()

  suspend fun saveActiveRun(run: ActiveRunEntity) = dao.saveActiveRun(run)

  suspend fun clearActiveRun() = dao.clearActiveRun()

  suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
    context.settingsDataStore.edit { prefs ->
      val cur = UserSettings(
        crtScanlines = prefs[KEY_CRT] ?: true,
        sfxEnabled = prefs[KEY_SFX] ?: true,
        instantText = prefs[KEY_INSTANT] ?: false,
        relaxedTimer = prefs[KEY_RELAXED] ?: false,
      )
      val next = transform(cur)
      prefs[KEY_CRT] = next.crtScanlines
      prefs[KEY_SFX] = next.sfxEnabled
      prefs[KEY_INSTANT] = next.instantText
      prefs[KEY_RELAXED] = next.relaxedTimer
    }
  }
}
