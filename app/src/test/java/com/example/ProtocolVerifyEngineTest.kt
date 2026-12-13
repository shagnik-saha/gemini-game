package com.example

import com.example.data.CharacterFact
import com.example.data.ClaimStatus
import com.example.data.DeflectionLine
import com.example.data.EmotionState
import com.example.data.WorldDomain
import com.example.data.WorldProfile
import com.example.engine.InterrogationEngine
import com.example.engine.QueryOutcome
import com.example.engine.SemanticEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolVerifyEngineTest {

  private fun sampleWorld() = WorldProfile(
    id = 1,
    name = "Mara Vance",
    age = 31,
    role = "Civic Water-Grid Engineer",
    location = "Sector 4",
    tagline = "Floodwall engineer",
    primaryHex = "#2DFF8F",
    bgHex = "#05110B",
    accentHex = "#A6FFD0",
    guard = 22,
    deception = 0.08f,
    timerBaseSec = 180,
    portraitStyle = 1,
  )

  private fun makeFact(
    id: Int,
    domainIdx: Int,
    hooks: String,
    summary: String,
    reply: String,
    status: ClaimStatus = ClaimStatus.VERIFIED,
    pairId: Int = 0,
  ) = CharacterFact(
    id = id,
    worldId = 1,
    domainIndex = domainIdx,
    tdfKey = "D$domainIdx",
    hooks = hooks,
    summary = summary,
    reply = reply,
    emotionHint = "CALM",
    claimStatus = status,
    pairFactId = pairId,
    trustDelta = 2,
    stressDelta = 1,
    isCore = true,
    vec128 = SemanticEncoder.encodeVec128("$hooks $summary $reply"),
  )

  @Test
  fun semanticEncoderMatchesRelatedEnglishConcepts() {
    val qVec = SemanticEncoder.encodeVec128("Why did you flood the rail yard instead of your sister's street?")
    val matchVec = SemanticEncoder.encodeVec128("Blackout Night flood rail yard Hannah sister street culvert")
    val unrelatedVec = SemanticEncoder.encodeVec128("chocolate cake recipe oven frosting")

    val simMatch = SemanticEncoder.cosineSimilarity(qVec, matchVec)
    val simUnrelated = SemanticEncoder.cosineSimilarity(qVec, unrelatedVec)
    assertTrue("Expected relevant similarity ($simMatch) > unrelated ($simUnrelated)", simMatch > simUnrelated + 0.15f)
  }

  @Test
  fun engineEnforcesDomainGatingAndDeflectsOutOfBounds() {
    val engine = InterrogationEngine()
    val domains = listOf(
      WorldDomain(1, 1, "KNOWLEDGE", "Knowledge", ""),
      WorldDomain(1, 2, "GOALS", "Goals", ""),
    )
    val facts = listOf(
      makeFact(1, 1, "gate bravo culvert water rise silt", "Water rises 14 cm per minute at Gate Bravo.", "I know Gate Bravo blindfolded."),
      makeFact(2, 2, "hannah locked note future goal brass key", "Wants Hannah to receive the brass key.", "Give Hannah my locker note."),
    )
    engine.loadWorld(sampleWorld(), domains, facts)
    engine.setDeflections(
      mapOf(
        EmotionState.ANGER to listOf(DeflectionLine(1, EmotionState.ANGER, "Back off.")),
        EmotionState.SHYNESS to listOf(DeflectionLine(2, EmotionState.SHYNESS, "Too personal right now.")),
        EmotionState.CONFUSION to listOf(DeflectionLine(3, EmotionState.CONFUSION, "I don't follow.")),
        EmotionState.SHOCK to listOf(DeflectionLine(4, EmotionState.SHOCK, "How did you ask about that?! Wait—it's locked!")),
      )
    )

    // Stage 1: Question matching Domain 1 succeeds
    val d1 = engine.evaluateQuestion("How fast does water rise at Gate Bravo?", activeStage = 1, emptySet(), 55, 20)
    assertTrue(d1 is QueryOutcome.FactMatch)
    assertEquals(1, (d1 as QueryOutcome.FactMatch).fact.id)

    // Stage 1: Question probing Domain 2 (locked) MUST NOT leak Fact 2; must deflect!
    val lockedProbe = engine.evaluateQuestion("What is your future goal for Hannah and the brass key?", activeStage = 1, emptySet(), 55, 20)
    assertTrue("Expected deflection when probing locked Domain 2 in Stage 1", lockedProbe is QueryOutcome.Deflection)
  }

  @Test
  fun challengeLieExposesPairedContradiction() {
    val engine = InterrogationEngine()
    val domains = listOf(WorldDomain(1, 1, "MEMORY", "Memory", ""))
    val facts = listOf(
      makeFact(10, 1, "rail yard empty 02:14", "Claimed rail yard was empty.", "Nobody was in the yard.", ClaimStatus.CLAIMED, pairId = 11),
      makeFact(11, 1, "watchmen soaked hardhats annex", "Two watchmen were in annex.", "Okay—I saw two soaked hardhats.", ClaimStatus.CONTRADICTION, pairId = 10),
    )
    engine.loadWorld(sampleWorld(), domains, facts)

    val outcome = engine.evaluateQuestion("Are you lying to me?", activeStage = 1, discoveredFactIds = setOf(10), trust = 50, stress = 40, forceChallengeLie = true)
    assertTrue(outcome is QueryOutcome.FactMatch)
    val match = outcome as QueryOutcome.FactMatch
    assertEquals(11, match.fact.id)
    assertEquals(10, match.exposedContradictionOfFactId)
  }
}
