# Semantic migration — CASTER and SELF, 2026-12-11

Master PAR-003 specifies CASTER = casting entity; SELF = currently active manifestation/thing. Runtime now implements those distinct references. SELF requires a live current manifestation; CASTER resolves the alive caster in the execution level. Both clear a prior entity query, preventing a stale selector from taking priority.

Prior prototype SELF meant caster. Existing RU_GRAPH_1 data decodes with SELF rewritten to CASTER; ids, positions, edges are preserved, and subsequent saves use RU_GRAPH_2. Versionless saved SpellProgram NBT migrates SELF node IDs' words (not IDs), and text-only player spell slots migrate once with a player data version marker. New SELF stays SELF. Text storage capacity is increased from 512 to 1024 to avoid truncating previously valid source when SELF expands to CASTER; network protocol 7 is required. Direct new /ru cast text uses canonical SELF, not historical semantics. External manually copied text snippets must be updated explicitly if they intended caster. Existing graph slot hash summaries are not rewritten until graph save; actual decoded graph is migrated.

This commit does not complete PAR-007: ENTITY/PLAYER and bare HOME still use existing legacy exclusion behavior. Explicit OTHER and selector compatibility migration are future work. HOME currently supports living targets only, and other effects have their own compatibility constraints. SELF does not make every manifestation a compatible target for every word. AMPLIFY/DAMPEN scope migration remains separate.

## Private playtest update, 2026-12-13

Version 0.7.1-void-motion uses network protocol 9. Both peers need the same build for appearance flags and visual events. Saved graph format RU_GRAPH_2 and language version 2 still apply. Recompiled graphs now apply consecutive power modifiers to each incoming eligible path, including repeated AMPLIFY. Inspect saved amplified chains for changed mana quotes. See [the playtest checkpoint](void-motion-playtest.md) for scope and controls.
