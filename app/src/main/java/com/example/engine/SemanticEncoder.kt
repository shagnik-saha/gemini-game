package com.example.engine

import java.util.zip.CRC32
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure-Kotlin 128-dim English semantic concept encoder mirrored 1:1 with tools/semantic_vocab.py.
 * Runs 100% offline in < 0.2 ms per user query with zero external dependencies.
 */
object SemanticEncoder {

  private val STOPWORDS: Set<String> = setOf(
    "a", "an", "the", "is", "are", "was", "were", "be", "been", "being",
    "have", "has", "had", "do", "does", "did", "will", "would", "could",
    "should", "may", "might", "can", "to", "of", "in", "for", "on", "with",
    "at", "by", "from", "as", "into", "through", "during", "before", "after",
    "above", "below", "between", "out", "off", "over", "under", "again",
    "then", "once", "here", "there", "all", "any", "both", "each", "few",
    "more", "most", "other", "some", "such", "no", "nor", "not", "only",
    "own", "same", "so", "than", "too", "very", "just", "now", "it", "its",
    "this", "that", "these", "those", "i", "me", "my", "you", "your", "we",
    "our", "they", "them", "their", "he", "she", "him", "her", "his", "and",
    "but", "or", "if", "because", "while", "about", "what", "which", "who",
    "whom", "whose", "when", "where", "why", "how", "really", "actually",
    "tell", "please", "ever", "anything", "something", "everything", "nothing"
  )

  private val CONCEPT_CLUSTERS: List<List<String>> = listOf(
    listOf("know", "knowledge", "fact", "learn", "understand", "study", "read", "data", "proof", "evidence", "info", "truth"),
    listOf("skill", "train", "practice", "craft", "ability", "expert", "hand", "tool", "repair", "operate", "method", "technique"),
    listOf("role", "job", "work", "career", "duty", "title", "badge", "identity", "profession", "responsibility", "position", "shift"),
    listOf("capable", "confidence", "able", "doubt", "weak", "strong", "helpless", "competence", "handle", "cope", "manage", "fail"),
    listOf("optimism", "hope", "bright", "better", "survive", "faith", "tomorrow", "chance", "recover", "persist", "endure", "light"),
    listOf("consequence", "cost", "price", "damage", "risk", "result", "outcome", "impact", "hurt", "harm", "pay", "fallout"),
    listOf("reward", "reinforce", "praise", "punish", "habit", "incentive", "thank", "recognition", "relief", "routine", "payoff", "comfort"),
    listOf("intend", "intention", "plan", "decide", "choose", "vow", "promise", "commit", "resolve", "mean", "purpose", "refuse"),
    listOf("goal", "aim", "dream", "target", "priority", "mission", "wish", "future", "build", "save", "protect", "finish"),
    listOf("memory", "remember", "forget", "recall", "attention", "focus", "mind", "thought", "blur", "flashback", "notice", "missed"),
    listOf("environment", "place", "room", "building", "resource", "supply", "power", "equipment", "weather", "cold", "dark", "street"),
    listOf("social", "people", "friend", "crowd", "team", "neighbor", "boss", "colleague", "family", "pressure", "expect", "community"),
    listOf("emotion", "feel", "feeling", "heart", "soul", "mood", "breakdown", "cry", "tears", "ache", "numb", "heavy"),
    listOf("fear", "afraid", "scared", "panic", "terror", "dread", "fright", "anxious", "anxiety", "nervous", "worry", "tremble"),
    listOf("anger", "angry", "furious", "rage", "hate", "resent", "bitter", "shout", "slam", "temper", "blame", "mad"),
    listOf("guilt", "shame", "regret", "sorry", "fault", "remorse", "forgive", "sin", "confess", "haunt", "mistake", "culprit"),
    listOf("grief", "loss", "lost", "die", "dead", "death", "grave", "funeral", "mourn", "miss", "gone", "empty"),
    listOf("shy", "embarrass", "awkward", "quiet", "hide", "hesitate", "stammer", "blush", "private", "personal", "expose", "exposed"),
    listOf("shock", "stun", "sudden", "unbelievable", "impossible", "alarm", "gasp", "freeze", "unexpected", "jolt", "startle", "revelation"),
    listOf("confuse", "puzzle", "unclear", "strange", "weird", "bizarre", "lost", "maze", "contradict", "sense", "nonsense", "what"),
    listOf("calm", "peace", "steady", "breathe", "still", "quiet", "patience", "compose", "anchor", "ground", "settle", "silence"),
    listOf("lonely", "alone", "isolate", "solitude", "abandon", "stranger", "nobody", "empty", "silent", "distance", "apart", "disconnected"),
    listOf("proud", "pride", "honor", "dignity", "respect", "stand", "earn", "worth", "courage", "brave", "integrity", "earned"),
    listOf("stress", "pressure", "exhaust", "tired", "burnout", "strain", "crack", "snap", "sleep", "awake", "insomnia", "overwhelm"),
    listOf("mother", "mom", "mama", "maternal", "birth", "parent", "home", "kitchen", "apron", "her", "woman", "matriarch"),
    listOf("father", "dad", "papa", "paternal", "son", "strict", "workshop", "hands", "his", "man", "legacy", "patriarch"),
    listOf("sister", "brother", "sibling", "twin", "childhood", "bunk", "argument", "tease", "older", "younger", "kin", "blood"),
    listOf("partner", "wife", "husband", "spouse", "marriage", "love", "ring", "divorce", "kiss", "bed", "together", "apart"),
    listOf("child", "daughter", "kid", "baby", "boy", "girl", "school", "toy", "protect", "innocent", "youth", "grow"),
    listOf("mentor", "teacher", "professor", "coach", "guide", "lesson", "advice", "warn", "taught", "student", "apprentice", "elder"),
    listOf("friend", "ally", "companion", "buddy", "confidant", "laugh", "shared", "coffee", "bar", "bench", "loyalty", "bond"),
    listOf("rival", "enemy", "opponent", "betray", "stab", "compete", "jealous", "envy", "argue", "feud", "grudge", "accuse"),
    listOf("stranger", "crowd", "civilian", "passenger", "patient", "refugee", "survivor", "victim", "witness", "resident", "public", "mass"),
    listOf("trust", "loyal", "honest", "faithful", "rely", "depend", "secret", "confide", "swear", "keep", "break", "oath"),
    listOf("lie", "lying", "false", "fake", "fabricate", "cover", "forged", "alter", "conceal", "omit", "deceive", "alibi"),
    listOf("confession", "admit", "reveal", "uncover", "expose", "truth", "finally", "actually", "hidden", "buried", "record", "log"),
    listOf("childhood", "young", "kid", "early", "teen", "school", "memory", "years", "ago", "old", "past", "back"),
    listOf("night", "midnight", "dark", "evening", "late", "shift", "shadow", "lamp", "moon", "blackout", "curfew", "stars"),
    listOf("morning", "dawn", "sunrise", "early", "wake", "breakfast", "coffee", "alarm", "day", "light", "begin", "fresh"),
    listOf("rain", "storm", "flood", "water", "ocean", "sea", "wave", "river", "wet", "drown", "tide", "leak"),
    listOf("fire", "burn", "smoke", "ash", "heat", "spark", "melt", "flame", "wire", "short", "explosion", "ember"),
    listOf("cold", "ice", "snow", "winter", "frost", "freeze", "shiver", "coat", "wind", "chill", "arctic", "blanket"),
    listOf("sound", "noise", "voice", "music", "song", "radio", "static", "hum", "alarm", "siren", "echo", "whisper"),
    listOf("sight", "look", "see", "watch", "eye", "photo", "camera", "lens", "screen", "blink", "flash", "blur"),
    listOf("touch", "scar", "burn", "callus", "shake", "tremor", "grip", "hold", "finger", "pulse", "heartbeat", "cold"),
    listOf("smell", "scent", "ozone", "coffee", "salt", "rust", "oil", "dust", "paper", "rain", "metal", "copper"),
    listOf("food", "eat", "meal", "bread", "soup", "ration", "hunger", "hungry", "tea", "table", "plate", "water"),
    listOf("health", "sick", "ill", "medicine", "pill", "hospital", "clinic", "wound", "blood", "pain", "heal", "doctor"),
    listOf("ai", "machine", "overmind", "system", "algorithm", "terminal", "network", "code", "compute", "evaluate", "verdict", "verify"),
    listOf("earth", "world", "humanity", "human", "species", "extinction", "annihilate", "survival", "city", "civilization", "population", "alive"),
    listOf("power", "grid", "electric", "battery", "generator", "solar", "voltage", "breaker", "blackout", "surge", "cable", "relay"),
    listOf("bridge", "tunnel", "road", "train", "metro", "track", "station", "evacuate", "convoy", "bus", "gate", "route"),
    listOf("air", "flight", "plane", "sky", "tower", "radar", "orbit", "satellite", "launch", "signal", "antenna", "beacon"),
    listOf("seed", "plant", "soil", "farm", "harvest", "tree", "forest", "green", "root", "crop", "garden", "blight"),
    listOf("paper", "file", "ledger", "manifest", "memo", "note", "book", "archive", "stamp", "signature", "document", "report"),
    listOf("lock", "key", "vault", "door", "cellar", "basement", "gate", "code", "password", "cipher", "sealed", "hidden"),
    listOf("law", "rule", "protocol", "order", "command", "curfew", "illegal", "permit", "ban", "violate", "break", "compliance"),
    listOf("money", "pay", "salary", "budget", "fund", "debt", "poor", "cost", "grant", "bribe", "price", "afford"),
    listOf("escape", "flee", "run", "hide", "shelter", "defector", "smuggle", "border", "leave", "stay", "rescue", "safe"),
    listOf("sacrifice", "trade", "compromise", "impossible", "triage", "choose", "save", "spare", "cost", "burden", "weigh", "crossroad"),
    listOf("check", "inspect", "verify", "test", "measure", "audit", "monitor", "track", "log", "count", "gauge", "read"),
    listOf("fix", "mend", "patch", "weld", "calibrate", "adjust", "wire", "tune", "seal", "tighten", "replace", "restore"),
    listOf("speak", "say", "talk", "ask", "answer", "tell", "warn", "argue", "beg", "explain", "whisper", "silent"),
    listOf("write", "record", "type", "sign", "erase", "burn", "redact", "scratch", "journal", "letter", "draft", "list"),
    listOf("wait", "delay", "hesitate", "freeze", "pause", "stall", "late", "early", "countdown", "minute", "second", "clock"),
    listOf("repeat", "habit", "daily", "always", "every", "ritual", "check", "three", "twice", "pattern", "compulsion", "routine"),
    listOf("stop", "quit", "refuse", "resist", "block", "shut", "cut", "kill", "end", "halt", "abort", "prevent"),
    listOf("start", "begin", "open", "trigger", "launch", "spark", "first", "origin", "birth", "create", "initiate", "enter"),
    listOf("help", "aid", "assist", "carry", "lift", "comfort", "feed", "cover", "shield", "defend", "support", "stand"),
    listOf("hurt", "wound", "break", "crash", "collapse", "fail", "fail", "crack", "shatter", "destroy", "ruin", "wreck"),
    listOf("keep", "hold", "guard", "save", "store", "preserve", "protect", "hoard", "lock", "treasure", "cling", "retain"),
    listOf("give", "share", "hand", "donate", "offer", "send", "pass", "deliver", "surrender", "release", "let", "forgive"),
    listOf("why", "reason", "motive", "cause", "because", "purpose", "meaning", "explain", "justify", "excuse", "logic", "point"),
    listOf("right", "wrong", "moral", "ethic", "fair", "unfair", "justice", "mercy", "cruel", "kind", "good", "evil"),
    listOf("free", "freedom", "choice", "agency", "control", "puppet", "forced", "consent", "trap", "cage", "prison", "open"),
    listOf("worth", "value", "matter", "deserve", "earn", "redeem", "flaw", "broken", "imperfect", "human", "precious", "meaning"),
    listOf("change", "grow", "transform", "shift", "adapt", "evolve", "different", "anymore", "used", "become", "lesson", "turn"),
    listOf("secret", "hidden", "underground", "cellar", "vault", "locked", "mask", "double", "silent", "unspoken", "shadow", "private"),
    listOf("danger", "threat", "risk", "hazard", "unsafe", "warning", "siren", "red", "critical", "fatal", "edge", "brink"),
    listOf("luck", "chance", "accident", "coincidence", "fate", "random", "miracle", "narrow", "missed", "seconds", "odds", "lucky"),
    listOf("beauty", "art", "violin", "photo", "flower", "star", "sky", "poem", "color", "harmony", "grace", "wonder"),
    listOf("body", "sleep", "breath", "heart", "stomach", "headache", "scar", "nerve", "fatigue", "hunger", "pain", "pulse"),
    listOf("home", "house", "apartment", "porch", "roof", "bed", "window", "neighborhood", "town", "village", "roots", "belong"),
    listOf("travel", "journey", "mile", "road", "harbor", "coast", "mountain", "valley", "desert", "island", "north", "south"),
    listOf("who", "name", "person", "individual", "anyone", "someone", "people", "face", "identity", "called", "known", "self"),
    listOf("where", "location", "place", "sector", "floor", "room", "address", "site", "area", "zone", "spot", "here"),
    listOf("when", "date", "year", "month", "night", "morning", "hour", "before", "after", "time", "moment", "ago"),
    listOf("how", "process", "method", "way", "steps", "manage", "pull", "worked", "built", "did", "mechanism", "trick"),
    listOf("more", "detail", "elaborate", "explain", "deeper", "specifically", "mean", "context", "story", "full", "rest", "continue"),
    listOf("number", "many", "count", "how", "percent", "meter", "volt", "hour", "three", "two", "four", "dozen"),
    listOf("object", "thing", "item", "keep", "pocket", "bag", "desk", "drawer", "box", "case", "watch", "badge"),
    listOf("leader", "commander", "director", "chief", "mayor", "supervisor", "authority", "official", "board", "committee", "council", "boss"),
    listOf("machine_part", "valve", "turbine", "pump", "sensor", "switch", "dial", "tape", "reel", "negative", "lens", "cable"),
    listOf("study_work", "degree", "university", "lab", "thesis", "academy", "exam", "diploma", "research", "library", "notebook", "manual"),
    listOf("weather_env", "fog", "wind", "heat", "dust", "mud", "storm", "lightning", "tide", "current", "pressure", "humidity"),
    listOf("verdict_meta", "humanity", "spare", "judge", "test", "quiz", "pass", "fail", "live", "survive", "deserve", "earth"),
  )

  private val WORD_TO_DIM: Map<String, List<Int>>
  private val STEM_TO_DIM: Map<String, List<Int>>

  init {
    val wMap = HashMap<String, MutableList<Int>>(1024)
    val sMap = HashMap<String, MutableList<Int>>(1024)
    CONCEPT_CLUSTERS.forEachIndexed { idx, cluster ->
      for (w in cluster) {
        wMap.getOrPut(w) { mutableListOf() }.add(idx)
        sMap.getOrPut(lightStem(w)) { mutableListOf() }.add(idx)
      }
    }
    WORD_TO_DIM = wMap
    STEM_TO_DIM = sMap
  }

  private val TOKEN_REGEX = Regex("[a-z0-9]+")

  fun lightStem(word: String): String {
    if (word.length <= 3) return word
    val longSuffixes = arrayOf(
      "ingly", "edly", "iness", "ation", "ition", "ment", "ness",
      "able", "ible", "ings", "less", "full", "ward", "wise"
    )
    for (suf in longSuffixes) {
      if (word.endsWith(suf) && word.length - suf.length >= 3) {
        return word.dropLast(suf.length)
      }
    }
    val medSuffixes = arrayOf(
      "ing", "ies", "ied", "ers", "est", "ous", "ive",
      "ize", "ise", "ful", "ent", "ant", "ism", "ist"
    )
    for (suf in medSuffixes) {
      if (word.endsWith(suf) && word.length - suf.length >= 3) {
        return if (suf == "ies") word.dropLast(3) + "y" else word.dropLast(suf.length)
      }
    }
    if (word.endsWith("ed") && word.length >= 5) return word.dropLast(2)
    if (word.endsWith("es") && word.length >= 5) return word.dropLast(2)
    if (word.endsWith("ly") && word.length >= 5) return word.dropLast(2)
    if (word.endsWith("s") && !word.endsWith("ss") && word.length >= 4) return word.dropLast(1)
    return word
  }

  fun tokenize(text: String): List<String> {
    return TOKEN_REGEX.findAll(text.lowercase())
      .map { it.value }
      .filter { it.length >= 2 && it !in STOPWORDS }
      .toList()
  }

  fun stemmedSet(text: String): Set<String> {
    val out = HashSet<String>()
    for (tok in tokenize(text)) {
      out.add(tok)
      out.add(lightStem(tok))
    }
    return out
  }

  fun encodeVec128(text: String): ByteArray {
    val tokens = tokenize(text)
    if (tokens.isEmpty()) return ByteArray(128)

    val vec = DoubleArray(128)
    val crc = CRC32()

    for (tok in tokens) {
      val stem = lightStem(tok)
      var matched = false
      WORD_TO_DIM[tok]?.let { dims ->
        for (d in dims) vec[d] += 2.2
        matched = true
      }
      STEM_TO_DIM[stem]?.let { dims ->
        for (d in dims) vec[d] += 1.6
        matched = true
      }
      val padded = "^$stem$"
      if (padded.length >= 3) {
        val weight = if (!matched) 1.1 else 0.65
        for (i in 0..(padded.length - 3)) {
          val tri = padded.substring(i, i + 3)
          crc.reset()
          crc.update(tri.toByteArray(Charsets.UTF_8))
          val h = crc.value
          val dim = 96 + (h % 32L).toInt()
          val sign = if (((h ushr 5) and 1L) == 0L) 1.0 else -1.0
          vec[dim] += sign * weight
        }
      }
    }

    var sumSq = 0.0
    for (v in vec) sumSq += v * v
    val norm = sqrt(sumSq)
    if (norm < 1e-6) return ByteArray(128)

    val out = ByteArray(128)
    for (i in 0 until 128) {
      val q = ((vec[i] / norm) * 127.0).roundToInt().coerceIn(-127, 127)
      out[i] = q.toByte()
    }
    return out
  }

  /** Fast dot product of two quantized int8 unit vectors normalized back to [-1f, 1f]. */
  fun cosineSimilarity(a: ByteArray, b: ByteArray): Float {
    if (a.size != 128 || b.size != 128) return 0f
    var dot = 0
    for (i in 0 until 128) {
      dot += a[i].toInt() * b[i].toInt()
    }
    return (dot / (127.0f * 127.0f)).coerceIn(-1f, 1f)
  }
}
