# Reality Unfolded

**Impact Convergence · private playtest 0.7.3** · Minecraft 1.20.1 · Forge 47.3.0 · Java 17

Build a spell from independent words, save it in a player-owned Grimoire slot and cast it with the Void Caster Gauntlet. The server runs the same instructions for the visual graph and the command interface.

[First-hit convergence](docs/impact-convergence.md) · [Spell Paths playtest guide](docs/spell-paths-playtest.md) · [Saved spell migration](docs/language-migration.md) · [Design rules](docs/canonical-rules.md)

## First spell

Use matching builds on the client and server. Protocol 11 carries the new targeting and presentation state. Get both items from Tools & Utilities in creative mode or use these commands with permission.

```text
/give @s reality_unfolded:grimoire
/give @s reality_unfolded:void_caster_gauntlet
```

1. Right-click the Grimoire. Choose one of your eight slots and name the spell.
2. Drag **Orb**, **Flight**, **Velocity**, **Rise**, **Timer**, **Retrace** and another **Timer** onto the canvas. Connect the output of each glyph to the next input. Set Orb as the root.
3. Set Velocity to 0.7 blocks per tick and both timers to 16 ticks. Shift-click a timer button for one-tick steps.
4. Choose **Save + Active**. Close the book, face level ground with open space above it and right-click with the gauntlet. The orb should climb, retrace the same curve and disappear.

The server validates each save. The book accesses your knowledge, so swapping physical books leaves the player’s spells intact.

## All 50 registered words

| Category | Words |
| --- | --- |
| Manifestation | `BOLT`, `ORB` |
| Context | `CASTER`, `SELF`, `OTHER`, `ENTITY`, `PLAYER`, `HOSTILE`, `NEAREST`, `POSITION`, `TOUCH` |
| Logic | `SENSE`, `DETECT`, `IF`, `NOT`, `AIR`, `LAND`, `ORE`, `ROCK` |
| Flow | `IMPACT`, `SPLIT`, `CHAIN`, `LINK`, `DELAY`, `RELEASE`, `TIMER`, `SUSTAIN` |
| Motion | `HOME`, `REDIRECT`, `VELOCITY`, `ACCELERATE`, `DECELERATE`, `FLIGHT`, `BOUNCE`, `AVOID_WALLS`, `RETRACE`, `CONVERGE`, `GRAVITY`, `ANTI_GRAVITY`, `FLOAT`, `RISE`, `SINK`, `BLAST`, `VACUUM` |
| Effect | `IGNITE`, `EXPLOSION` |
| World | `BREAK`, `MINE` |
| Modifier | `AMPLIFY`, `DAMPEN` |

`CASTER` selects the player. `SELF` selects the current manifestation. A new `ENTITY` or `PLAYER` query can find the caster. Add `OTHER` to exclude them. For homing toward the nearest other living entity, try `OTHER BOLT HOME`. New bare `HOME` needs a target or query to steer.

## Developer commands

Permission level 2 is required. Spaces and arrows separate words. These examples use the same programs as the Grimoire.

```text
/ru inspect ORB FLIGHT VELOCITY(7) RISE TIMER(16) RETRACE TIMER(16)
/ru cast OTHER BOLT FLIGHT SPLIT(3) IMPACT CONVERGE
/ru cast OTHER BOLT FLIGHT VELOCITY(5) SPLIT(3) LINK IMPACT CONVERGE ORB
/ru cast OTHER BOLT FLIGHT SPLIT(3) IMPACT POSITION CONVERGE
/ru cast ORB FLIGHT VELOCITY(7) RISE TIMER(16) RETRACE TIMER(16)
/ru cast OTHER ENTITY HOSTILE CHAIN(3) ORB VELOCITY(0) TIMER(40)
/ru cast ORB FLIGHT VELOCITY(4) SPLIT(4) TIMER(28) CONVERGE TIMER(14)
/ru cast BOLT FLIGHT VELOCITY(5) AVOID_WALLS TIMER(24)
/ru cast TOUCH ROCK IF POSITION ORB VELOCITY(0) ANTI_GRAVITY TIMER(18)
/ru examples
/ru trace
/ru mana
/ru links
```

## Runtime notes

- Queries and conditions are local to an execution branch. The visual graph exposes both `IF` outputs. Text routes the false edge to the end.
- `DELAY` holds a form still. `TIMER` allows travel. Both preserve the form for the paid duration. A terminal timer discards its form. `SUSTAIN` draws ongoing mana.
- `IMPACT` arms a continuation on a bolt. An orb is a persistent form without impact behavior. `LINK` uses a shared server relationship keyed by cast and graph node.
- `IMPACT CONVERGE` makes surviving split bolts follow the first living target struck. Insert `POSITION` between those words for a fixed destination, including terrain. Each bolt still needs a physical impact to trigger its own effects.
- `SPLIT` on a form replaces it with two siblings by default. Each runs the following words. The Grimoire and text both allow 2–16 children. `CHAIN` instead runs the suffix at distinct living recipients.
- Power modifiers still use postfix syntax in this prototype. `EXPLOSION AMPLIFY` doubles damage power at a fixed radius. Full downstream modifier semantics remain open.
- Current safeguards include 64 nodes per canvas, an estimated 64 manifestations per traversal, 256 nodes per synchronous execution scope and 32 nested resumes. The scheduler permits 32 queued continuations per cast, 256 per level and up to 32 dispatches per level tick. These bounds are provisional.

## Verification and scope

Use Java 17 and `./gradlew test build`. The [build workflow](.github/workflows/build.yml) also runs an opt-in dedicated-server fixture in a separate disposable world and checks that the fixture stays out of the packaged mod. See the [0.7.3 checkpoint](docs/impact-convergence.md) for its coverage and remaining playtests.

The current implementation includes mana, physical forms, programmable branches, saved graphs and client visuals. The open-book interface, general functions and macros, progression, Domains and restart-safe continuation storage remain future work. Earlier [Void Motion notes](docs/void-motion-playtest.md) document the previous build.
