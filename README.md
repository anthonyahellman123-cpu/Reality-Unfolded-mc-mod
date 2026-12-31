# Reality Unfolded

**Living Words · private playtest 0.7.4a** · Minecraft 1.20.1 · Forge 47.3.0 · Java 17

Build a spell from independent words, save it in a player-owned Grimoire slot and cast it with the Void Caster Gauntlet. The server runs the same instructions for the visual graph and the command interface.

[First-hit convergence](docs/impact-convergence.md) · [Spell Paths playtest guide](docs/spell-paths-playtest.md) · [Saved spell migration](docs/language-migration.md) · [Design rules](docs/canonical-rules.md)

## First spell

Use matching builds on the client and server. Protocol 14 carries the living effects and predicates; previous graph saves remain readable; client and server must match. Get both items from the **Reality Unfolded** creative tab (the violet Void singularity icon), or use these commands with permission. The icon is a model-only variant of the Grimoire; the listed items are normal stacks.

```text
/give @s reality_unfolded:grimoire
/give @s reality_unfolded:void_caster_gauntlet
```

1. Right-click the Grimoire. Choose one of your eight slots and name the spell.
2. Drag **Orb**, **Flight**, **Velocity**, **Rise**, **Timer**, **Retrace** and another **Timer** onto the canvas. Connect the output of each glyph to the next input. Set Orb as the root.
3. Set Velocity to 0.7 blocks per tick and both timers to 16 ticks. Type exact values in Details, or Shift-click a timer button for one-tick steps.
4. Choose **Save + use**. Close the book, face level ground with open space above it and right-click with the gauntlet. The orb should climb, retrace the same curve and disappear.

The server validates each save. The book accesses your knowledge, so swapping physical books leaves the player’s spells intact.

## Grimoire editor

- **Words / Details:** the side panels adapt to the scaled GUI size. At high GUI scales only one opens at a time; on a wide screen both can be shown. Search across the vocabulary or open the category picker.
- **Canvas:** click a word to append it to an available single output, or drag it to place it freely. Drag from an output to the destination glyph, or click an output and then its destination to connect; right-click an output to unlink. Scroll to zoom, middle-drag to pan, and Fit to center the graph. Shift-click Fit (or Ctrl+L) arranges glyphs without changing their wires.
- **Edit chains:** Shift-click a palette word to insert it into an existing connected output (select the branch output first if there are several). Ctrl+D duplicates the selected glyph and its parameter as a loose glyph. Shift+Delete or Shift-click Remove bridges an unambiguous intermediate glyph; branching/root glyphs need normal removal. Each of these edits can be undone.
- **Details:** select a glyph and type an exact parameter, press Enter, or use the adjustment buttons. Velocity takes blocks/tick (e.g. 0.7); `read` copies movement instead. The first glyph is the spell start unless changed.
- **Undo / Redo:** Ctrl+Z, Ctrl+Y or Ctrl+Shift+Z. Each slot has bounded independent history; dragging a glyph is one edit. Revert restores the server-saved version and is undoable within the session.
- **Drafts:** edits are journaled on the client, per player and world/server, including on close. A `+` marks an unsaved slot; `!` means the saved slot changed after the draft was started. Drafts do not synchronize to other clients. Reopening a saved slot never silently uploads a draft. Save explicitly; a conflicting draft requires confirmation and the server rejects stale revisions. The history itself is session-local.
- **Check:** validates the unsaved graph and quotes the same entry payment used by casting. It does not save, select, cast or consume mana. Loose glyphs are ignored by the executable path. A safe graph may still resolve to nothing in a particular world; future payments, e.g. CHAIN/TIMER, remain context-dependent.
- **Save** and **Save + use:** only these submit changes to the server. Save + use also selects the cast slot (nonempty graph).

The draft journal is stored under the Minecraft instance's `reality_unfolded/drafts` directory. A disk or world-identity failure leaves existing data untouched and displays a warning; only the server-saved slot is authoritative. The new canvas is a private playtest UI, not a final art pass.

## All 59 registered words

| Category | Words |
| --- | --- |
| Manifestation | `BOLT`, `ORB` |
| Context | `CASTER`, `SELF`, `OTHER`, `ENTITY`, `PLAYER`, `HOSTILE`, `NEAREST`, `UNDEAD`, `AQUATIC`, `POSITION`, `TOUCH` |
| Logic | `SENSE`, `DETECT`, `IF`, `NOT`, `AIR`, `LAND`, `ORE`, `ROCK`, `ALIVE`, `SNEAKING` |
| Flow | `IMPACT`, `SPLIT`, `CHAIN`, `LINK`, `DELAY`, `RELEASE`, `TIMER`, `SUSTAIN` |
| Motion | `HOME`, `REDIRECT`, `VELOCITY`, `ACCELERATE`, `DECELERATE`, `FLIGHT`, `BOUNCE`, `AVOID_WALLS`, `RETRACE`, `CONVERGE`, `GRAVITY`, `ANTI_GRAVITY`, `FLOAT`, `RISE`, `SINK`, `BLAST`, `VACUUM` |
| Effect | `IGNITE`, `EXPLOSION`, `HARM`, `HEAL`, `FREEZE`, `INVISIBLE`, `LIGHTNING` |
| World | `BREAK`, `MINE` |
| Modifier | `AMPLIFY`, `DAMPEN` |

`CASTER` selects the player. `SELF` selects the current manifestation. A new `ENTITY` or `PLAYER` query can find the caster. Add `OTHER` to exclude them. For homing toward the nearest other living entity, try `OTHER BOLT HOME`. New bare `HOME` needs a target or query to steer.

`UNDEAD` and `AQUATIC` are provisional property words from Master 1.3: add them to an existing entity query. All properties must match, and OTHER still excludes the caster. The prototype uses Minecraft's undead/water mob classifications; AQUATIC is species-based, not a check for currently being wet. A creature typed as undead rather than water (such as a drowned) does not match AQUATIC. This is a bounded query implementation, not a final taxonomy for every modded mob.

Examples: `OTHER ENTITY UNDEAD NEAREST BOLT HOME IMPACT IGNITE`, `SENSE ENTITY AQUATIC IF ORB TIMER(20)` or `ENTITY HOSTILE UNDEAD CHAIN(3) ORB TIMER(20)`. These are normal word compositions, not named spells.

## Living words (0.7.4)

The same words work in the visual Grimoire, text commands and saved graphs. The living effects require a resolved living recipient, not just an unresolved query. Select using CASTER, TOUCH, ENTITY/PLAYER → NEAREST, CHAIN or a living IMPACT. LIGHTNING also works at a spatial point. A failed/excluded target never silently becomes a different recipient. Normal Minecraft/Forge damage, healing and effect rules still apply.

| Word | Base playtest behavior | Base mana |
| --- | --- | ---: |
| HARM | 6 HP magical damage to one target | 6 |
| HEAL | Restore 4 HP to one target | 6 |
| FREEZE | Slowness III for 3 seconds; respects freeze immunity; no block freezing | 6 |
| INVISIBLE | Vanilla invisibility for 8 seconds | 6 |
| LIGHTNING | 8 HP magical strike at one target, or at a point within 2.5 blocks (max 16 living recipients) | 12 |
| ALIVE | True for a currently valid living recipient | 1 |
| SNEAKING | True if the currently valid recipient is holding sneak | 1 |

Values are provisional, not the final Ability Power or shared physics model. Postfix AMPLIFY/DAMPEN scale HP or duration; status durations max at 60 seconds and one HP effect at 2048 HP for this prototype. Normal damage immunity, health caps and status stacking apply. Lightning has an RU arc and spark visual without actual vanilla lightning entities, fires, block changes or mob transformations. It is a one-shot event, not LIGHTNING REAGENT. FREEZE, HEAL, HARM, INVISIBLE, ALIVE and SNEAKING are still draft vocabulary from Master 1.3.

Try these chains (their words are available in the palette):

- `CASTER HEAL`
- `OTHER ENTITY CHAIN(3) HEAL`
- `OTHER ENTITY HOSTILE NEAREST BOLT HOME IMPACT HARM AMPLIFY`
- `BOLT IMPACT FREEZE`
- `OTHER BOLT IMPACT POSITION LIGHTNING`
- `CASTER SNEAKING IF INVISIBLE`

The last chain uses a single true edge; in the graph, wire the false edge to a different effect if desired. ALIVE/SNEAKING test a resolved subject and preserve the reference; neither implicitly selects a caster or searches for another subject.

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

The current implementation includes mana, physical forms, programmable branches, saved graphs and client visuals. Final open-book art, general functions and macros, progression, Domains and restart-safe continuation storage remain future work. Earlier [Void Motion notes](docs/void-motion-playtest.md) document the previous build.
