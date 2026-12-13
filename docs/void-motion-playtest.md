# Reality Unfolded • Void motion playtest

December 13, 2026 | Forge 1.20.1 / 47.3.0 | Java 17 | Private build 0.7.1-void-motion

Development continues from 02638fe on `agent/recovery-runtime-hardening-2026-12-11`. This pass adds 10 words, bringing the registry to 43. Use the same build on the client and server. Protocol 9 carries appearance state and visual events. Previously saved graph and spell formats remain readable.

## First casts

All examples are compositions of registered words. In a development world with command permission, use `/ru inspect` in place of `/ru cast` to see the compiled steps and initial quote. Run `/ru trace` after casting to read up to 16 recent events from your latest cast. The short prefix identifies the branch. Late events from an earlier cast cannot replace this view.

| Input | What to look for |
| --- | --- |
| `/ru cast BOLT FLIGHT BOUNCE SPLIT LINK TIMER(80)` | In an enclosed space, two linked bolts reflect off walls and expire after four seconds if they survive. Entity impacts still end their flight. |
| `/ru cast ORB RISE TIMER(40) SINK TIMER(60)` | The orb rises, changes vertical acceleration after two seconds, then expires three seconds later. |
| `/ru cast ORB DELAY(40) RELEASE RISE TIMER(60)` | Compare the stationary hold brackets with the moving timer dial. |
| `/ru cast ORB SPLIT LINK SUSTAIN TIMER(60)` | Each sibling pays its own upkeep. Watch the pale outer rings and use `/ru links` to check cleanup. |
| `/ru cast BOLT IMPACT TIMER(20) ORE IF ORB TIMER(40)` | A spent bolt holds the point of contact. After one second the block must still match the ores tag for an orb to appear. |
| `/ru cast ENTITY HOSTILE DETECT IF NEAREST POSITION VACUUM DAMPEN` | A match supplies a fixed center for a low-power inward pulse. A miss ends the path. |
| `/ru cast TOUCH ORE IF MINE` | Look at reachable ore with an appropriate pickaxe in your main hand. A gauntlet may be used in the other hand. This changes the world and uses normal tool durability. |
| `/ru cast BOLT IMPACT LAND IF BLAST` | A sturdy hit face permits the outward impulse. |
| `/ru cast ORB TIMER(12) AIR IF VACUUM` | The predicate samples the moving origin after travel. |

## Runtime decisions

The authority remains Master 1.3 PHYSICS. The interpretations and numbers below are private playtest choices. Check the workbook before turning defaults into rules.

| Word | Status in Master | Current behavior and feedback |
| --- | --- | --- |
| POSITION | Specified | Snapshot the center of the selected entity or block, or the available spatial origin. Release the live target, block and query references. The trace records the point. |
| AIR | Specified | Test one loaded cell for empty collision and no fluid. This includes passable cells beyond literal air. Entity occupancy is separate. |
| LAND | Specified | Test the hit face for support. Use the upper face when no face is selected. |
| ORE | Specified | Look up the block in `forge:ores`, including materials contributed by packs or other mods. |
| DETECT | Specified | Test a current selection or filtered query once. Keep the query available to NEAREST. The first match suffices for existence checks. |
| MINE | Specified | Harvest a permitted block through the player's game mode. Survival requires a valid main-hand tool when the block needs one. Normal loot, wear and creative rules apply. |
| TIMER | Locked | Prepay the wait. A moving form continues to travel. With a successor, run the next segment once. With no successor, expire the form. An already spent impact waits at contact. |
| FLIGHT | Locked | Remove the current gravity influence and preserve speed against air drag. Vertical drift, steering and later explicit speed changes remain. |
| BOUNCE | Specified | Reflect the incoming velocity component at block faces. A violet contact burst marks the rebound. A previously armed IMPACT runs once. Another trigger needs another explicit IMPACT. |
| DAMPEN | Locked | The prototype uses the existing postfix convention. Each suffix quarters the compatible operation's power. Its own price declines more slowly. The inspector and trace display power. |

Space predicates feed the current condition for IF and NOT. They preserve the selected subject. An unresolved selection cannot supply a fallback POSITION. TOUCH checks current caster aim and physical reach. BREAK now uses the player's normal break path as well, including Forge cancellation and unbreakable-block checks. Unlike MINE, the draft BREAK can remove a block with an unsuitable tool and forfeit drops.

DELAY and TIMER share a provisional 1–200 tick parameter. Each costs 2 mana plus one per started second of preservation. Finite casts reserve the whole quote at cast time. Cycles must cross a paid boundary on every repeating path and prepay each next segment. TIMER does not grant the legacy RELEASE flag. SUSTAIN continues to purchase its own windows. Pending callbacks are ephemeral. Removing a form cancels its callbacks, and stranded NBT loads fail closed.

DAMPEN scales the base price of the affected operation by the fourth root of its reduced power, rounded to the nearest whole mana with a one-mana floor. There is no separate surcharge. The discount stays local. Increased power still uses the existing nonlinear quote. Repeated postfix modifiers, including AMPLIFY, now round-trip through the Grimoire and text parser consistently. Previously saved chains may therefore have different effective power and quotes.

## Visual implementation

The shapes and sample paths are original RU code. No imported mod textures, particle definitions, glyphs or rendering classes are required. The [earlier reference notes](private-playtest-motion.md) cover the high-level client trail and server event patterns.

- A hollow tear, four orbiting channels and a tilted orbit identify an ORB. A directional faceted core and fins identify a BOLT. Both draw procedural quads in addition to the original dust trails.
- The server synchronizes hold, timer, upkeep and flight state. Held cores stop rotating. The clock indicates timer activity, without estimating time remaining. A pulsing ring means upkeep is active.
- BLAST and VACUUM show opposite six-tick radial paths. A targeted BLAST shows a narrow directional path. Only the server applies forces. Clients limit queued events and new dust to protect frame time.
- LINK sends one segment per nearby viewer every four server ticks. When both entities are tracked, the renderer joins their interpolated positions and moves four highlights along the thread. Missing endpoints fall back to sampled dust. A stale relation ages out after seven ticks.

## Future Grimoire

Keep the void-touched spellbook presentation on the roadmap. Preserve the approved Tier-0 art, silver channels, indigo binding and central tear. The next interface pass should explore an open book, magical word discovery and readable branching paths while retaining parameter editing, validation and saved spells. The current pass changes in-world effects and registered glyphs. It leaves the existing canvas layout intact.

## Verification and recovery

The parser, Grimoire graph, runtime and presentation share WordRegistry. The implementation changes center on SpellExecutionContext, SpellGraphCompiler, SpellManaCost, DelayedSpellRuntime and SpellManifestationEntity. See VoidMesh and ManifestationRenderer for forms, SpellVisualPacket and VoidEffects for client events, and SpellTrace for the debug history.

Run `./gradlew test build` with Java 17. The workflow reports JUnit totals, checks that the playable JAR excludes the server fixture, then launches Forge in the disposable `build/ru-server-test` directory with `./gradlew -PruServerTest runServer`. This explicit verification mode creates an in-memory test connection, changes test blocks and shuts its own server down. Use the isolated test directory with the Minecraft EULA accepted. A normal server launch excludes the fixture. The job requires the Forge startup marker and `[RU SERVER TEST] PASS` before uploading a JAR.

| Area | Automated evidence | Still to verify |
| --- | --- | --- |
| Position and conditions | Server checks use loaded air, ore, a solid face, a hostile mob and a moved target. Graph round trips check IF continuations. | Fluid boundaries, complex collision shapes and mod-specific tags. |
| Harvesting | A real Forge break listener vetoes both operations. A suitable tool harvests one diamond and takes wear. Missing-tool and bedrock cases are covered. | Protection plugins, custom harvesting tools and enchantments in the full pack. |
| Timing and motion | Server ticks compare RISE during TIMER against DELAY, release into motion, expire terminal timers, reflect a flying bolt and run a timed contact against ore. | Repeated oblique contacts, packet latency, dimension changes during complex chains and restart recovery. |
| Price and cleanup | The test caster pays 32 initial mana and 4 upfront upkeep for two linked orbs. Both timer entries and the relation must disappear. Unit tests exercise segmented pricing and joined power modifiers. | Multiple human players and crowded worlds at sustained cast rates. |
| Visuals | Mesh bounds, packet serialization, endpoint selection, force direction and sample limits are unit tested. | Actual Minecraft rendering, GUI scales, performance, resource packs, shaders and other clients' views. |

The standalone motion study uses exported mesh vertices, sample paths and movement math with illustrative projection, dust fading and glow. It does not establish in-game appearance. The server checks use Forge and a simulated player connection. They never open a client.
