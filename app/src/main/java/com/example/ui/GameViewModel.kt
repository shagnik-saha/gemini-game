package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.RetroSoundPlayer
import com.example.audio.SfxType
import com.example.data.ActiveRunEntity
import com.example.data.ClaimStatus
import com.example.data.ContentDatabaseHelper
import com.example.data.DiscoveredNote
import com.example.data.EmotionState
import com.example.data.MessageSender
import com.example.data.QuizQuestion
import com.example.data.SaveProgressRepository
import com.example.data.StageClearEntity
import com.example.data.TerminalEntry
import com.example.data.UserSettings
import com.example.data.WorldDomain
import com.example.data.WorldProfile
import com.example.engine.InterrogationEngine
import com.example.engine.QueryOutcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

enum class AppScreen {
  TITLE,
  WORLD_SELECT,
  STAGE_SELECT,
  TERMINAL,
  QUIZ,
}

data class QuizUiState(
  val questions: List<QuizQuestion> = emptyList(),
  val currentIndex: Int = 0,
  val selectedOption: Int? = null,
  val correctCount: Int = 0,
  val isSubmitted: Boolean = false,
  val isFinished: Boolean = false,
  val passed: Boolean = false,
)

data class GameUiState(
  val isLoadingArchive: Boolean = true,
  val loadingMessage: String = "INITIALIZING NEURAL ARCHIVE...",
  val currentScreen: AppScreen = AppScreen.TITLE,
  val worlds: List<WorldProfile> = emptyList(),
  val stageProgress: Map<String, StageClearEntity> = emptyMap(),
  val resumableRun: ActiveRunEntity? = null,
  val settings: UserSettings = UserSettings(),
  val selectedWorld: WorldProfile? = null,
  val selectedStage: Int = 1,
  val worldDomains: List<WorldDomain> = emptyList(),
  val remainingSeconds: Int = 180,
  val isTimerPaused: Boolean = false,
  val trust: Int = 55,
  val stress: Int = 20,
  val currentEmotion: EmotionState = EmotionState.CALM,
  val isTalking: Boolean = false,
  val transcript: List<TerminalEntry> = emptyList(),
  val discoveredNotes: List<DiscoveredNote> = emptyList(),
  val lastNotebookBanner: String? = null,
  val suggestedPrompts: List<String> = emptyList(),
  val quiz: QuizUiState = QuizUiState(),
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

  private val contentDb = ContentDatabaseHelper(application)
  private val saveRepo = SaveProgressRepository(application)
  private val engine = InterrogationEngine()
  val soundPlayer = RetroSoundPlayer(application)

  private val _uiState = MutableStateFlow(GameUiState())
  val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

  private var timerJob: Job? = null
  private var notesJob: Job? = null
  private var talkJob: Job? = null
  private var nextEntryId = 1L

  init {
    viewModelScope.launch {
      saveRepo.settingsFlow.collect { s ->
        soundPlayer.enabled = s.sfxEnabled
        _uiState.update { it.copy(settings = s) }
      }
    }
    viewModelScope.launch {
      saveRepo.stageProgressFlow.collect { items ->
        _uiState.update { it.copy(stageProgress = items.associateBy { e -> e.key }) }
      }
    }
    viewModelScope.launch {
      try {
        _uiState.update { it.copy(loadingMessage = "DECOMPRESSING 12-WORLD NEURAL ARCHIVE...") }
        contentDb.ensureDatabaseReady()
        val worlds = contentDb.getAllWorlds()
        val deflections = contentDb.loadDeflections()
        engine.setDeflections(deflections)
        val resumable = saveRepo.loadActiveRun()
        _uiState.update {
          it.copy(
            isLoadingArchive = false,
            worlds = worlds,
            resumableRun = resumable,
          )
        }
      } catch (e: Exception) {
        _uiState.update {
          it.copy(
            isLoadingArchive = true,
            loadingMessage = "ARCHIVE INIT ERROR: ${e.message ?: "UNKNOWN"}",
          )
        }
      }
    }
  }

  fun navigateTo(screen: AppScreen) {
    if (screen != AppScreen.TERMINAL) {
      pauseTimer(true)
    }
    _uiState.update { it.copy(currentScreen = screen) }
  }

  fun openWorldSelect() {
    soundPlayer.play(SfxType.KEYCLICK)
    navigateTo(AppScreen.WORLD_SELECT)
  }

  fun selectWorld(world: WorldProfile) {
    soundPlayer.play(SfxType.SUBMIT)
    viewModelScope.launch {
      val domains = contentDb.getWorldDomains(world.id)
      observeNotesForWorld(world.id)
      _uiState.update {
        it.copy(
          selectedWorld = world,
          worldDomains = domains,
          currentScreen = AppScreen.STAGE_SELECT,
        )
      }
    }
  }

  private fun observeNotesForWorld(worldId: Int) {
    notesJob?.cancel()
    notesJob = viewModelScope.launch {
      saveRepo.observeWorldNotes(worldId).collect { entities ->
        val notes = entities.map {
          DiscoveredNote(
            factId = it.factId,
            domainIndex = it.domainIndex,
            summary = it.summary,
            status = when (it.status) {
              "CLAIMED" -> ClaimStatus.CLAIMED
              "CONTRADICTION" -> ClaimStatus.CONTRADICTION
              else -> ClaimStatus.VERIFIED
            },
            pairFactId = it.pairFactId,
          )
        }
        _uiState.update { it.copy(discoveredNotes = notes) }
      }
    }
  }

  fun startStage(world: WorldProfile, stage: Int) {
    soundPlayer.play(SfxType.SUBMIT)
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingArchive = true, loadingMessage = "LINKING TO ${world.name.uppercase()}...") }
      val domains = contentDb.getWorldDomains(world.id)
      val facts = contentDb.loadWorldFacts(world.id)
      engine.loadWorld(world, domains, facts)
      observeNotesForWorld(world.id)

      val activeDomainNames = domains.take(stage).joinToString(" + ") { it.displayName }
      val newest = domains.getOrNull(stage - 1)
      val baseSec = world.timerBaseSec + (stage * 10)
      val finalSec = if (_uiState.value.settings.relaxedTimer) baseSec + 90 else baseSec

      val introTranscript = listOf(
        TerminalEntry(
          id = nextEntryId++,
          sender = MessageSender.SYSTEM,
          text = "OVERMIND LINK ESTABLISHED // WORLD ${world.id}: ${world.name.uppercase()} (${world.role})\nSTAGE $stage OF 12 — ACTIVE DOMAINS ($stage/12): $activeDomainNames",
        ),
        TerminalEntry(
          id = nextEntryId++,
          sender = MessageSender.SYSTEM,
          text = if (newest != null) {
            "NEW DOMAIN UNLOCKED: ${newest.displayName.uppercase()} — ${newest.briefDesc}"
          } else {
            "INTERROGATION ACTIVE. ASK ANY ENGLISH QUESTION."
          },
        ),
        TerminalEntry(
          id = nextEntryId++,
          sender = MessageSender.SUBJECT,
          text = buildGreeting(world, stage),
          emotion = EmotionState.GUARDED,
        ),
      )

      _uiState.update {
        it.copy(
          isLoadingArchive = false,
          selectedWorld = world,
          selectedStage = stage,
          worldDomains = domains,
          remainingSeconds = finalSec,
          isTimerPaused = false,
          trust = (65 - world.guard / 3).coerceIn(30, 80),
          stress = (15 + world.guard / 4).coerceIn(10, 45),
          currentEmotion = EmotionState.GUARDED,
          transcript = introTranscript,
          lastNotebookBanner = null,
          suggestedPrompts = buildSuggestedPrompts(world, domains, stage),
          currentScreen = AppScreen.TERMINAL,
        )
      }
      persistActiveRun()
      startTimerLoop()
    }
  }

  fun resumeSavedRun() {
    val run = _uiState.value.resumableRun ?: return
    val world = _uiState.value.worlds.firstOrNull { it.id == run.worldId } ?: return
    soundPlayer.play(SfxType.SUBMIT)
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingArchive = true, loadingMessage = "RESTORING TERMINAL SESSION...") }
      val domains = contentDb.getWorldDomains(world.id)
      val facts = contentDb.loadWorldFacts(world.id)
      engine.loadWorld(world, domains, facts)
      observeNotesForWorld(world.id)

      val restoredTranscript = deserializeTranscript(run.transcriptJson)
      _uiState.update {
        it.copy(
          isLoadingArchive = false,
          selectedWorld = world,
          selectedStage = run.stage,
          worldDomains = domains,
          remainingSeconds = run.remainingSeconds.coerceAtLeast(15),
          isTimerPaused = false,
          trust = run.trust,
          stress = run.stress,
          currentEmotion = EmotionState.CALM,
          transcript = restoredTranscript,
          suggestedPrompts = buildSuggestedPrompts(world, domains, run.stage),
          currentScreen = AppScreen.TERMINAL,
        )
      }
      startTimerLoop()
    }
  }

  fun submitQuestion(rawText: String, forceChallengeLie: Boolean = false) {
    val state = _uiState.value
    val world = state.selectedWorld ?: return
    val query = if (forceChallengeLie && rawText.isBlank()) {
      "Wait—are you telling me the whole truth, or hiding something?"
    } else {
      rawText.trim()
    }
    if (query.isEmpty()) return

    soundPlayer.play(SfxType.SUBMIT)

    val playerEntry = TerminalEntry(
      id = nextEntryId++,
      sender = MessageSender.PLAYER,
      text = query,
    )

    val discoveredIds = state.discoveredNotes.map { it.factId }.toSet()
    val outcome = engine.evaluateQuestion(
      rawInput = query,
      activeStage = state.selectedStage,
      discoveredFactIds = discoveredIds,
      trust = state.trust,
      stress = state.stress,
      forceChallengeLie = forceChallengeLie,
    )

    when (outcome) {
      is QueryOutcome.FactMatch -> {
        val fact = outcome.fact
        val newTrust = (state.trust + fact.trustDelta).coerceIn(0, 100)
        val newStress = (state.stress + fact.stressDelta).coerceIn(0, 100)
        val replyEntry = TerminalEntry(
          id = nextEntryId++,
          sender = MessageSender.SUBJECT,
          text = fact.reply,
          emotion = outcome.emotion,
          discoveredFactId = fact.id,
          domainIndex = fact.domainIndex,
          domainLabel = outcome.domain.displayName,
          claimStatus = fact.claimStatus,
        )

        if (fact.claimStatus == ClaimStatus.CONTRADICTION) {
          soundPlayer.play(SfxType.CONTRADICTION)
        } else if (outcome.isNewDiscovery) {
          soundPlayer.play(SfxType.DISCOVER)
        }

        val banner = when {
          fact.claimStatus == ClaimStatus.CONTRADICTION ->
            "CONTRADICTION EXPOSED [${outcome.domain.displayName}]: ${fact.summary}"
          outcome.isNewDiscovery ->
            "NOTEBOOK UPDATED [${outcome.domain.displayName}]: ${fact.summary}"
          else -> null
        }

        viewModelScope.launch {
          saveRepo.recordDiscoveredNote(world.id, fact)
          outcome.exposedContradictionOfFactId?.let { claimedId ->
            saveRepo.markContradictionExposed(world.id, claimedId)
          }
        }

        _uiState.update {
          it.copy(
            trust = newTrust,
            stress = newStress,
            currentEmotion = outcome.emotion,
            transcript = it.transcript + playerEntry + replyEntry,
            lastNotebookBanner = banner,
          )
        }
        triggerTalkingPulse()
      }

      is QueryOutcome.Deflection -> {
        val sfx = when (outcome.emotion) {
          EmotionState.ANGER -> SfxType.DEFLECT_ANGER
          EmotionState.SHYNESS -> SfxType.DEFLECT_SHYNESS
          EmotionState.SHOCK -> SfxType.DEFLECT_SHOCK
          else -> SfxType.DEFLECT_CONFUSION
        }
        soundPlayer.play(sfx)
        val stressBump = if (outcome.probedLockedDomain) 6 else 3
        val trustBump = if (outcome.emotion == EmotionState.ANGER) -3 else -1
        val replyEntry = TerminalEntry(
          id = nextEntryId++,
          sender = MessageSender.SUBJECT,
          text = outcome.text,
          emotion = outcome.emotion,
          isDeflection = true,
        )
        _uiState.update {
          it.copy(
            trust = (it.trust + trustBump).coerceIn(0, 100),
            stress = (it.stress + stressBump).coerceIn(0, 100),
            currentEmotion = outcome.emotion,
            transcript = it.transcript + playerEntry + replyEntry,
            lastNotebookBanner = if (outcome.probedLockedDomain) {
              "SIGNAL DEFLECTED (${outcome.emotion.name}) — Topic belongs to a locked future domain."
            } else {
              "EMOTIONAL DEFLECTION (${outcome.emotion.name}) — Ask within unlocked domains."
            },
          )
        }
        triggerTalkingPulse()
      }
    }

    viewModelScope.launch { persistActiveRun() }
  }

  private fun triggerTalkingPulse() {
    talkJob?.cancel()
    talkJob = viewModelScope.launch {
      _uiState.update { it.copy(isTalking = true) }
      delay(1400)
      _uiState.update { it.copy(isTalking = false) }
    }
  }

  fun pauseTimer(paused: Boolean) {
    _uiState.update { it.copy(isTimerPaused = paused) }
  }

  private fun startTimerLoop() {
    timerJob?.cancel()
    timerJob = viewModelScope.launch {
      var ticks = 0
      while (true) {
        delay(1000)
        val state = _uiState.value
        if (state.currentScreen != AppScreen.TERMINAL) break
        if (!state.isTimerPaused) {
          val nextSec = (state.remainingSeconds - 1).coerceAtLeast(0)
          _uiState.update { it.copy(remainingSeconds = nextSec) }
          ticks++
          if (ticks % 10 == 0) {
            persistActiveRun()
          }
          if (nextSec == 0) {
            enterQuiz(fromTimeout = true)
            break
          }
        }
      }
    }
  }

  fun enterQuiz(fromTimeout: Boolean = false) {
    val state = _uiState.value
    val world = state.selectedWorld ?: return
    timerJob?.cancel()
    soundPlayer.play(SfxType.SUBMIT)

    viewModelScope.launch {
      persistActiveRun()
      val questions = contentDb.getStageQuiz(world.id, state.selectedStage)
      _uiState.update {
        it.copy(
          isTimerPaused = true,
          currentScreen = AppScreen.QUIZ,
          quiz = QuizUiState(questions = questions),
          lastNotebookBanner = if (fromTimeout) "TIMER EXPIRED — FINAL AI QUIZ INITIATED" else null,
        )
      }
    }
  }

  fun selectQuizOption(index: Int) {
    if (_uiState.value.quiz.isSubmitted) return
    soundPlayer.play(SfxType.KEYCLICK)
    _uiState.update { it.copy(quiz = it.quiz.copy(selectedOption = index)) }
  }

  fun submitQuizAnswer() {
    val qState = _uiState.value.quiz
    val selected = qState.selectedOption ?: return
    val currentQ = qState.questions.getOrNull(qState.currentIndex) ?: return
    val isCorrect = selected == currentQ.correctIndex
    soundPlayer.play(if (isCorrect) SfxType.DISCOVER else SfxType.CONTRADICTION)
    _uiState.update {
      it.copy(
        quiz = qState.copy(
          isSubmitted = true,
          correctCount = qState.correctCount + if (isCorrect) 1 else 0,
        )
      )
    }
  }

  fun advanceQuiz() {
    val state = _uiState.value
    val qState = state.quiz
    val nextIdx = qState.currentIndex + 1
    if (nextIdx < qState.questions.size) {
      soundPlayer.play(SfxType.KEYCLICK)
      _uiState.update {
        it.copy(
          quiz = qState.copy(
            currentIndex = nextIdx,
            selectedOption = null,
            isSubmitted = false,
          )
        )
      }
    } else {
      val passed = qState.correctCount >= 2 // Pass threshold: at least 2 of 3 correct
      soundPlayer.play(if (passed) SfxType.QUIZ_PASS else SfxType.QUIZ_FAIL)
      val world = state.selectedWorld
      viewModelScope.launch {
        if (passed && world != null) {
          saveRepo.recordStageClear(
            worldId = world.id,
            stage = state.selectedStage,
            score = qState.correctCount,
            notesCount = state.discoveredNotes.count { it.domainIndex <= state.selectedStage },
          )
        }
        saveRepo.clearActiveRun()
        _uiState.update {
          it.copy(
            resumableRun = null,
            quiz = qState.copy(isFinished = true, passed = passed),
          )
        }
      }
    }
  }

  fun retryCurrentStage() {
    val world = _uiState.value.selectedWorld ?: return
    startStage(world, _uiState.value.selectedStage)
  }

  fun proceedAfterQuizPass() {
    val state = _uiState.value
    val world = state.selectedWorld ?: return
    if (state.selectedStage < 12) {
      startStage(world, state.selectedStage + 1)
    } else {
      val nextWorld = state.worlds.firstOrNull { it.id == world.id + 1 }
      if (nextWorld != null) {
        selectWorld(nextWorld)
      } else {
        navigateTo(AppScreen.WORLD_SELECT)
      }
    }
  }

  fun updateSettings(transform: (UserSettings) -> UserSettings) {
    soundPlayer.play(SfxType.KEYCLICK)
    viewModelScope.launch { saveRepo.updateSettings(transform) }
  }

  fun isWorldUnlocked(worldId: Int): Boolean {
    if (worldId <= 1) return true
    val prevClearedCount = _uiState.value.stageProgress.values.count { it.worldId == worldId - 1 && it.cleared }
    // Unlock next world once at least Stage 1 of the prior world is cleared (or full clear),
    // making all 12 worlds progressively earnable without tedious walls!
    return prevClearedCount >= 1
  }

  fun isStageUnlocked(worldId: Int, stage: Int): Boolean {
    if (stage <= 1) return isWorldUnlocked(worldId)
    return _uiState.value.stageProgress["${worldId}_${stage - 1}"]?.cleared == true
  }

  private suspend fun persistActiveRun() {
    val s = _uiState.value
    val w = s.selectedWorld ?: return
    if (s.currentScreen != AppScreen.TERMINAL) return
    val entity = ActiveRunEntity(
      id = 1,
      worldId = w.id,
      stage = s.selectedStage,
      remainingSeconds = s.remainingSeconds,
      trust = s.trust,
      stress = s.stress,
      transcriptJson = serializeTranscript(s.transcript.takeLast(40)),
      updatedAtMs = System.currentTimeMillis(),
    )
    saveRepo.saveActiveRun(entity)
    _uiState.update { it.copy(resumableRun = entity) }
  }

  private fun serializeTranscript(entries: List<TerminalEntry>): String {
    val arr = JSONArray()
    for (e in entries) {
      val obj = JSONObject()
      obj.put("sender", e.sender.name)
      obj.put("text", e.text)
      obj.put("emotion", e.emotion.name)
      obj.put("domainLabel", e.domainLabel ?: "")
      obj.put("claimStatus", e.claimStatus?.name ?: "")
      obj.put("isDeflection", e.isDeflection)
      arr.put(obj)
    }
    return arr.toString()
  }

  private fun deserializeTranscript(json: String): List<TerminalEntry> {
    return try {
      val arr = JSONArray(json)
      val out = ArrayList<TerminalEntry>(arr.length())
      for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        val statusStr = obj.optString("claimStatus", "")
        out.add(
          TerminalEntry(
            id = nextEntryId++,
            sender = MessageSender.valueOf(obj.getString("sender")),
            text = obj.getString("text"),
            emotion = EmotionState.valueOf(obj.optString("emotion", "NEUTRAL")),
            domainLabel = obj.optString("domainLabel", "").ifEmpty { null },
            claimStatus = if (statusStr.isNotEmpty()) ClaimStatus.valueOf(statusStr) else null,
            isDeflection = obj.optBoolean("isDeflection", false),
          )
        )
      }
      out
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun buildGreeting(world: WorldProfile, stage: Int): String {
    return when {
      stage == 1 -> "Uplink's live... Look, I'm ${world.name}. Tell me what you actually want to ask before the clock bleeds out."
      stage <= 5 -> "Back on the line again? Alright. Ask within what's open—we both know the Overmind is listening."
      stage <= 9 -> "You're digging deeper into my file now, aren't you? Fine. Keep your questions sharp."
      else -> "Stage $stage. Almost every door in my head is unlocked now. Ask what you came to verify."
    }
  }

  private fun buildSuggestedPrompts(world: WorldProfile, domains: List<WorldDomain>, stage: Int): List<String> {
    val newest = domains.getOrNull(stage - 1)
    val prompts = mutableListOf<String>()
    when (newest?.tdfKey) {
      "KNOWLEDGE" -> prompts.add("What critical thing did you know that others missed?")
      "SKILLS" -> prompts.add("What hands-on skill saved you when systems failed?")
      "IDENTITY" -> prompts.add("Who are you behind your job title?")
      "CAPABILITIES" -> prompts.add("When did you doubt yourself most?")
      "OPTIMISM" -> prompts.add("What still gives you hope for humanity?")
      "CONSEQUENCES" -> prompts.add("What fallout scared you the most?")
      "REINFORCEMENT" -> prompts.add("What daily habit keeps you steady?")
      "INTENTIONS" -> prompts.add("What promise did you refuse to break?")
      "GOALS" -> prompts.add("What are you still trying to finish?")
      "MEMORY" -> prompts.add("What moment still replays at 3 a.m.?")
      "ENVIRONMENT" -> prompts.add("What is the room around you like right now?")
      "SOCIAL" -> prompts.add("Who in your life paid the price for your choices?")
      else -> prompts.add("Tell me about your work.")
    }
    prompts.add("Tell me more")
    prompts.add("Are you hiding anything or lying?")
    prompts.add("Why should humanity survive?")
    return prompts
  }

  override fun onCleared() {
    super.onCleared()
    timerJob?.cancel()
    soundPlayer.release()
  }
}
