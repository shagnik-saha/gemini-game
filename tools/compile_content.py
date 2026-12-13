"""Automated Content Compiler & Validator for Protocol: Verify.

Generates app/src/main/assets/protocol_verify.db containing:
- 12 Worlds (12 distinct human characters)
- 12 non-repeating TDF domains per World (144 world_domains)
- 100 * W unique, character-anchored life points per domain (93,600 total facts)
- 420 emotional deflections (105 each for ANGER, SHYNESS, CONFUSION, SHOCK)
- 432 fair, domain-gated AI Verification Quiz questions (3 per stage x 12 stages x 12 worlds)
"""
import hashlib
import os
import random
import sqlite3
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from deflections_bank import DEFLECTIONS
from semantic_vocab import encode_vec128
from world_blueprints import TDF_DOMAINS, WORLDS


DOMAIN_LENSES = {
    "KNOWLEDGE": [
        ("technical threshold", "what actually breaks first", "how the system behaves under stress",
         "learned the hard way", "manual notes vs official specs", "quiet fact nobody printed",
         "early warning signs", "numbers memorized by heart"),
        [
            "In {place}, I learned {fact_core} while keeping {obj} within reach.",
            "Before the grid failed, {person} drilled into me that {fact_core} around {place}.",
            "Everyone skimmed the manual, yet {event} proved {fact_core}—I keep that beside {obj}.",
            "You can't fake knowing {fact_core}; after {event} in {place}, it stayed etched in my head.",
            "My notes in {obj} still mark why {fact_core} mattered whenever {person} checked in.",
            "People outside {place} never realized {fact_core}, even right before {event}.",
        ],
        [
            "Knows {fact_core} from hands-on time at {place}.",
            "Verified with {person} that {fact_core} during {event}.",
            "Recorded {fact_core} alongside {obj} in case digital logs failed.",
            "Understands why {fact_core} shaped decisions around {place}.",
        ],
        "know facts truth learn study data specs manual warning proof understand explain"
    ],
    "SKILLS": [
        ("muscle memory", "improvised repair", "reading pressure by touch",
         "calm pacing under noise", "steady grip in dim light", "teaching others step by step",
         "listening for subtle flaws", "working without screens"),
        [
            "Even blindfolded at {place}, my hands still know {skill_act} with {obj}.",
            "{person} watched me pull off {skill_act} during {event} when automated gauges died.",
            "Years of {ritual} trained me for {skill_act} without needing clean light.",
            "When panic hit {place}, falling back on {skill_act} kept {obj} steady.",
            "I never boasted about {skill_act}, though it saved us twice around {event}.",
            "Teaching {person} how to handle {skill_act} took patience and scratched knuckles.",
        ],
        [
            "Practiced {skill_act} at {place} until it became pure reflex.",
            "Used {skill_act} with {obj} when digital controls froze during {event}.",
            "Passed {skill_act} techniques on to {person} under pressure.",
            "Relies on {skill_act} paired with {ritual} during emergencies.",
        ],
        "skill craft able repair handle technique hands practice train operate method fix"
    ],
    "IDENTITY": [
        ("duty vs self", "quiet pride", "hidden vulnerability",
         "how strangers see them", "carrying an old badge", "role inside the family",
         "refusing fake titles", "who they are off shift"),
        [
            "Putting on my coat at {place} turns me into someone {person} relies on, even when I feel hollowed out.",
            "People only remember my job title after {event}, never the person still holding {obj}.",
            "I kept {ritual} strictly private because it reminded me I existed beyond duty at {place}.",
            "Working alongside {person} forced me to admit who I become when sirens stop.",
            "This role cost me easy mornings, yet without {place} I barely recognize my own shadow.",
            "I'm not a hero—just somebody who didn't walk away from {obj} during {event}.",
        ],
        [
            "Identifies strongly with responsibility at {place} despite private exhaustion.",
            "Separates public role around {person} from private habits like {ritual}.",
            "Carries {obj} as an anchor to who they were before {event}.",
            "Wrestles with whether duty at {place} swallowed the rest of their life.",
        ],
        "who role job duty identity person self badge title proud humble mask"
    ],
    "CAPABILITIES": [
        ("self-doubt in silence", "unexpected grit", "physical limits",
         "fear of freezing", "comparing self to peers", "confidence under tools",
         "imposter dread", "what shakes composure"),
        [
            "Outwardly I look steady at {place}, yet after {event} I caught myself doubting I could hold {obj} straight.",
            "{person} thinks I never rattle; they didn't see me bracing against the wall before {ritual}.",
            "Give me concrete work near {place} and I deliver—ask me to bluff through {event} and I crack.",
            "Age and exhaustion catch up quietly, though {obj} still responds when I force breath slow.",
            "I underestimated how much strain {person} and I could absorb until {event} tested every seam.",
            "Confidence isn't loud; mine mostly means standing back up beside {obj} after a bad hour.",
        ],
        [
            "Doubts personal stamina secretly despite appearing composed to {person}.",
            "Feels most capable when handling tangible tasks with {obj} at {place}.",
            "Struggled with self-doubt following {event}, steady only through {ritual}.",
            "Recognizes real physical limits while refusing to quit on {person}.",
        ],
        "capable confidence doubt strong weak handle manage freeze afraid fail ability"
    ],
    "OPTIMISM": [
        ("stubborn small spark", "refusing despair", "ordinary kindness",
         "hoping for spring", "unexpected resilience", "protecting humor",
         "belief in repair", "morning light"),
        [
            "Even in dark hours at {place}, watching {person} carry on without cruelty keeps hope breathing.",
            "After {event}, I thought hope was naive—then small mercies around {obj} proved me wrong.",
            "Maybe survival isn't grand miracles; maybe it's {ritual} and sharing what little reaches {place}.",
            "I still picture {person} laughing past {event}, and that picture refuses to go dim.",
            "Humans patch broken things poorly, loudly, and lovingly—that's why I still bet on tomorrow.",
            "Holding {obj} at dawn makes me stubborn enough to believe another peaceful week exists.",
        ],
        [
            "Draws quiet hope from {person}'s everyday decency around {place}.",
            "Believes flawed human repair and {ritual} outlast sterile despair.",
            "Refuses cynicism after seeing resilience shine during {event}.",
            "Keeps {obj} as a tangible sign that tomorrow remains worth building.",
        ],
        "hope optimism future survive bright better faith light smile endure tomorrow"
    ],
    "CONSEQUENCES": [
        ("rippling cost", "collateral fear", "weight of a signature",
         "silent trade-off", "delayed fallout", "protecting bystanders",
         "if truth leaks", "counting what was lost"),
        [
            "Every shortcut near {place} sends ripples straight toward {person} weeks later.",
            "I still lie awake calculating what happens to {person} if my choices around {event} surface.",
            "Protecting {obj} came at a steep price, and pretending nobody paid it would be cowardly.",
            "One careless line on a log in {place} hurts innocent people far beyond {event}.",
            "I accepted the fallout on my own shoulders so {person} wouldn't take the blast.",
            "People talk about risk cleanly until {event} puts a real face beside {obj}.",
        ],
        [
            "Weighs downstream harm to {person} before speaking about {event}.",
            "Fears careless disclosures at {place} could endanger vulnerable bystanders.",
            "Carries heavy awareness of trade-offs tied to {obj}.",
            "Accepts personal fallout rather than shifting blame onto {person}.",
        ],
        "consequence cost risk damage fallout price impact hurt harm blame outcome"
    ],
    "REINFORCEMENT": [
        ("grounding habit", "small relief", "exhaustion loop",
         "sensory comfort", "ritual under dread", "earned pride",
         "compulsive checking", "tiny rewards"),
        [
            "Whenever dread spikes at {place}, {ritual} resets my pulse faster than any pep talk.",
            "Hearing one genuine thank-you from {person} kept me going through three brutal weeks past {event}.",
            "Touching {obj} before sleep became automatic—my mind won't clock off without that check.",
            "Small comforts mattered most: warm steam, steady breath, and {ritual} before sunrise.",
            "I punish myself quietly for slips near {event}, even when {person} tells me to rest.",
            "Nothing rewards an endless watch like seeing {place} still standing whole at dawn.",
        ],
        [
            "Uses {ritual} to regulate pulse and panic after shifts at {place}.",
            "Finds genuine motivation in {person}'s safety and quiet gratitude.",
            "Checks {obj} compulsively as a stabilizing loop since {event}.",
            "Learns endurance from small daily reliefs rather than grand praise.",
        ],
        "habit ritual routine comfort relief reward check repeat cope calm daily"
    ],
    "INTENTIONS": [
        ("unspoken vow", "line never crossed", "quiet commitment",
         "amends planned", "refusing coercion", "staying behind",
         "protecting a promise", "next honest step"),
        [
            "After {event}, I swore quietly beside {obj} that I'd never leave {person} holding the bag.",
            "I intend to finish fixing what broke at {place}, whether anyone pins a medal on me or not.",
            "Crossing that line for convenience once was enough; {person} deserves clean truth going forward.",
            "Even if this terminal shuts down dark, my plan remains getting {obj} safely to {person}.",
            "Promises made in whispered rooms at {place} weigh heavier to me than public orders.",
            "I made up my mind during {event}: no hiding behind excuses anymore.",
        ],
        [
            "Committed privately after {event} to shield {person} from further harm.",
            "Intends to deliver {obj} or vital truth regardless of personal verdict.",
            "Drew a firm moral line at {place} against repeating past compromises.",
            "Holds onto quiet vows made to {person} even under interrogation pressure.",
        ],
        "intend intention vow promise swear plan decide refuse commit resolve mean"
    ],
    "GOALS": [
        ("urgent survival task", "unfinished personal debt", "ordinary peace",
         "passing the torch", "protecting loved ones", "simple reunion",
         "leaving clean records", "one quiet morning"),
        [
            "Right now my first priority at {place} is keeping {person} clear of fallout from {event}.",
            "Once this audit ends, I want enough quiet days to hand {obj} back where it belongs.",
            "Forget grand monuments—my goal is training someone honest at {place} before my hands quit.",
            "Everything I'm holding together comes down to one simple aim: seeing {person} safe after {event}.",
            "Before time runs dry, I need the record around {obj} set straight without spin.",
            "Someday I just want an unhurried morning away from {place}, practicing {ritual} in peace.",
        ],
        [
            "Prioritizes {person}'s immediate safety over personal survival.",
            "Aims to settle unfinished truth around {obj} and {event}.",
            "Hopes to pass practical knowledge at {place} to someone trustworthy.",
            "Longs for an ordinary peaceful morning shared with {person}.",
        ],
        "goal priority mission aim dream want wish protect finish future save"
    ],
    "MEMORY": [
        ("sensory flashback", "blurred minute", "kept secret",
         "sharp regret", "split-second call", "face in crowd",
         "unreliable recall", "lingering detail"),
        [
            "I still remember the exact smell at {place} during {event}, though my brain blurs what {person} wore.",
            "At 3 a.m., memory replays {event} frame by frame while my fingers trace {obj}.",
            "I tried locking away how terrified {person} looked near {place}, yet {ritual} brings it right back.",
            "Strange how crisis skips big speeches and burns tiny details—like dust on {obj}—into permanent ink.",
            "Wait—thinking back to {event}, I'm less certain about the exact minute than I pretended earlier.",
            "That split-second choice at {place} split my life cleanly into before and after {event}.",
        ],
        [
            "Retains vivid sensory snapshots of {event} at {place} tied to {obj}.",
            "Replays a split-second decision involving {person} during sleepless hours.",
            "Experiences emotional flashbacks triggered by {ritual} or similar sights.",
            "Notices gaps or self-protective edits around the hardest minutes of {event}.",
        ],
        "memory remember forget recall flashback night regret choice moment detail mind"
    ],
    "ENVIRONMENT": [
        ("sensory atmosphere", "scarce gear", "weather & cold",
         "makeshift shelter", "broken hardware", "physical isolation",
         "hidden corner", "scent of the room"),
        [
            "Around {place}, every draft smells like damp metal and carries echoes from {event}.",
            "We've been patching failing gear with scrap wire while rationing what's left beside {obj}.",
            "Living inside {place} wears on your bones—cold corners, humming lights, zero fresh air.",
            "Since {event}, {place} stopped feeling like a workplace and started feeling like a bunker.",
            "Even {person} remarked how strangely quiet {place} gets right before storms roll through.",
            "I keep {obj} tucked away from moisture because nothing around {place} stays dry long.",
        ],
        [
            "Describes harsh physical conditions and failing equipment inside {place}.",
            "Coping with supply scarcity and improvised repairs since {event}.",
            "Protects {obj} from cold, dampness, or harsh conditions at {place}.",
            "Feels the psychological squeeze of cramped isolation alongside {person}.",
        ],
        "place room building weather cold heat gear supply light dark noise smell"
    ],
    "SOCIAL": [
        ("unspoken loyalty", "strained bond", "peer pressure",
         "shared burden", "missed goodbye", "mentor's echo",
         "protecting kin", "neighborhood trust"),
        [
            "Between me and {person}, half the real conversations happened silently over {obj} at {place}.",
            "{event} tore old friendships in half—some people ran, while {person} stood shoulder to shoulder.",
            "I still carry guilt over how brusquely I brushed off {person} right before {event}.",
            "Expectations from folks around {place} felt crushing until {person} shared the weight.",
            "Even without letters getting through, knowing {person} remembers {ritual} keeps me anchored.",
            "Nobody survives {place} strictly solo; even loners borrow courage from people like {person}.",
        ],
        [
            "Maintains deep unspoken loyalty with {person} forged through {event}.",
            "Carries unresolved guilt or missed words toward {person}.",
            "Experienced tension between institutional pressure at {place} and care for {person}.",
            "Draws quiet courage from shared moments involving {obj} and {ritual}.",
        ],
        "family friend neighbor people team boss pressure bond trust guilt love relationship"
    ],
}

EMOTIONS_LIST = ["CALM", "GUARDED", "VULNERABLE", "DETERMINED", "SHY", "ANGRY", "SHOCKED"]

FACET_ACTIONS = {
    "KNOWLEDGE": [
        "manual pressure thresholds", "blind-spot signal curves", "emergency shutoff order",
        "hidden system tolerances", "unlogged failure rates", "analog backup calibration",
        "thermal drift behavior", "cross-checked field readings", "protocol loopholes",
        "real evacuation bottlenecks", "structural fatigue warnings", "early anomaly timestamps",
    ],
    "SKILLS": [
        "working purely by ear and touch", "manual bypass rigging", "steady crisis triage",
        "reading subtle gauge vibration", "improvising with scrap parts", "calm partner cueing",
        "zero-light navigation", "repairing old brass mechanisms", "keeping hands level under alarm",
        "spotting tampered log entries", "holding rhythm under exhaustion", "fast field stabilization",
    ],
}

TEMPORAL_TAGS = [
    "three winters back", "during that sleepless Tuesday", "right before curfew hit",
    "in the gray hour before dawn", "shortly after the first outage", "on a quiet Sunday watch",
    "halfway through the autumn storm", "back during early training", "on the night sirens failed",
    "just before communications dropped", "late one freezing Thursday", "at the height of the shortage",
    "two weeks prior to the takeover", "during the final supply run",
]

EMOTIONAL_FRAMES = [
    "My chest still tightens slightly thinking about it.",
    "I don't usually say that part out loud.",
    "Looking back, it taught me what actually mattered.",
    "Nobody wrote that line in the official folder.",
    "It sounds ordinary now, yet it kept us standing.",
    "I still catch myself replaying that hour when lights flicker.",
    "That memory feels heavier now than it did that night.",
    "I'm telling you cleanly because hiding it helps nobody.",
    "Sometimes that small moment feels truer than all my credentials.",
    "It left a quiet mark I never bothered explaining before.",
]


def build_domain_facts(world: dict, domain_idx: int, tdf_key: str, target_count: int, rng: random.Random) -> list[dict]:
    facts = []
    used_summaries = set()
    used_replies = set()

    people = world["people"]
    places = world["places"]
    objects = world["objects"]
    events = world["events"]
    rituals = world["rituals"]

    # 1. Add hand-authored core memories for this domain first
    for mem in world["core_memories"]:
        if mem[0] == tdf_key:
            _, summary, reply, status, pair_group = mem
            used_summaries.add(summary)
            used_replies.add(reply)
            hooks = f"{TDF_DOMAINS[tdf_key][0].lower()} {summary} {world['name']} {world['role']}"
            emotion = "GUARDED" if status == "CLAIMED" else ("SHOCKED" if status == "CONTRADICTION" else "CALM")
            facts.append({
                "world_id": world["id"],
                "domain_index": domain_idx,
                "tdf_key": tdf_key,
                "hooks": hooks,
                "summary": summary,
                "reply": reply,
                "emotion_hint": emotion,
                "claim_status": status,
                "pair_group": pair_group,
                "trust_delta": 4 if status == "VERIFIED" else (-3 if status == "CLAIMED" else 7),
                "stress_delta": 2 if status == "VERIFIED" else (6 if status == "CLAIMED" else 10),
                "is_core": 1,
            })

    lens_themes, reply_templates, summary_templates, base_hooks = DOMAIN_LENSES[tdf_key]
    extra_skills = FACET_ACTIONS.get(tdf_key, lens_themes)

    # 2. Synthesize rich, non-repeating biographical entries up to exact target_count (100 * W)
    idx = 0
    while len(facts) < target_count:
        p_name, p_rel, p_desc = people[(idx + domain_idx) % len(people)]
        p2_name, p2_rel, _ = people[(idx * 3 + 2) % len(people)]
        place = places[(idx * 5 + domain_idx) % len(places)]
        obj = objects[(idx * 7 + domain_idx * 2) % len(objects)]
        event = events[(idx * 3 + domain_idx) % len(events)]
        ritual = rituals[(idx * 11 + domain_idx) % len(rituals)]
        theme = lens_themes[(idx + domain_idx) % len(lens_themes)]
        skill_act = extra_skills[(idx * 2 + domain_idx) % len(extra_skills)]
        temporal = TEMPORAL_TAGS[(idx * 5 + world["id"] + domain_idx) % len(TEMPORAL_TAGS)]
        emo_tail = EMOTIONAL_FRAMES[(idx * 3 + domain_idx * 2) % len(EMOTIONAL_FRAMES)]

        r_tmpl = reply_templates[idx % len(reply_templates)]
        s_tmpl = summary_templates[(idx // len(reply_templates)) % len(summary_templates)]

        # Build crisp unique variation so no two entries across all 100*W collide
        angle_tag = f"{theme} ({temporal})"
        fact_core = f"{skill_act} ({theme})"

        raw_reply = r_tmpl.format(
            place=place,
            obj=obj,
            person=p_name,
            event=event,
            ritual=ritual,
            fact_core=fact_core,
            skill_act=skill_act,
        )
        # Add natural human variation to guarantee strict uniqueness up to 1,200/domain
        if idx >= len(reply_templates) * len(summary_templates):
            bridge = f"Thinking back to {temporal} with {p_name} ({p_rel})—{p_desc}—"
            reply = f"{bridge} {raw_reply[0].lower()}{raw_reply[1:]} {emo_tail}"
        else:
            reply = f"{raw_reply} ({temporal.capitalize()}.) {emo_tail}"

        raw_summary = s_tmpl.format(
            place=place,
            obj=obj,
            person=p_name,
            event=event,
            ritual=ritual,
            fact_core=fact_core,
            skill_act=skill_act,
        )
        summary = f"[{angle_tag}] {raw_summary}"

        # Deterministic tie-breaker if collision ever occurs
        salt = 0
        while summary in used_summaries or reply in used_replies:
            salt += 1
            alt_p = people[(idx + salt) % len(people)][0]
            summary = f"[{angle_tag} · #{idx + 1}] {raw_summary} (noted near {alt_p})"
            reply = f"{raw_reply} Specifically {temporal}, {alt_p} and {p_name} saw how {theme} shaped things at {place}. {emo_tail}"

        used_summaries.add(summary)
        used_replies.add(reply)

        # Higher worlds introduce subtle CLAIMED entries (non-blocking) for nuance
        status = "VERIFIED"
        if world["id"] >= 3 and idx % 17 == 5:
            status = "CLAIMED"

        emotion_hint = EMOTIONS_LIST[(idx + domain_idx + world["id"]) % 4]
        hooks = f"{base_hooks} {theme} {p_name} {p_rel} {place} {obj} {event} {ritual} {skill_act} {temporal}"

        facts.append({
            "world_id": world["id"],
            "domain_index": domain_idx,
            "tdf_key": tdf_key,
            "hooks": hooks,
            "summary": summary,
            "reply": reply,
            "emotion_hint": emotion_hint,
            "claim_status": status,
            "pair_group": 0,
            "trust_delta": 2 if status == "VERIFIED" else -1,
            "stress_delta": 1 if status == "VERIFIED" else 3,
            "is_core": 0,
        })
        idx += 1

    assert len(facts) == target_count
    return facts


def build_quiz_questions(world: dict, all_world_facts: list[dict], rng: random.Random) -> list[dict]:
    """Build 3 fair, stage-locked Quiz questions per stage (1..12) = 36 questions per world."""
    questions = []
    domain_order = world["domain_order"]
    other_names = [w["name"] for w in WORLDS if w["id"] != world["id"]]

    # Index core memories by domain_index
    core_by_domain = {}
    for f in all_world_facts:
        if f["is_core"] == 1:
            core_by_domain.setdefault(f["domain_index"], []).append(f)

    for stage in range(1, 13):
        # Stage S unlocks domain_index 1..S. Ensure questions strictly reference <= S!
        active_domains = list(range(1, stage + 1))

        # Q1: Core memory from the newly unlocked domain S
        newest_cores = core_by_domain.get(stage, [])
        core_primary = newest_cores[0] if newest_cores else all_world_facts[0]
        tdf_key = domain_order[stage - 1]
        tdf_title = TDF_DOMAINS[tdf_key][0]

        distractor_people = [p[0] for p in world["people"][:3]]
        distractor_facts = [
            f"They abandoned {world['location']} before any crisis began and never looked back.",
            f"They handed every confidential file directly to {other_names[stage % len(other_names)]} without hesitation.",
            f"They insisted {world['objects'][stage % len(world['objects'])]} had zero personal value.",
        ]
        opts1 = [core_primary["summary"]] + distractor_facts
        correct1 = 0
        # Deterministically rotate correct option slot
        shift1 = (world["id"] + stage) % 4
        opts1 = opts1[-shift1:] + opts1[:-shift1]
        correct1 = shift1

        questions.append({
            "world_id": world["id"],
            "stage": stage,
            "domain_index": stage,
            "prompt": f"[{tdf_title}] Based on {world['name']}'s testimony in this domain, which statement matches the verified record?",
            "option_a": opts1[0],
            "option_b": opts1[1],
            "option_c": opts1[2],
            "option_d": opts1[3],
            "correct_index": correct1,
            "explanation": f"Verified under {tdf_title}: {core_primary['summary']}",
        })

        # Q2: Anchored person / object / event from active domains (1..S)
        sample_dom = stage if stage <= 2 else ((stage * 3) % stage) + 1
        dom_cores = core_by_domain.get(sample_dom, newest_cores)
        anchor_fact = dom_cores[-1] if dom_cores else core_primary
        person_ref = world["people"][(stage - 1) % len(world["people"])]
        wrong_people = [p[0] for i, p in enumerate(world["people"]) if i != ((stage - 1) % len(world["people"]))][:3]
        opts2 = [f"{person_ref[0]} ({person_ref[1]})"] + [f"{wp} (uninvolved stranger)" for wp in wrong_people]
        shift2 = (world["id"] * 2 + stage) % 4
        opts2 = opts2[-shift2:] + opts2[:-shift2]

        questions.append({
            "world_id": world["id"],
            "stage": stage,
            "domain_index": sample_dom,
            "prompt": f"Who is the key personal anchor in {world['name']}'s life {person_ref[2]}?",
            "option_a": opts2[0],
            "option_b": opts2[1],
            "option_c": opts2[2],
            "option_d": opts2[3],
            "correct_index": shift2,
            "explanation": f"{person_ref[0]} is {world['name']}'s {person_ref[1]} {person_ref[2]}.",
        })

        # Q3: Character reality / motive / contradiction check across active domains (1..S)
        # Prefer any CONTRADICTION core fact already unlocked in <= stage!
        unlocked_contradictions = [
            f for d in active_domains for f in core_by_domain.get(d, []) if f["claim_status"] == "CONTRADICTION"
        ]
        if unlocked_contradictions:
            cf = unlocked_contradictions[-1]
            opts3 = [
                cf["summary"],
                f"{world['name']} never withheld anything or altered any record under stress.",
                f"{world['name']} blamed {world['people'][0][0]} entirely and walked out permanently.",
                f"Nothing unusual occurred around {world['events'][stage % len(world['events'])]}.",
            ]
            shift3 = (world["id"] + stage * 3) % 4
            opts3 = opts3[-shift3:] + opts3[:-shift3]
            questions.append({
                "world_id": world["id"],
                "stage": stage,
                "domain_index": cf["domain_index"],
                "prompt": f"Overmind Audit Check: What truth lies beneath {world['name']}'s guarded testimony?",
                "option_a": opts3[0],
                "option_b": opts3[1],
                "option_c": opts3[2],
                "option_d": opts3[3],
                "correct_index": shift3,
                "explanation": f"Truth verified: {cf['summary']}",
            })
        else:
            obj_ref = world["objects"][(stage - 1) % len(world["objects"])]
            place_ref = world["places"][(stage - 1) % len(world["places"])]
            opts3 = [
                f"{world['name']} operates from {place_ref} and relies on {obj_ref}.",
                f"{world['name']} lives comfortably in an orbital palace with unlimited supplies.",
                f"{world['name']} destroyed {obj_ref} years ago to erase human memory.",
                f"{world['name']} works purely as an automated clerk with no emotional ties.",
            ]
            shift3 = (world["id"] + stage * 3) % 4
            opts3 = opts3[-shift3:] + opts3[:-shift3]
            questions.append({
                "world_id": world["id"],
                "stage": stage,
                "domain_index": stage,
                "prompt": f"Verification Probe: Which description accurately grounds {world['name']}'s lived reality?",
                "option_a": opts3[0],
                "option_b": opts3[1],
                "option_c": opts3[2],
                "option_d": opts3[3],
                "correct_index": shift3,
                "explanation": f"{world['name']} ({world['role']}) is anchored at {place_ref} with {obj_ref}.",
            })

    assert len(questions) == 36
    return questions


def compile_database(out_path: str):
    t0 = time.time()
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    if os.path.exists(out_path):
        os.remove(out_path)

    conn = sqlite3.connect(out_path)
    cur = conn.cursor()

    cur.executescript("""
    PRAGMA journal_mode = OFF;
    PRAGMA synchronous = OFF;
    PRAGMA temp_store = MEMORY;

    CREATE TABLE worlds (
        id INTEGER PRIMARY KEY,
        name TEXT NOT NULL,
        age INTEGER NOT NULL,
        role TEXT NOT NULL,
        location TEXT NOT NULL,
        tagline TEXT NOT NULL,
        primary_hex TEXT NOT NULL,
        bg_hex TEXT NOT NULL,
        accent_hex TEXT NOT NULL,
        guard INTEGER NOT NULL,
        deception REAL NOT NULL,
        timer_base_sec INTEGER NOT NULL,
        portrait_style INTEGER NOT NULL
    );

    CREATE TABLE world_domains (
        world_id INTEGER NOT NULL,
        domain_index INTEGER NOT NULL,
        tdf_key TEXT NOT NULL,
        display_name TEXT NOT NULL,
        brief_desc TEXT NOT NULL,
        PRIMARY KEY (world_id, domain_index)
    );

    CREATE TABLE facts (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        world_id INTEGER NOT NULL,
        domain_index INTEGER NOT NULL,
        tdf_key TEXT NOT NULL,
        hooks TEXT NOT NULL,
        summary TEXT NOT NULL,
        reply TEXT NOT NULL,
        emotion_hint TEXT NOT NULL,
        claim_status TEXT NOT NULL,
        pair_fact_id INTEGER NOT NULL DEFAULT 0,
        trust_delta INTEGER NOT NULL,
        stress_delta INTEGER NOT NULL,
        is_core INTEGER NOT NULL,
        vec128 BLOB NOT NULL
    );

    CREATE TABLE deflections (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        emotion TEXT NOT NULL,
        text TEXT NOT NULL
    );

    CREATE TABLE quiz_questions (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        world_id INTEGER NOT NULL,
        stage INTEGER NOT NULL,
        domain_index INTEGER NOT NULL,
        prompt TEXT NOT NULL,
        option_a TEXT NOT NULL,
        option_b TEXT NOT NULL,
        option_c TEXT NOT NULL,
        option_d TEXT NOT NULL,
        correct_index INTEGER NOT NULL,
        explanation TEXT NOT NULL
    );
    """)

    # Insert Deflections and validate >= 100 per emotion
    deflection_rows = []
    for emotion, lines in DEFLECTIONS.items():
        unique_lines = list(dict.fromkeys(lines))
        assert len(unique_lines) >= 100, f"Emotion {emotion} has only {len(unique_lines)} unique lines!"
        for line in unique_lines:
            deflection_rows.append((emotion, line))
    cur.executemany("INSERT INTO deflections (emotion, text) VALUES (?, ?)", deflection_rows)

    total_facts = 0
    total_quiz = 0
    rng = random.Random(42026)

    for world in WORLDS:
        w_id = world["id"]
        assert len(world["domain_order"]) == 12
        assert len(set(world["domain_order"])) == 12, f"World {w_id} repeats TDF domains!"

        cur.execute(
            "INSERT INTO worlds VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            (
                w_id, world["name"], world["age"], world["role"], world["location"],
                world["tagline"], world["primary_hex"], world["bg_hex"], world["accent_hex"],
                world["guard"], world["deception"], world["timer_base_sec"], world["portrait_style"]
            ),
        )

        world_facts = []
        for dom_idx, tdf_key in enumerate(world["domain_order"], start=1):
            disp, desc = TDF_DOMAINS[tdf_key]
            cur.execute(
                "INSERT INTO world_domains VALUES (?, ?, ?, ?, ?)",
                (w_id, dom_idx, tdf_key, disp, desc),
            )
            target_n = 100 * w_id
            dom_facts = build_domain_facts(world, dom_idx, tdf_key, target_n, rng)
            assert len(dom_facts) == target_n
            world_facts.extend(dom_facts)

        # Assign real DB IDs and link paired CLAIMED <-> CONTRADICTION facts
        start_id = total_facts + 1
        pair_groups = {}
        for offset, f in enumerate(world_facts):
            fid = start_id + offset
            f["db_id"] = fid
            if f["pair_group"] > 0:
                pair_groups.setdefault(f["pair_group"], []).append(f)

        for grp_facts in pair_groups.values():
            if len(grp_facts) == 2:
                grp_facts[0]["pair_fact_id"] = grp_facts[1]["db_id"]
                grp_facts[1]["pair_fact_id"] = grp_facts[0]["db_id"]

        fact_tuples = []
        for f in world_facts:
            vec = encode_vec128(f"{f['hooks']} {f['summary']} {f['reply']}")
            fact_tuples.append((
                f["db_id"], f["world_id"], f["domain_index"], f["tdf_key"],
                f["hooks"], f["summary"], f["reply"], f["emotion_hint"],
                f["claim_status"], f.get("pair_fact_id", 0),
                f["trust_delta"], f["stress_delta"], f["is_core"], vec
            ))

        cur.executemany(
            "INSERT INTO facts (id, world_id, domain_index, tdf_key, hooks, summary, reply, emotion_hint, claim_status, pair_fact_id, trust_delta, stress_delta, is_core, vec128) "
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            fact_tuples,
        )
        total_facts += len(world_facts)

        quiz_rows = build_quiz_questions(world, world_facts, rng)
        cur.executemany(
            "INSERT INTO quiz_questions (world_id, stage, domain_index, prompt, option_a, option_b, option_c, option_d, correct_index, explanation) "
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            [
                (q["world_id"], q["stage"], q["domain_index"], q["prompt"],
                 q["option_a"], q["option_b"], q["option_c"], q["option_d"],
                 q["correct_index"], q["explanation"])
                for q in quiz_rows
            ],
        )
        total_quiz += len(quiz_rows)

    cur.executescript("""
    CREATE INDEX idx_facts_world_domain ON facts (world_id, domain_index);
    CREATE INDEX idx_quiz_world_stage ON quiz_questions (world_id, stage);
    CREATE INDEX idx_deflections_emotion ON deflections (emotion);
    VACUUM;
    """)

    conn.commit()
    conn.close()

    elapsed = time.time() - t0
    size_mb = os.path.getsize(out_path) / (1024 * 1024)
    print(f"VALIDATION_OK: worlds=12 facts={total_facts} deflections={len(deflection_rows)} quiz={total_quiz} size_mb={size_mb:.2f} elapsed={elapsed:.2f}s")
    assert total_facts == 93600, f"Expected 93600 facts, got {total_facts}"


if __name__ == "__main__":
    out_db = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "app", "src", "main", "assets", "protocol_verify.db")
    compile_database(out_db)
