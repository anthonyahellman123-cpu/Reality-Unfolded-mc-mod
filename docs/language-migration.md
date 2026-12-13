# Semantic migration — CASTER and SELF, 2026-12-11

Master PAR-003 specifies CASTER = casting entity; SELF = currently active manifestation/thing. Runtime now implements those distinct references. SELF requires a live current manifestation; CASTER resolves the alive caster in the execution level. Both clear a prior entity query, preventing a stale selector from taking priority.

Prior prototype SELF meant caster. Existing RU_GRAPH_1 data decodes with SELF rewritten to CASTER; ids, positions, edges are preserved, and subsequent saves use RU_GRAPH_2. Versionless saved SpellProgram NBT migrates SELF node IDs' words (not IDs), and text-only player spell slots migrate once with a player data version marker. New SELF stays SELF. Text storage capacity is increased from 512 to 1024 to avoid truncating previously valid source when SELF expands to CASTER; network protocol 7 is required. Direct new /ru cast text uses canonical SELF, not historical semantics. External manually copied text snippets must be updated explicitly if they intended caster. Existing graph slot hash summaries are not rewritten until graph save; actual decoded graph is migrated.

This commit does not complete PAR-007: ENTITY/PLAYER and bare HOME still use existing legacy exclusion behavior. Explicit OTHER and selector compatibility migration are future work. HOME currently supports living targets only, and other effects have their own compatibility constraints. SELF does not make every manifestation a compatible target for every word. AMPLIFY/DAMPEN scope migration remains separate.

## Private playtest update, 2026-12-13

Version 0.7.1-void-motion uses network protocol 9. Both peers need the same build for appearance flags and visual events. Saved graph format RU_GRAPH_2 and language version 2 still apply. Recompiled graphs now apply consecutive power modifiers to each incoming eligible path, including repeated AMPLIFY. Inspect saved amplified chains for changed mana quotes. See [the playtest checkpoint](void-motion-playtest.md) for scope and controls.

## Spell Paths · 0.7.2 · December 13, 2026

The saved language is now version 3. Matching protocol 11 builds are required. Use a copy of an older save for a playtest. A migrated graph can contain fields an older mod cannot interpret.

| Input | Treatment |
| --- | --- |
| Version 1 graph or versionless program | Old SELF becomes CASTER. Existing ENTITY, PLAYER and HOME nodes keep their legacy targeting rules. |
| Version 2 graph or program | SELF retains its manifestation meaning. The three affected targeting nodes retain their legacy rules. |
| Earlier text-only slots | Player data records the prior targeting semantics. The state packet carries that marker so the client and server reconstruct identical graphs. |
| RU_GRAPH_3 | Each affected node can retain its own compatibility flag. Coordinates and existing wires survive migration. Newly added glyphs use the current rules. |
| New command or pasted text | Uses current rules. Add OTHER explicitly to exclude the caster. For old shorthand such as BOLT HOME use OTHER BOLT HOME to select a nearby non-caster at launch. |

Earlier saved HOME nodes can retain fallback steering. New OTHER HOME resolves a target once and can differ from the older continuous fallback. When a legacy node is selected, its inspector explains the behavior. To opt into current targeting for that instruction, replace the glyph and reconnect it. The server only accepts a legacy flag when the destination slot already has the same legacy node ID and word. The older definition must stay in its own slot to retain that flag.

The compatibility policy is scoped to the affected instructions. It does not grant general immunity to area effects. See the [playtest examples](spell-paths-playtest.md).
