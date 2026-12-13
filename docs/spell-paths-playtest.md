# Spell Paths · 0.7.2 private playtest

December 13, 2026 · Forge 47.3.0 · Minecraft 1.20.1 · Java 17

This checkpoint continues from `30f8a5d` on `agent/recovery-runtime-hardening-2026-12-11`. The registry has 50 playable words, up from 43 in [Void Motion](void-motion-playtest.md). Master 1.3 PHYSICS remains the design authority. The costs, ranges, speed units, caps, timing and group behavior below are playtest choices.

Use the same JAR on both sides. Protocol 11 covers the changed Grimoire snapshot, event types and appearance cues. New saves use language version 3 and `RU_GRAPH_3`. See [migration details](language-migration.md) before opening an older world.

## Cast the four motion studies

These are ordinary compositions you can edit. Face horizontally in an open area for the motion studies. Timings are in game ticks, normally 20 per second. In the Grimoire, drag glyphs onto the canvas and connect the previous output to the next input. Select a glyph to change its parameter. Hold Shift for one-tick adjustments. Bare SPLIT defaults to two forms. The same control can select up to 16.

| Command | Expected result | Mana at base power |
| --- | --- | --- |
| `/ru cast OTHER ENTITY HOSTILE CHAIN(3) ORB VELOCITY(0) TIMER(40)` | With three nearby hostile mobs, a stationary orb appears at each selected center for two seconds. A silver and indigo pulse travels between successive recipients. The positions stay fixed as the mobs move. | 5 to start, then 15, 16 and 16. Up to 52. |
| `/ru cast ORB FLIGHT VELOCITY(7) RISE TIMER(16) RETRACE TIMER(16)` | The orb flies up a curve, reverses at tick 16 and expires at its launch point. Opposed glints rotate backward during the return. | 26 |
| `/ru cast ORB FLIGHT VELOCITY(4) SPLIT(4) TIMER(28) CONVERGE TIMER(14)` | Four forms fan out for 28 ticks, then travel toward their shared center. Four silver marks draw inward while the movement is active. | 80 |
| `/ru cast BOLT FLIGHT VELOCITY(5) AVOID_WALLS TIMER(24)` | Aim at the center of an isolated solid block. Compare against a solid 3 × 3 wall. The bolt can take a clear flank and recover its heading. With no clear path it hits the wall. | 21 |

Use `/ru inspect` in place of `/ru cast` for a quote. `/ru trace` shows the last 16 events from your own latest cast. The preview uses the mod’s mesh, particle samples and motion calculations in a separate renderer. The trail lines, timing, camera, target markers and terrain in the study are illustrative. It is a simulation. Minecraft client capture and live rendering checks are still pending.

## Targeting and cost

- **OTHER** excludes the caster for the rest of its execution branch, including area effects, split children and delayed work. It retains player and hostile filters. A conflicting `CASTER OTHER` or `OTHER CASTER` stops the branch. New `PLAYER` and `ENTITY` queries include the caster when eligible. `SELF` refers to the active form.
- **HOME** steers using a selected living target or a query. Without a match it records failure and leaves an unguided form on its current course. Use `OTHER BOLT HOME` to acquire another living entity. Older targeting nodes show a compatibility annotation.
- **CHAIN(n)** includes the first recipient in its count. The default is three and the control permits one through eight. Begin with a living target or a query. Each next hop searches within eight blocks of the previous center, preserves filters and skips already visited UUIDs. Ties use UUID order. This step checks proximity, without a line-of-sight test.
- The suffix runs at each selected recipient in its own context. A branch keeps the shared cast ID but cannot take over the triggering form. For example, put `ORB` after `CHAIN` to create one new form at each recipient. A chain does not apply damage by itself.
- The quote validates the largest branch count first. The server takes entry mana once, then prepays each reached suffix. Each hop beyond the first adds one mana at base power. In `ENTITY HOSTILE CHAIN(4) ORB TIMER(5)`, two matches cost 4 + 11 + 12 = 27 mana. The upper quote is 51. A missing match costs no extra mana. An unaffordable hop stops before its visual event or downstream actions run.
- Cast feedback reports the immediate debit including synchronous payments. Later upkeep and paid cyclic segments are additional. Existing conservative pricing still reserves the larger side of an IF and counts downstream work inside a paid branch.

## Motion and material

| Word | How to use it | Limits |
| --- | --- | --- |
| VELOCITY | Bare use reads the selected motion into the trace and copies a selected subject’s vector into the current form when both exist. A number sets speed along the form’s heading. A stationary form uses the caster’s look direction to start. | 0–40 in tenths of a block per tick. Zero stops current motion. Persistent gravity, rise or other impulses can move it again. |
| RETRACE | Use a travel interval such as TIMER before returning. Each active tick follows one recorded segment. A hit on the way back uses the normal collision response. | Up to 256 moving segments per form, allocated only for programs with RETRACE. A new split child starts its own history. Empty history stops the branch. An orb retains its non-impacting behavior. |
| CONVERGE | Forms arriving at the same node, in the same cast, level and server tick resolve together after timer dispatch. A selected point or target center is captured once. Different selected centers are averaged. With no selected point the group uses its own centroid. | At least two live forms are required. The slowest trip determines the shared duration, up to 1,200 active ticks. A stopped member away from the goal prevents the group from starting. An isolated request leaves motion unchanged. Collision, delay or expiry can interrupt arrival. |
| AVOID_WALLS | A moving bolt checks its course and up to four short detours. Each candidate must have a clear side step, forward leg and return segment. Paired glints mark an active bypass. | Up to 13 short terrain probes per planning tick. This is local steering. It cannot navigate a maze, avoid entities, or pass through walls. During a recorded return or convergence the assigned route takes priority. |
| ROCK | Use `/ru cast TOUCH ROCK IF POSITION ORB VELOCITY(0) ANTI_GRAVITY TIMER(18)` while looking at exposed stone within touch reach. The marker rises from the captured block center. | Reads a loaded cell in `reality_unfolded:rock` and rejects `forge:ores`. Packs can extend [the rock tag](../src/main/resources/data/reality_unfolded/tags/blocks/rock.json). |

## Verification and continuation

The [workflow](../.github/workflows/build.yml) builds on Java 17, runs unit tests, starts a disposable Forge server and checks for the explicit fixture completion marker. The playable JAR excludes the fixture. The [server checks](../src/serverTest/java/com/anthonyahellman/realityunfolded/spell/runtime/SpellServerCheck.java) exercise real world ticks with in-memory player connections. They cover distinct matching recipients, caster inclusion, area filtering, a curved return, new terrain during a return, separated casts, a blocked detour, a saved two-player cast, payment failure, cleanup and earlier interaction checks. The [graph checks](../src/test/java/com/anthonyahellman/realityunfolded/spell/programmer/SpellPathsTest.java) compare the four studies across text, graph serialization and pricing.

Open items for the next checkpoint are live multiplayer latency and rendering, large-cast stress tests, durable pending continuations and link restoration. Timers and delays still use an in-memory scheduler. Pending forms loaded without their schedule are discarded. General SPLIT without a manifestation and the downstream power-modifier migration remain separate work.

The void-touched open-book design stays on the roadmap. Preserve Tier-0 indigo binding, silver hardware, the central tear and four channels. Explore word discovery and readable branches within a magical book while retaining precise parameters and the advanced workbench. This checkpoint leaves approved artwork intact.
