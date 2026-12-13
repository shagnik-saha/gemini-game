package com.example.data

enum class EmotionState {
  NEUTRAL,
  CALM,
  GUARDED,
  VULNERABLE,
  DETERMINED,
  ANGER,
  SHYNESS,
  CONFUSION,
  SHOCK,
  LYING,
}

enum class ClaimStatus {
  VERIFIED,
  CLAIMED,
  CONTRADICTION,
}

enum class MessageSender {
  PLAYER,
  SUBJECT,
  SYSTEM,
}

data class WorldProfile(
  val id: Int,
  val name: String,
  val age: Int,
  val role: String,
  val location: String,
  val tagline: String,
  val primaryHex: String,
  val bgHex: String,
  val accentHex: String,
  val guard: Int,
  val deception: Float,
  val timerBaseSec: Int,
  val portraitStyle: Int,
)

data class WorldDomain(
  val worldId: Int,
  val domainIndex: Int,
  val tdfKey: String,
  val displayName: String,
  val briefDesc: String,
)

data class CharacterFact(
  val id: Int,
  val worldId: Int,
  val domainIndex: Int,
  val tdfKey: String,
  val hooks: String,
  val summary: String,
  val reply: String,
  val emotionHint: String,
  val claimStatus: ClaimStatus,
  val pairFactId: Int,
  val trustDelta: Int,
  val stressDelta: Int,
  val isCore: Boolean,
  val vec128: ByteArray,
  val normalizedTokens: Set<String> = emptySet(),
)

data class DeflectionLine(
  val id: Int,
  val emotion: EmotionState,
  val text: String,
)

data class QuizQuestion(
  val id: Int,
  val worldId: Int,
  val stage: Int,
  val domainIndex: Int,
  val prompt: String,
  val options: List<String>,
  val correctIndex: Int,
  val explanation: String,
)

data class TerminalEntry(
  val id: Long,
  val sender: MessageSender,
  val text: String,
  val emotion: EmotionState = EmotionState.NEUTRAL,
  val discoveredFactId: Int? = null,
  val domainIndex: Int? = null,
  val domainLabel: String? = null,
  val claimStatus: ClaimStatus? = null,
  val isDeflection: Boolean = false,
)

data class UserSettings(
  val crtScanlines: Boolean = true,
  val sfxEnabled: Boolean = true,
  val instantText: Boolean = false,
  val relaxedTimer: Boolean = false,
)

data class DiscoveredNote(
  val factId: Int,
  val domainIndex: Int,
  val summary: String,
  val status: ClaimStatus,
  val pairFactId: Int,
)
