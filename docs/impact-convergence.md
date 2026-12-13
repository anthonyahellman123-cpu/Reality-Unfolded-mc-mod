# First-hit convergence · 0.7.3

December 13, 2026 · Minecraft 1.20.1 · Forge 47.3.0 · Java 17

A bolt can now direct the other bolts in its volley when it hits. The existing 50 words and graph format are unchanged. Use this build on the client and server for matching tooltips and examples.

## Try the first hit

```text
/ru cast OTHER BOLT FLIGHT SPLIT(3) IMPACT CONVERGE
```

Aim the middle bolt at a living target with room on both sides. When one bolt hits, the other two turn toward that same entity. A mob that moves after the first hit can pull the others onto a new course. The inward glints identify the followers. The initial cast costs 45 mana at base power. Add LINK before IMPACT to show the relationship and bring the cost to 51.

| End of the program | Result |
| --- | --- |
| `IMPACT CONVERGE` | The first living hit selects an entity. A wall can stop a bolt without redirecting the rest. |
| `IMPACT POSITION CONVERGE` | The first valid contact selects the center of the hit entity or block. The point stays put if that entity moves. |
| `IMPACT CONVERGE ORB` | Each bolt that actually hits a living entity creates one harmless marker. The first bolt only creates its own marker. |
| `TIMER(28) CONVERGE` | The previous same-tick gathering behavior remains available, including for non-impacting orbs. |

## Replay cast

```text
/ru cast OTHER BOLT FLIGHT VELOCITY(5) SPLIT(3) LINK IMPACT CONVERGE ORB
```

This costs 78 mana. The three bolts start at half a block per tick. The final ORB makes each contact visible and drifts along the casting direction. Remove it to keep just the steering behavior. IMPACT is a trigger and adds no damage. An ORB cannot act as the incoming projectile.

## Scope and timing

- An ordinary SPLIT creates a shared group for its immediate children. After nested splits, put LINK after the last split to connect all children that reach the same link node. The most recent link before IMPACT supplies the group.
- The first valid signal consumes only the waiting members at that IMPACT node. A spent source can signal even one remaining sibling. The other bolts keep their own armed effects. Different casts, dimensions and impact nodes stay separate.
- The server locks the target immediately. All surviving bolts begin steering on the next world tick to avoid entity update order deciding who turns first. No TIMER or DELAY is scheduled. A second hit cannot change the selected target.
- Following bolts keep the speed they had at lock, subject to the four-block-per-tick cap. Steering updates their direction each tick. They can hit intervening terrain or entities, and they still expire. A stopped bolt cannot follow. If the target dies, unloads or changes dimensions, steering ends without selecting a substitute.
- The paid price includes the downstream instructions per split child. The signal only changes motion. It never spawns extra bolts, replays another branch’s effects or debits mana again. OTHER remains effective for both targeting and contact.
- Unclaimed groups are runtime-only, like LINK. Individual bolts save active guidance using a UUID or fixed point. Pending timers still have the lifecycle limits described in the [previous checkpoint](spell-paths-playtest.md).

## Verification

[Unit tests](../src/test/java/com/anthonyahellman/realityunfolded/spell/runtime/ImpactVolleyTest.java) cover one-shot claims, separate gates, removals, moving and fixed destinations, serialization and graph prices. The [dedicated-server fixture](../src/serverTest/java/com/anthonyahellman/realityunfolded/spell/runtime/ImpactVolleyServerCheck.java) fires a linked triple and a separate unlinked pair from two synthetic players. After each first contact the fixture moves its target three blocks, then checks the remaining impacts and counts marker orbs. It also compares both targeting modes against isolated stone blocks.

The replay uses recorded server positions and the mod’s meshes in an overhead diagram. Client rendering, network latency and crowded multiplayer scenes remain live playtest work.
