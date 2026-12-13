package com.example.engine

import com.example.data.CharacterFact
import com.example.data.ClaimStatus
import com.example.data.DeflectionLine
import com.example.data.EmotionState
import com.example.data.WorldDomain
import com.example.data.WorldProfile
import kotlin.math.min

sealed class QueryOutcome {
  data class FactMatch(
    val fact: CharacterFact,
    val domain: WorldDomain,
    val emotion: EmotionState,
    val isNewDiscovery: Boolean,
    val exposedContradictionOfFactId: Int? = null,
    val confidence: Float,
  ) : QueryOutcome()

  data class Deflection(
    val emotion: EmotionState,
    val text: String,
    val probedLockedDomain: Boolean,
  ) : QueryOutcome()
}

/**
 * Hybrid offline English retrieval & personality/deception engine.
 * Strictly enforces cumulative domain gating (1..activeStage) with zero hallucination.
 */
class InterrogationEngine {

  private var currentWorld: WorldProfile? = null
  private var worldDomains: List<WorldDomain> = emptyList()
  private var worldFacts: List<CharacterFact> = emptyList()
  private var factTokenIndex: Map<Int, Set<String>> = emptyMap()
  private var deflectionsByEmotion: Map<EmotionState, List<DeflectionLine>> = emptyMap()

  private val recentDeflectionIds = ArrayDeque<Int>(48)
  private var lastMatchedFact: CharacterFact? = null
  private var deflectionCursor = 0

  fun setDeflections(bank: Map<EmotionState, List<DeflectionLine>>) {
    deflectionsByEmotion = bank
  }

  fun loadWorld(
    world: WorldProfile,
    domains: List<WorldDomain>,
    facts: List<CharacterFact>,
  ) {
    currentWorld = world
    worldDomains = domains
    worldFacts = facts
    lastMatchedFact = null
    // Pre-tokenize core + light hooks once per world load (< 25 ms even on World 12)
    val tokenMap = HashMap<Int, Set<String>>(facts.size)
    for (f in facts) {
      val combined = "${f.hooks} ${f.summary}"
      tokenMap[f.id] = SemanticEncoder.stemmedSet(combined)
    }
    factTokenIndex = tokenMap
  }

  fun resetConversationMemory() {
    lastMatchedFact = null
  }

  fun evaluateQuestion(
    rawInput: String,
    activeStage: Int,
    discoveredFactIds: Set<Int>,
    trust: Int,
    stress: Int,
    forceChallengeLie: Boolean = false,
  ): QueryOutcome {
    val world = currentWorld ?: return fallbackConfusion()
    val cleaned = rawInput.trim()

    // 1. Challenge / Lie-Check Intent
    if (forceChallengeLie || isChallengeIntent(cleaned)) {
      val contradictionMatch = findExposedContradiction(activeStage, discoveredFactIds)
      if (contradictionMatch != null) {
        val domain = domainFor(contradictionMatch.domainIndex)
        lastMatchedFact = contradictionMatch
        val isNew = contradictionMatch.id !in discoveredFactIds
        return QueryOutcome.FactMatch(
          fact = contradictionMatch,
          domain = domain,
          emotion = EmotionState.SHOCK,
          isNewDiscovery = isNew,
          exposedContradictionOfFactId = contradictionMatch.pairFactId.takeIf { it > 0 },
          confidence = 0.99f,
        )
      }
    }

    // 2. Follow-up context augmentation ("Why?", "Tell me more", "Explain")
    val expandedQuery = if (isFollowUpIntent(cleaned) && lastMatchedFact != null) {
      val prev = lastMatchedFact!!
      val prevDom = domainFor(prev.domainIndex)
      "$cleaned ${prevDom.displayName} ${prev.summary}"
    } else {
      cleaned
    }

    val queryTokens = SemanticEncoder.stemmedSet(expandedQuery)
    val queryVec = SemanticEncoder.encodeVec128(expandedQuery)

    // 3. Score Active Domains (1..activeStage) vs Locked Domains (> activeStage)
    var bestActive: CharacterFact? = null
    var bestActiveScore = -1f

    var bestFreshActive: CharacterFact? = null
    var bestFreshScore = -1f

    var bestLockedScore = -1f

    val isShortFollowUp = isFollowUpIntent(cleaned)

    for (fact in worldFacts) {
      val semSim = SemanticEncoder.cosineSimilarity(queryVec, fact.vec128)
      val fTokens = factTokenIndex[fact.id] ?: emptySet()
      val kwScore = keywordOverlapScore(queryTokens, fTokens)

      var score = (0.58f * semSim) + (0.42f * kwScore)
      if (fact.isCore) score += 0.08f
      if (isShortFollowUp && lastMatchedFact != null && fact.domainIndex == lastMatchedFact!!.domainIndex) {
        score += 0.14f
      }

      if (fact.domainIndex <= activeStage) {
        if (score > bestActiveScore) {
          bestActiveScore = score
          bestActive = fact
        }
        val alreadySeen = fact.id in discoveredFactIds
        val sameAsLast = lastMatchedFact?.id == fact.id
        if (!alreadySeen && !sameAsLast && score > bestFreshScore) {
          bestFreshScore = score
          bestFreshActive = fact
        }
      } else {
        if (score > bestLockedScore) {
          bestLockedScore = score
        }
      }
    }

    // Threshold: must genuinely match English content inside active domains
    val matchThreshold = if (isShortFollowUp && lastMatchedFact != null) 0.22f else 0.26f

    // Prefer a fresh undiscovered fact when its score is close to the top match so players progress naturally
    val chosen = when {
      bestFreshActive != null && bestFreshScore >= matchThreshold &&
        (bestActive == null || bestFreshScore >= bestActiveScore - 0.10f) -> bestFreshActive
      bestActive != null && bestActiveScore >= matchThreshold -> bestActive
      else -> null
    }

    if (chosen != null) {
      lastMatchedFact = chosen
      val domain = domainFor(chosen.domainIndex)
      val isNew = chosen.id !in discoveredFactIds
      val emotion = mapFactEmotion(chosen, stress, trust)
      return QueryOutcome.FactMatch(
        fact = chosen,
        domain = domain,
        emotion = emotion,
        isNewDiscovery = isNew,
        exposedContradictionOfFactId = if (chosen.claimStatus == ClaimStatus.CONTRADICTION && chosen.pairFactId > 0) chosen.pairFactId else null,
        confidence = min(1f, bestActiveScore.coerceAtLeast(bestFreshScore)),
      )
    }

    // 4. Out-of-bounds / Unmatched -> Emotional Deflection (400+ bank)
    val probedLocked = bestLockedScore >= 0.34f
    val emo = pickDeflectionEmotion(cleaned, probedLocked, world, stress, trust)
    return pickDeflection(emo, probedLocked)
  }

  private fun findExposedContradiction(activeStage: Int, discoveredFactIds: Set<Int>): CharacterFact? {
    // Priority 1: A CONTRADICTION paired with a CLAIMED fact the player already uncovered
    val claimedPairs = worldFacts.filter {
      it.domainIndex <= activeStage &&
        it.id in discoveredFactIds &&
        it.claimStatus == ClaimStatus.CLAIMED &&
        it.pairFactId > 0
    }.map { it.pairFactId }.toSet()

    if (claimedPairs.isNotEmpty()) {
      worldFacts.firstOrNull {
        it.id in claimedPairs && it.domainIndex <= activeStage && it.id !in discoveredFactIds
      }?.let { return it }
    }

    // Priority 2: Any undiscovered core CONTRADICTION in active domains
    worldFacts.firstOrNull {
      it.domainIndex <= activeStage &&
        it.claimStatus == ClaimStatus.CONTRADICTION &&
        it.id !in discoveredFactIds
    }?.let { return it }

    // Priority 3: Any undiscovered CLAIMED fact to surface for scrutiny
    return worldFacts.firstOrNull {
      it.domainIndex <= activeStage &&
        it.claimStatus == ClaimStatus.CLAIMED &&
        it.id !in discoveredFactIds
    }
  }

  private fun isFollowUpIntent(q: String): Boolean {
    val low = q.lowercase()
    return low.length <= 28 && (
      low.startsWith("why") ||
        low.contains("tell me more") ||
        low.contains("more about") ||
        low.contains("explain") ||
        low.contains("go on") ||
        low.contains("elaborate") ||
        low.contains("what happened") ||
        low.contains("how come")
      )
  }

  private fun isChallengeIntent(q: String): Boolean {
    val low = q.lowercase()
    return low.contains("lying") ||
      low.contains("lie") ||
      low.contains("liar") ||
      low.contains("truth") ||
      low.contains("contradict") ||
      low.contains("prove") ||
      low.contains("hiding") ||
      low.contains("honest") ||
      low.contains("confess")
  }

  private fun keywordOverlapScore(queryTokens: Set<String>, factTokens: Set<String>): Float {
    if (queryTokens.isEmpty() || factTokens.isEmpty()) return 0f
    var hits = 0
    for (qt in queryTokens) {
      if (qt in factTokens) hits++
    }
    if (hits == 0) return 0f
    val recall = hits.toFloat() / queryTokens.size.toFloat()
    val precisionBoost = (hits.toFloat() / 6f).coerceAtMost(0.35f)
    return (recall * 0.8f + precisionBoost).coerceIn(0f, 1f)
  }

  private fun mapFactEmotion(fact: CharacterFact, stress: Int, trust: Int): EmotionState {
    if (fact.claimStatus == ClaimStatus.CLAIMED) return EmotionState.LYING
    if (fact.claimStatus == ClaimStatus.CONTRADICTION) return EmotionState.SHOCK
    return when (fact.emotionHint) {
      "SHY" -> EmotionState.SHYNESS
      "ANGRY" -> EmotionState.ANGER
      "SHOCKED" -> EmotionState.SHOCK
      "GUARDED" -> if (trust >= 65) EmotionState.CALM else EmotionState.GUARDED
      "VULNERABLE" -> EmotionState.VULNERABLE
      "DETERMINED" -> EmotionState.DETERMINED
      else -> if (stress >= 75) EmotionState.GUARDED else EmotionState.CALM
    }
  }

  private fun pickDeflectionEmotion(
    query: String,
    probedLocked: Boolean,
    world: WorldProfile,
    stress: Int,
    trust: Int,
  ): EmotionState {
    val low = query.lowercase()
    if (probedLocked) {
      return when {
        stress >= 60 || world.guard >= 55 -> EmotionState.SHOCK
        trust < 40 -> EmotionState.ANGER
        else -> EmotionState.SHYNESS
      }
    }
    if (low.contains("love") || low.contains("cry") || low.contains("secret") || low.contains("shame")) {
      return EmotionState.SHYNESS
    }
    if (low.contains("fault") || low.contains("guilty") || low.contains("kill") || low.contains("stupid")) {
      return EmotionState.ANGER
    }
    val pool = when {
      stress >= 65 -> listOf(EmotionState.ANGER, EmotionState.SHOCK, EmotionState.CONFUSION, EmotionState.SHYNESS)
      trust < 40 -> listOf(EmotionState.ANGER, EmotionState.CONFUSION, EmotionState.SHYNESS, EmotionState.SHOCK)
      else -> listOf(EmotionState.CONFUSION, EmotionState.SHYNESS, EmotionState.SHOCK, EmotionState.ANGER)
    }
    deflectionCursor = (deflectionCursor + 1) % pool.size
    return pool[deflectionCursor]
  }

  private fun pickDeflection(emotion: EmotionState, probedLocked: Boolean): QueryOutcome.Deflection {
    val list = deflectionsByEmotion[emotion].orEmpty()
    if (list.isEmpty()) return fallbackConfusion()
    val candidates = list.filter { it.id !in recentDeflectionIds }.ifEmpty { list }
    val picked = candidates[(deflectionCursor * 7 + recentDeflectionIds.size) % candidates.size]
    if (recentDeflectionIds.size >= 40) recentDeflectionIds.removeFirst()
    recentDeflectionIds.addLast(picked.id)
    return QueryOutcome.Deflection(emotion = emotion, text = picked.text, probedLockedDomain = probedLocked)
  }

  private fun fallbackConfusion(): QueryOutcome.Deflection {
    return QueryOutcome.Deflection(
      emotion = EmotionState.CONFUSION,
      text = "Wait—I don't follow how that connects to what we're reviewing right now.",
      probedLockedDomain = false,
    )
  }

  private fun domainFor(index: Int): WorldDomain {
    return worldDomains.firstOrNull { it.domainIndex == index }
      ?: WorldDomain(currentWorld?.id ?: 1, index, "KNOWLEDGE", "Knowledge", "")
  }
}
