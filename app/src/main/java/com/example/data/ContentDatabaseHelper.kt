package com.example.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.FileOutputStream
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Manages the pre-compiled offline SQLite asset database (protocol_verify.db.gz -> protocol_verify.db).
 * Loads only 1 World's vectors at a time into RAM (< 6 MB max) for < 5 ms retrieval.
 */
class ContentDatabaseHelper(private val context: Context) {

  companion object {
    private const val ASSET_GZ = "protocol_verify.pak"
    private const val DB_NAME = "protocol_verify.db"
    private const val PREF_NAME = "protocol_db_meta"
    private const val KEY_DB_VERSION = "db_version"
    private const val CURRENT_DB_VERSION = 1
  }

  @Volatile
  private var readableDb: SQLiteDatabase? = null

  suspend fun ensureDatabaseReady(): SQLiteDatabase = withContext(Dispatchers.IO) {
    readableDb?.let { if (it.isOpen) return@withContext it }

    val dbFile = context.getDatabasePath(DB_NAME)
    dbFile.parentFile?.mkdirs()

    val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    val installedVersion = prefs.getInt(KEY_DB_VERSION, 0)

    if (!dbFile.exists() || installedVersion != CURRENT_DB_VERSION || dbFile.length() < 1_000_000L) {
      val tmpFile = File(dbFile.parentFile, "$DB_NAME.tmp")
      if (tmpFile.exists()) tmpFile.delete()
      context.assets.open(ASSET_GZ).use { raw ->
        GZIPInputStream(raw, 32 * 1024).use { gz ->
          FileOutputStream(tmpFile).use { out ->
            gz.copyTo(out, bufferSize = 32 * 1024)
            out.fd.sync()
          }
        }
      }
      if (dbFile.exists()) dbFile.delete()
      if (!tmpFile.renameTo(dbFile)) {
        tmpFile.copyTo(dbFile, overwrite = true)
        tmpFile.delete()
      }
      prefs.edit().putInt(KEY_DB_VERSION, CURRENT_DB_VERSION).apply()
    }

    val db = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
    readableDb = db
    db
  }

  suspend fun getAllWorlds(): List<WorldProfile> = withContext(Dispatchers.IO) {
    val db = ensureDatabaseReady()
    val list = mutableListOf<WorldProfile>()
    db.rawQuery(
      "SELECT id, name, age, role, location, tagline, primary_hex, bg_hex, accent_hex, guard, deception, timer_base_sec, portrait_style FROM worlds ORDER BY id ASC",
      null
    ).use { c ->
      while (c.moveToNext()) {
        list.add(
          WorldProfile(
            id = c.getInt(0),
            name = c.getString(1),
            age = c.getInt(2),
            role = c.getString(3),
            location = c.getString(4),
            tagline = c.getString(5),
            primaryHex = c.getString(6),
            bgHex = c.getString(7),
            accentHex = c.getString(8),
            guard = c.getInt(9),
            deception = c.getFloat(10),
            timerBaseSec = c.getInt(11),
            portraitStyle = c.getInt(12),
          )
        )
      }
    }
    list
  }

  suspend fun getWorldDomains(worldId: Int): List<WorldDomain> = withContext(Dispatchers.IO) {
    val db = ensureDatabaseReady()
    val list = mutableListOf<WorldDomain>()
    db.rawQuery(
      "SELECT world_id, domain_index, tdf_key, display_name, brief_desc FROM world_domains WHERE world_id = ? ORDER BY domain_index ASC",
      arrayOf(worldId.toString())
    ).use { c ->
      while (c.moveToNext()) {
        list.add(
          WorldDomain(
            worldId = c.getInt(0),
            domainIndex = c.getInt(1),
            tdfKey = c.getString(2),
            displayName = c.getString(3),
            briefDesc = c.getString(4),
          )
        )
      }
    }
    list
  }

  suspend fun loadWorldFacts(worldId: Int): List<CharacterFact> = withContext(Dispatchers.IO) {
    val db = ensureDatabaseReady()
    val list = ArrayList<CharacterFact>(worldId * 1200)
    db.rawQuery(
      "SELECT id, world_id, domain_index, tdf_key, hooks, summary, reply, emotion_hint, claim_status, pair_fact_id, trust_delta, stress_delta, is_core, vec128 FROM facts WHERE world_id = ? ORDER BY domain_index ASC, id ASC",
      arrayOf(worldId.toString())
    ).use { c ->
      while (c.moveToNext()) {
        val status = when (c.getString(8)) {
          "CLAIMED" -> ClaimStatus.CLAIMED
          "CONTRADICTION" -> ClaimStatus.CONTRADICTION
          else -> ClaimStatus.VERIFIED
        }
        list.add(
          CharacterFact(
            id = c.getInt(0),
            worldId = c.getInt(1),
            domainIndex = c.getInt(2),
            tdfKey = c.getString(3),
            hooks = c.getString(4),
            summary = c.getString(5),
            reply = c.getString(6),
            emotionHint = c.getString(7),
            claimStatus = status,
            pairFactId = c.getInt(9),
            trustDelta = c.getInt(10),
            stressDelta = c.getInt(11),
            isCore = c.getInt(12) == 1,
            vec128 = c.getBlob(13),
          )
        )
      }
    }
    list
  }

  suspend fun loadDeflections(): Map<EmotionState, List<DeflectionLine>> = withContext(Dispatchers.IO) {
    val db = ensureDatabaseReady()
    val map = mutableMapOf<EmotionState, MutableList<DeflectionLine>>()
    db.rawQuery("SELECT id, emotion, text FROM deflections ORDER BY id ASC", null).use { c ->
      while (c.moveToNext()) {
        val emo = when (c.getString(1)) {
          "ANGER" -> EmotionState.ANGER
          "SHYNESS" -> EmotionState.SHYNESS
          "SHOCK" -> EmotionState.SHOCK
          else -> EmotionState.CONFUSION
        }
        map.getOrPut(emo) { mutableListOf() }.add(
          DeflectionLine(id = c.getInt(0), emotion = emo, text = c.getString(2))
        )
      }
    }
    map
  }

  suspend fun getStageQuiz(worldId: Int, stage: Int): List<QuizQuestion> = withContext(Dispatchers.IO) {
    val db = ensureDatabaseReady()
    val list = mutableListOf<QuizQuestion>()
    db.rawQuery(
      "SELECT id, world_id, stage, domain_index, prompt, option_a, option_b, option_c, option_d, correct_index, explanation FROM quiz_questions WHERE world_id = ? AND stage = ? ORDER BY id ASC",
      arrayOf(worldId.toString(), stage.toString())
    ).use { c ->
      while (c.moveToNext()) {
        list.add(
          QuizQuestion(
            id = c.getInt(0),
            worldId = c.getInt(1),
            stage = c.getInt(2),
            domainIndex = c.getInt(3),
            prompt = c.getString(4),
            options = listOf(c.getString(5), c.getString(6), c.getString(7), c.getString(8)),
            correctIndex = c.getInt(9),
            explanation = c.getString(10),
          )
        )
      }
    }
    list
  }
}
