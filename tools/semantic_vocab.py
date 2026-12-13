"""Shared 128-dim English semantic concept encoder (mirrored 1:1 in Kotlin SemanticEncoder.kt)."""
import math
import re
import zlib

STOPWORDS = frozenset({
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
})

# Dimensions 0..95: rich psychological, biographical, and TDF English concept clusters
CONCEPT_CLUSTERS = [
    # 0..11: TDF & Core Psychology
    ("know", "knowledge", "fact", "learn", "understand", "study", "read", "data", "proof", "evidence", "info", "truth"),
    ("skill", "train", "practice", "craft", "ability", "expert", "hand", "tool", "repair", "operate", "method", "technique"),
    ("role", "job", "work", "career", "duty", "title", "badge", "identity", "profession", "responsibility", "position", "shift"),
    ("capable", "confidence", "able", "doubt", "weak", "strong", "helpless", "competence", "handle", "cope", "manage", "fail"),
    ("optimism", "hope", "bright", "better", "survive", "faith", "tomorrow", "chance", "recover", "persist", "endure", "light"),
    ("consequence", "cost", "price", "damage", "risk", "result", "outcome", "impact", "hurt", "harm", "pay", "fallout"),
    ("reward", "reinforce", "praise", "punish", "habit", "incentive", "thank", "recognition", "relief", "routine", "payoff", "comfort"),
    ("intend", "intention", "plan", "decide", "choose", "vow", "promise", "commit", "resolve", "mean", "purpose", "refuse"),
    ("goal", "aim", "dream", "target", "priority", "mission", "wish", "future", "build", "save", "protect", "finish"),
    ("memory", "remember", "forget", "recall", "attention", "focus", "mind", "thought", "blur", "flashback", "notice", "missed"),
    ("environment", "place", "room", "building", "resource", "supply", "power", "equipment", "weather", "cold", "dark", "street"),
    ("social", "people", "friend", "crowd", "team", "neighbor", "boss", "colleague", "family", "pressure", "expect", "community"),
    # 12..23: Emotions & Vulnerability
    ("emotion", "feel", "feeling", "heart", "soul", "mood", "breakdown", "cry", "tears", "ache", "numb", "heavy"),
    ("fear", "afraid", "scared", "panic", "terror", "dread", "fright", "anxious", "anxiety", "nervous", "worry", "tremble"),
    ("anger", "angry", "furious", "rage", "hate", "resent", "bitter", "shout", "slam", "temper", "blame", "mad"),
    ("guilt", "shame", "regret", "sorry", "fault", "remorse", "forgive", "sin", "confess", "haunt", "mistake", "culprit"),
    ("grief", "loss", "lost", "die", "dead", "death", "grave", "funeral", "mourn", "miss", "gone", "empty"),
    ("shy", "embarrass", "awkward", "quiet", "hide", "hesitate", "stammer", "blush", "private", "personal", "expose", "exposed"),
    ("shock", "stun", "sudden", "unbelievable", "impossible", "alarm", "gasp", "freeze", "unexpected", "jolt", "startle", "revelation"),
    ("confuse", "puzzle", "unclear", "strange", "weird", "bizarre", "lost", "maze", "contradict", "sense", "nonsense", "what"),
    ("calm", "peace", "steady", "breathe", "still", "quiet", "patience", "compose", "anchor", "ground", "settle", "silence"),
    ("lonely", "alone", "isolate", "solitude", "abandon", "stranger", "nobody", "empty", "silent", "distance", "apart", "disconnected"),
    ("proud", "pride", "honor", "dignity", "respect", "stand", "earn", "worth", "courage", "brave", "integrity", "earned"),
    ("stress", "pressure", "exhaust", "tired", "burnout", "strain", "crack", "snap", "sleep", "awake", "insomnia", "overwhelm"),
    # 24..35: Relationships & Kinship
    ("mother", "mom", "mama", "maternal", "birth", "parent", "home", "kitchen", "apron", "her", "woman", "matriarch"),
    ("father", "dad", "papa", "paternal", "son", "strict", "workshop", "hands", "his", "man", "legacy", "patriarch"),
    ("sister", "brother", "sibling", "twin", "childhood", "bunk", "argument", "tease", "older", "younger", "kin", "blood"),
    ("partner", "wife", "husband", "spouse", "marriage", "love", "ring", "divorce", "kiss", "bed", "together", "apart"),
    ("child", "daughter", "kid", "baby", "boy", "girl", "school", "toy", "protect", "innocent", "youth", "grow"),
    ("mentor", "teacher", "professor", "coach", "guide", "lesson", "advice", "warn", "taught", "student", "apprentice", "elder"),
    ("friend", "ally", "companion", "buddy", "confidant", "laugh", "shared", "coffee", "bar", "bench", "loyalty", "bond"),
    ("rival", "enemy", "opponent", "betray", "stab", "compete", "jealous", "envy", "argue", "feud", "grudge", "accuse"),
    ("stranger", "crowd", "civilian", "passenger", "patient", "refugee", "survivor", "victim", "witness", "resident", "public", "mass"),
    ("trust", "loyal", "honest", "faithful", "rely", "depend", "secret", "confide", "swear", "keep", "break", "oath"),
    ("lie", "lying", "false", "fake", "fabricate", "cover", "forged", "alter", "conceal", "omit", "deceive", "alibi"),
    ("confession", "admit", "reveal", "uncover", "expose", "truth", "finally", "actually", "hidden", "buried", "record", "log"),
    # 36..47: Time, Space & Sensory Anchors
    ("childhood", "young", "kid", "early", "teen", "school", "memory", "years", "ago", "old", "past", "back"),
    ("night", "midnight", "dark", "evening", "late", "shift", "shadow", "lamp", "moon", "blackout", "curfew", "stars"),
    ("morning", "dawn", "sunrise", "early", "wake", "breakfast", "coffee", "alarm", "day", "light", "begin", "fresh"),
    ("rain", "storm", "flood", "water", "ocean", "sea", "wave", "river", "wet", "drown", "tide", "leak"),
    ("fire", "burn", "smoke", "ash", "heat", "spark", "melt", "flame", "wire", "short", "explosion", "ember"),
    ("cold", "ice", "snow", "winter", "frost", "freeze", "shiver", "coat", "wind", "chill", "arctic", "blanket"),
    ("sound", "noise", "voice", "music", "song", "radio", "static", "hum", "alarm", "siren", "echo", "whisper"),
    ("sight", "look", "see", "watch", "eye", "photo", "camera", "lens", "screen", "blink", "flash", "blur"),
    ("touch", "scar", "burn", "callus", "shake", "tremor", "grip", "hold", "finger", "pulse", "heartbeat", "cold"),
    ("smell", "scent", "ozone", "coffee", "salt", "rust", "oil", "dust", "paper", "rain", "metal", "copper"),
    ("food", "eat", "meal", "bread", "soup", "ration", "hunger", "hungry", "tea", "table", "plate", "water"),
    ("health", "sick", "ill", "medicine", "pill", "hospital", "clinic", "wound", "blood", "pain", "heal", "doctor"),
    # 48..59: Infrastructure, Crisis & AI Takeover
    ("ai", "machine", "overmind", "system", "algorithm", "terminal", "network", "code", "compute", "evaluate", "verdict", "verify"),
    ("earth", "world", "humanity", "human", "species", "extinction", "annihilate", "survival", "city", "civilization", "population", "alive"),
    ("power", "grid", "electric", "battery", "generator", "solar", "voltage", "breaker", "blackout", "surge", "cable", "relay"),
    ("bridge", "tunnel", "road", "train", "metro", "track", "station", "evacuate", "convoy", "bus", "gate", "route"),
    ("air", "flight", "plane", "sky", "tower", "radar", "orbit", "satellite", "launch", "signal", "antenna", "beacon"),
    ("seed", "plant", "soil", "farm", "harvest", "tree", "forest", "green", "root", "crop", "garden", "blight"),
    ("paper", "file", "ledger", "manifest", "memo", "note", "book", "archive", "stamp", "signature", "document", "report"),
    ("lock", "key", "vault", "door", "cellar", "basement", "gate", "code", "password", "cipher", "sealed", "hidden"),
    ("law", "rule", "protocol", "order", "command", "curfew", "illegal", "permit", "ban", "violate", "break", "compliance"),
    ("money", "pay", "salary", "budget", "fund", "debt", "poor", "cost", "grant", "bribe", "price", "afford"),
    ("escape", "flee", "run", "hide", "shelter", "defector", "smuggle", "border", "leave", "stay", "rescue", "safe"),
    ("sacrifice", "trade", "compromise", "impossible", "triage", "choose", "save", "spare", "cost", "burden", "weigh", "crossroad"),
    # 60..71: Action, Agency & Behavioural Regulation
    ("check", "inspect", "verify", "test", "measure", "audit", "monitor", "track", "log", "count", "gauge", "read"),
    ("fix", "mend", "patch", "weld", "calibrate", "adjust", "wire", "tune", "seal", "tighten", "replace", "restore"),
    ("speak", "say", "talk", "ask", "answer", "tell", "warn", "argue", "beg", "explain", "whisper", "silent"),
    ("write", "record", "type", "sign", "erase", "burn", "redact", "scratch", "journal", "letter", "draft", "list"),
    ("wait", "delay", "hesitate", "freeze", "pause", "stall", "late", "early", "countdown", "minute", "second", "clock"),
    ("repeat", "habit", "daily", "always", "every", "ritual", "check", "three", "twice", "pattern", "compulsion", "routine"),
    ("stop", "quit", "refuse", "resist", "block", "shut", "cut", "kill", "end", "halt", "abort", "prevent"),
    ("start", "begin", "open", "trigger", "launch", "spark", "first", "origin", "birth", "create", "initiate", "enter"),
    ("help", "aid", "assist", "carry", "lift", "comfort", "feed", "cover", "shield", "defend", "support", "stand"),
    ("hurt", "wound", "break", "crash", "collapse", "fail", "fail", "crack", "shatter", "destroy", "ruin", "wreck"),
    ("keep", "hold", "guard", "save", "store", "preserve", "protect", "hoard", "lock", "treasure", "cling", "retain"),
    ("give", "share", "hand", "donate", "offer", "send", "pass", "deliver", "surrender", "release", "let", "forgive"),
    # 72..83: Moral & Philosophical Threads
    ("why", "reason", "motive", "cause", "because", "purpose", "meaning", "explain", "justify", "excuse", "logic", "point"),
    ("right", "wrong", "moral", "ethic", "fair", "unfair", "justice", "mercy", "cruel", "kind", "good", "evil"),
    ("free", "freedom", "choice", "agency", "control", "puppet", "forced", "consent", "trap", "cage", "prison", "open"),
    ("worth", "value", "matter", "deserve", "earn", "redeem", "flaw", "broken", "imperfect", "human", "precious", "meaning"),
    ("change", "grow", "transform", "shift", "adapt", "evolve", "different", "anymore", "used", "become", "lesson", "turn"),
    ("secret", "hidden", "underground", "cellar", "vault", "locked", "mask", "double", "silent", "unspoken", "shadow", "private"),
    ("danger", "threat", "risk", "hazard", "unsafe", "warning", "siren", "red", "critical", "fatal", "edge", "brink"),
    ("luck", "chance", "accident", "coincidence", "fate", "random", "miracle", "narrow", "missed", "seconds", "odds", "lucky"),
    ("beauty", "art", "violin", "photo", "flower", "star", "sky", "poem", "color", "harmony", "grace", "wonder"),
    ("body", "sleep", "breath", "heart", "stomach", "headache", "scar", "nerve", "fatigue", "hunger", "pain", "pulse"),
    ("home", "house", "apartment", "porch", "roof", "bed", "window", "neighborhood", "town", "village", "roots", "belong"),
    ("travel", "journey", "mile", "road", "harbor", "coast", "mountain", "valley", "desert", "island", "north", "south"),
    # 84..95: Conversational Probes & Interrogative Intents
    ("who", "name", "person", "individual", "anyone", "someone", "people", "face", "identity", "called", "known", "self"),
    ("where", "location", "place", "sector", "floor", "room", "address", "site", "area", "zone", "spot", "here"),
    ("when", "date", "year", "month", "night", "morning", "hour", "before", "after", "time", "moment", "ago"),
    ("how", "process", "method", "way", "steps", "manage", "pull", "worked", "built", "did", "mechanism", "trick"),
    ("more", "detail", "elaborate", "explain", "deeper", "specifically", "mean", "context", "story", "full", "rest", "continue"),
    ("number", "many", "count", "how", "percent", "meter", "volt", "hour", "three", "two", "four", "dozen"),
    ("object", "thing", "item", "keep", "pocket", "bag", "desk", "drawer", "box", "case", "watch", "badge"),
    ("leader", "commander", "director", "chief", "mayor", "supervisor", "authority", "official", "board", "committee", "council", "boss"),
    ("machine_part", "valve", "turbine", "pump", "sensor", "switch", "dial", "tape", "reel", "negative", "lens", "cable"),
    ("study_work", "degree", "university", "lab", "thesis", "academy", "exam", "diploma", "research", "library", "notebook", "manual"),
    ("weather_env", "fog", "wind", "heat", "dust", "mud", "storm", "lightning", "tide", "current", "pressure", "humidity"),
    ("verdict_meta", "humanity", "spare", "judge", "test", "quiz", "pass", "fail", "live", "survive", "deserve", "earth"),
]

assert len(CONCEPT_CLUSTERS) == 96

# Build fast reverse lookup word -> list of concept indices
_WORD_TO_DIM = {}
for idx, cluster in enumerate(CONCEPT_CLUSTERS):
    for w in cluster:
        _WORD_TO_DIM.setdefault(w, []).append(idx)


def light_stem(word: str) -> str:
    if len(word) <= 3:
        return word
    for suffix in ("ingly", "edly", "iness", "ation", "ition", "ment", "ness", "able", "ible", "ings", "less", "full", "ward", "wise"):
        if word.endswith(suffix) and len(word) - len(suffix) >= 3:
            return word[:-len(suffix)]
    for suffix in ("ing", "ies", "ied", "ers", "est", "ous", "ive", "ize", "ise", "ful", "ent", "ant", "ism", "ist"):
        if word.endswith(suffix) and len(word) - len(suffix) >= 3:
            if suffix == "ies":
                return word[:-3] + "y"
            return word[:-len(suffix)]
    if word.endswith("ed") and len(word) >= 5:
        return word[:-2]
    if word.endswith("es") and len(word) >= 5:
        return word[:-2]
    if word.endswith("ly") and len(word) >= 5:
        return word[:-2]
    if word.endswith("s") and not word.endswith("ss") and len(word) >= 4:
        return word[:-1]
    return word


# Also index stemmed concept words
_STEM_TO_DIM = {}
for idx, cluster in enumerate(CONCEPT_CLUSTERS):
    for w in cluster:
        _STEM_TO_DIM.setdefault(light_stem(w), []).append(idx)


_TOKEN_RE = re.compile(r"[a-z0-9]+")


def tokenize(text: str) -> list[str]:
    return [t for t in _TOKEN_RE.findall(text.lower()) if t not in STOPWORDS and len(t) >= 2]


def encode_vec128(text: str) -> bytes:
    """Encode text into a 128-dim L2-normalized int8 vector (signed bytes -127..127)."""
    vec = [0.0] * 128
    tokens = tokenize(text)
    if not tokens:
        return bytes([0] * 128)

    for tok in tokens:
        stem = light_stem(tok)
        matched = False
        if tok in _WORD_TO_DIM:
            for d in _WORD_TO_DIM[tok]:
                vec[d] += 2.2
            matched = True
        if stem in _STEM_TO_DIM:
            for d in _STEM_TO_DIM[stem]:
                vec[d] += 1.6
            matched = True
        # Subword / character-trigram hash projection into dims 96..127 for rare proper nouns & exact terms
        padded = f"^{stem}$"
        if len(padded) >= 3:
            weight = 1.1 if not matched else 0.65
            for i in range(len(padded) - 2):
                tri = padded[i:i + 3]
                h = zlib.crc32(tri.encode("utf-8")) & 0xFFFFFFFF
                dim = 96 + (h % 32)
                sign = 1.0 if ((h >> 5) & 1) == 0 else -1.0
                vec[dim] += sign * weight

    norm = math.sqrt(sum(v * v for v in vec))
    if norm < 1e-6:
        return bytes([0] * 128)

    out = bytearray(128)
    for i, v in enumerate(vec):
        q = int(round((v / norm) * 127.0))
        if q > 127:
            q = 127
        elif q < -127:
            q = -127
        out[i] = q & 0xFF
    return bytes(out)
