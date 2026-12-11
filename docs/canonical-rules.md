# Reality Unfolded — canonical recovery reference
Recovered 2026-12-11. Historical snapshot of Master 1.0 (2026-08-31). Later recovery located Reality_Unfolded_Spell_Language_Master_v1.3_PHYSICS.xlsx (2026-09-06), which supersedes overlapping decisions. Read docs/recovered-master-1.3.md before using this snapshot; notably TOUCH is physical reach, and vocabulary is larger than 110. This is a repository-side recovery summary, not a replacement for the detailed workbook. Historical files: Spec_v3_domain_drain, Spec_v2_locked_domains, Spec_populated, Spec (all 2026-08-24). Master wins on conflicts. All ten Master worksheets were inspected: Vocabulary, Compatibility, Semantic Classes, Example Spells, Domains, Tutorial Spells, Parser Rules, Architecture, Core Rules, Change Log.

## Project invariant
We provide the words and laws; players engineer spells. No hardcoded named spells, no mandatory recipe slots, no special shortcuts for shipped presets. Balance underlying rules, not isolated combinations. Preserve experimentation, including dangerous or inefficient spells, while bounding actual server work.

## Locked core rules (RU-001 through RU-015)
1. Words are reusable semantic primitives; premades compile to primitives.
2. Ordering matters; scope follows earlier state.
3. No mandatory CORE/SHAPE/EFFECT/MODIFIER slots.
4. Semantic inputs must resolve; unusual combinations are not inherently invalid.
5. Multiple manifestations/cores may chain and nest.
6. Runtime safety is separate from grammatical validity; bound/cull/queue execution rather than treating safety caps as lore.
7. No implicit caster immunity; OTHER explicitly excludes caster.
8. A completed cast costs at least one mana (whole-cast floor).
9. AMPLIFY increases power with disproportionately increased mana costs; exact curve TBD.
10. DAMPEN reduces power much faster than mana cost; floor still applies; exact curve TBD.
11. Macros/functions/premades cannot reduce underlying resource requirements.
12. DELAY/TIMER preservation is prepaid; SUSTAIN requires continuous payment, terminating if payment fails.
13. Ability Power is separate from grammar identity; domains are authority, not raw power.
14. Player owns knowledge, Grimoire accesses it, server owns active manifestations.
15. Functions/macros/premades are organizational layers, not privileged operations; exact edit/reference semantics TBD.

## Specified parser semantics
CASTER identifies casting entity; SELF identifies the current manifestation/thing, not the caster. OTHER excludes caster. IMPACT establishes an event context, not intrinsic damage. TOUCH was later locked as caster physical reach (Master 1.2 TOUCH_LOCKED); see recovered-master-1.3.md. EXPLOSION is instantaneous and not a movable persistent object. Scope resolves in order; exact algorithm remains TBD. Persistent forms are distinct from shape, context, selector, material, behavior, trigger, event and operation. The compatibility matrix and tutorial recipes are still TBD: do not invent completed pairwise compatibility or finalized wand types.

## Storage and access
Player-owned server-authoritative spell library, functions, macros, unlocked vocabulary, mana, AP, progression and persistent Marks. The Grimoire is a physical UI key; not the knowledge container. The Spell Workbench is the primary complex graph construction interface. Before Void Embalming, physical access is required as appropriate; after Embalming, the same knowledge is accessed innately without migration. Active manifestations, timers, links and sustained effects are server/world runtime state. Beacons carry physics, lifetime and a downstream execution reference; links use shared group identity, not copied member lists. Compiled spell identity/cache and version strategy are draft.

## Historical Master 1.0 vocabulary status inventory (110; superseded by later additions)
**Locked (19):** BEACON, FLIGHT, REDIRECT, AVOID WALLS, VELOCITY, BLAST, GRAVITY, ANTI-GRAVITY, FLOAT, QUICK LAUNCH, SPLIT, DELAY, TIMER, SUSTAIN, LINK, AMPLIFY, DAMPEN, DOMAIN EXPANSION, EXPANDING.

**Specified (33):** CASTER, SELF, OTHER, AIR, LAND, POSITION, FORM, ORB, WALL, SPHERE, PROJECTILE, HOME, ACCELERATE, DECELERATE, TRANSFER, RETRACE, BOUNCE, SINK, RISE, CONVERGE, SPLINTER, PROPAGATE, CHAIN, CHARGE, TOUCH, IMPACT, EXPLOSION, LIGHTNING, IGNITE, MINE, DETECT, ORE, ROCK.

**Draft (58):** PLAYER, ENTITY, BLOCK, ITEM, NEAREST, WATER, POINT, DIRECTION, DISTANCE, LOOK, LINE, CONE, RING, RAY, RAYCAST, ORBIT, ORBITAL, SKY LAUNCH, ABOVE, PIERCE, REPEAT, FIRST HIT, MISS, PROXIMITY, ATTACH, STORE, RECALL, MARK, LAST ATTACKER, FILTER, HOSTILE, LIVING, UNDEAD, AQUATIC, AERIAL, FLAMMABLE, SUMMONED, ALIVE, SNEAKING, HAS EFFECT, IF, ELSE, COMPARE, NOT, IMPLODE, FREEZE, LIGHT, HEAL, HARM, DISPEL, INVISIBLE, BREAK, PLACE, EXCHANGE, INTERACT, REPAIR, TRANSMUTE, SUMMON.

Specified is not the same as Locked; existing prototype implementation does not change either designation. See the workbook for each word's input/output, persistence, mana and context constraints. Key locked distinctions: FLIGHT is controlled air movement; REDIRECT is course correction, AVOID WALLS is avoidance not phasing; VELOCITY is movement state; BLAST is impulse; GRAVITY/ANTI-GRAVITY apply directional force, FLOAT suspends without inherent vertical acceleration. QUICK LAUNCH demands the next compatible action within 2 ticks. SPLIT duplicates downstream execution, distinct from SPLINTER breaking a manifestation into smaller ones. LINK establishes a shared relationship. AMPLIFY/DAMPEN operate on compatible downstream effects in the Master; prototype postfix syntax is a migration issue, not canon.

## Domains (DOM-001 through DOM-008)
Six locked frameworks: Personal (caster boundary), Dome (grounded hemisphere), Sphere (enclosed pocket), Expansive (territory claimed progressively), Focused (directional/narrow authority), Open (laws on ordinary reality without a sealed barrier). One prepared Domain per player; all anchored to caster; commit 100% of stored mana at invocation; declared conditions must resolve before effects; reduced regeneration after collapse; shared semantic language; no arbitrary semantic word cap for difficulty; successful interactions drain committed mana, not inactive words/unmet conditions. Exact costs, unused reserve handling, exhaustion curve, replacement flow TBD. Any additional active-domain upkeep/regen policy not established here must be reconciled with the workbook before adoption.

Revelation and Malevolent Kitchen are locked Expansive concepts. Court of the Motionless Sun is a locked concept with framework/chain TBD. Edict of Stillness is its motion-triggered law, not a seventh framework. Heisenberg, Alpha and Omega, and unnamed converging projectile Domain are stress-test concepts, not approved executable chains. Ordinary example concepts: Basic Homing Projectile, Angry Rock, Angry Gravel, Voice Stress Test. No named hardcoded implementations.

## Approval boundaries
Do not finalize unknown balance curves, construct/Soul Core mechanics, progression gates, AP scaling, tutorial recipes, compatibility matrix, or functions/macros semantics without supporting design evidence. Engineering budgets are provisional and may be refined with tests. Preserve frozen Tier-0 art (25 cuboids, 13 bones, 256x256 per owner); only front-cover approved reference PNG and placeholder item-model JSON were found at recovered HEAD; complete local asset recovery still needed.
