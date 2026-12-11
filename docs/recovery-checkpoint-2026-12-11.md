# Recovery checkpoint — 2026-12-11
## Repositories and baseline
Primary: anthonyahellman123-cpu/Reality-Unfolded-mc-mod. Reference: anthonyahellman123-cpu/SilentTinkers-Mod_ref. Forge 1.20.1 / Forge 47.3.0 / Java 17. Original refs unchanged. Isolated branch agent/recovery-runtime-hardening-2026-12-11 from 45a3aa8026641c273328bae51b18cb442942b07c (0.7.0-spellcraft-canvas-test-reality). Do not merge main without owner approval. Local PC may contain additional commits/assets; compare before any merge or checkout.

| Original branch | Head | Relation to 91ea67c |
| --- | --- | --- |
| main | 4c65df7 | 8 behind |
| agent/mana-foundation | 397884c | diverged, 1 ahead of main |
| agent/spell-language-poc | 5767332 | 2 behind |
| agent/spellcraft-poc-v1 | 118e922 | 1 behind |
| agent/stage2-spellcraft-void-caster | 91ea67c | 0.5.0-stage2 |
| agent/stage2-smart-spells-context-logic | 82d062b | 2 ahead |
| agent/spellcraft-canvas-test-reality | 45a3aa8 | 10 ahead; 8 beyond Smart Spells |

PRs #1–4 are open drafts. No integration into main. Compare exact head refs, not branch names alone. The mana branch is not an ancestor of the canvas branch. Reuse its mana data/network design selectively rather than blindly merging its scaffold.

## Verified prior tests
[Stage2 run 14](https://github.com/anthonyahellman123-cpu/Reality-Unfolded-mc-mod/actions/runs/33924458843) and [canvas run 34](https://github.com/anthonyahellman123-cpu/Reality-Unfolded-mc-mod/actions/runs/34158661847) both show successful Test and build and Dedicated-server load smoke test steps. Workflow uses Java 17, ./gradlew test build --stacktrace and timeout 120s ./gradlew runServer, checking Done (. This proves build/test/server startup at those historical commits, not interactive play or all spell behaviors. Current workspace has Java 21, no Gradle installation and direct github.com git clone failed DNS; remote GitHub connector writes succeeded. Current patch workflows pending at documentation time.

## Implementation inventory
| System | State at recovered baseline |
| --- | --- |
| Parser, compiler, executor | POC implemented: ordered text parser and freeform visual graph compiler share SpellProgram and WordRegistry; structural compiler deliberately leaves semantic dead ends to runtime. |
| Graphs | Implemented POC: positioned editable nodes, true/false ports, codec, graph analysis, cycles representable. No complete typed semantic system. |
| Manifestations | Server-owned bolt/orb entities with split, impact continuations, homing, gravity, NBT. Program copied to each entity (canonical reference/cache strategy still draft). |
| Mana | Persistent mana/regen/HUD prototype in separate mana-foundation branch; absent from canvas tree, SpellCastService directly begins execution with power 1.0 and no payment. Informational graph costs only. |
| Grimoire evolution | Not present in recovered tree. |
| Tier-0 art | Approved front cover PNG and item model JSON present; complete Blockbench/texture files not found at HEAD. Preserve local art. |
| Gauntlet / visual programmer / slots | Implemented POC: Void Caster, graph editor with palette/inspector, eight player-owned slots, server-side save/select/cast, network snapshots. Live client not verified. |
| Smart spells | Implemented POC: branch-local query, IF, NOT, SENSE, target resolution, delay, release, motion. |
| Functions/macros/premades | Not implemented as canonical organizational layers. |
| Parallel casting and independent controls | No dedicated implementation identified; split/conditional graph flow is not equivalent. |
| Constructs/Soul Cores | Not implemented in recovered tree. |
| Domains | Six frameworks specified; no domain runtime, commitment, upkeep or aftermath code present. |
| Persistent spell behaviors | Partial: entity NBT/homing/gravity/impact and in-memory delay/link services; restart and cross-dimension semantics incomplete. |
| Spell interactions | Partial: shared LinkRuntime and manifestation physics; general spell-to-spell interaction not present. |
| Test Reality | POC: isolated cells in static dimension, persistent procedural definition, disposable world realization; docs/test-reality-architecture.md; dedicated startup passed but actual multiplayer/cleanup not verified. |

### Registered vocabulary (24, implementation is not approval)
Locked implemented POC (6): GRAVITY, ANTI_GRAVITY, SPLIT, DELAY, LINK, AMPLIFY.
Specified implemented POC (8): SELF, ORB, HOME, ACCELERATE, TOUCH, IMPACT, EXPLOSION, IGNITE.
Draft implemented POC (7): BREAK, ENTITY, PLAYER, NEAREST, HOSTILE, IF, NOT.
Legacy POC absent from Master vocabulary (3): BOLT, SENSE, RELEASE.
All others in canonical-rules.md are not registered in this baseline. Do not silently promote draft words.
### Critical gaps / migration risks
- SELF is implemented as caster selection, conflicting with PAR-003. CASTER/OTHER missing; PLAYER/ENTITY default exclusion conflicts with no implicit immunity. Legacy HOME excludes caster. Need versioned semantics/migration preserving saved programs before altering meanings.
- SPLIT presently duplicates existing manifestations, not arbitrary downstream branches. ORB creates standalone entity rather than shaping an existing form. FORM/PROJECTILE/BEACON missing. TOUCH is immediate reach query rather than persistent contact trigger; ACCELERATE applies a one-shot speed multiplier despite its specified continuous behavior. AMPLIFY is postfix and visual compiler only associates direct incoming compatible nodes; canonical downstream scope and nonlinear costs remain unresolved.
- DELAY scheduler is in memory; delayed entity flags persist in NBT, so restart may orphan delay. No prepayment. Link cleanup and cross-level target validity require integration tests.
- Original executor budget was reset by nested split calls. New guard addresses synchronous work only, not across ticks or entire cast lifespan. Current 64-manifestation estimate remains conservative and does not model cycles, repeated resume, or total lifetime work. Do not mistake it for actual spawn limit or grammatical verdict.
- Parser/visual compiler have different argument/amplification restrictions. Keep legacy text compatibility while converging the underlying semantic IR.
- No mana charge in shared cast entry. Restore authoritative mana, make finite/nonnegative spending fail closed, then define graph accounting with delay escrow, branch multiplicity, cycles and per-cast floor. Exact balance curves provisional and require separate approval/verification.
- Inspect Forge block break/interaction permissions, packet rate limiting, stale targets, save corruption, link lifecycle, server unload, and multiplayer dimension cleanup. No mod compatibility verified by startup alone.

## New committed engineering changes
89fbff8: use direct signed bounds for graph coordinates; Math.abs(Integer.MIN_VALUE) overflows.
7063b78: regressions for both axes, min/max int and exact allowed boundaries.
5af720a / a23ac5b: recycle unused graph IDs when the 4095 wire-format range is exhausted; use shared ID constant without renumbering existing nodes.
2d6842d: test thousands of add/remove operations and graph/edge/root round trip.
5b44297: scope 256 executed nodes and max 32 nested resumes across synchronous re-entry; stop split children when no resume budget remains; always clear outer guard; delay cancellation matches stable caster UUID even after logout. Two unit tests for budget sharing and nesting. Limits are POC runtime engineering choices, not canonical magic restrictions. No full runtime stress harness yet.
af10046: manifestation estimate ignores nodes unreachable from the root; iterative visited traversal handles cycles. Tests for disconnected large split chain and cyclic graph estimate. Not proof that runtime cycles are safe across ticks.

## Verification and continuation
Run CI for exact new head, inspect jobs and logs. Do not claim code compiles or tests pass until reported. Current workflow runs: graph fixes #41 (48760019680), synchronous runtime fix #42 (48760403525), later commits trigger additional runs. No live gameplay verified.

Next priorities:
1. Complete CI review and repair any failures. Add Forge GameTests for synchronous split loops, delayed cyclic casts, per-cast/caster/level limits, timeout/cleanup, no detached children or stale contexts. Verify no unlimited work across delay/impact and save/restart.
2. Restore mana foundation selectively (player persistence, regen, HUD sync, server-side spend). Unit-test nonfinite, negative, insufficient, boundary and atomic debit. Shared cast accounting and prepaid delay before adding expensive mechanics. Keep provisional numbers distinct from canonical decisions.
3. Version graph semantics and migrate existing SELF, caster filtering, AMPLIFY and SPLIT; unify compiler and text paths. Separate semantic diagnosis from runtime refusal; graph identity not UI coordinates.
4. Implement approved primitives on shared runtime (form/shape, projectile, beacon, movement, link); don't create named spell classes. Add independent AP and durable cast/reference registry with cleanup.
5. Workbench, persistence, constructs, Domains, progression, final interface after prerequisites. Recover complete frozen Grimoire assets from owner/local source without overwriting.
Manual tests deferred: canvas layout at multiple GUI scales, drag/zoom/wiring/save/select, actual gauntlet use, two players' independent slots and casting, restart persistence, impact/homing/links, permission checks, Test Reality enter/exit/re-entry and crash-safe recovery. Owner does not need to update or launch Minecraft for this recovery pass.
