# Private playtest — development goalposts

Owner direction, 2026-12-11: develop for the owner and friends first, without treating the private alpha as the final design or reducing the original dream. The canonical Master spreadsheet remains the goalpost and authority: Reality_Unfolded_Spell_Language_Master_v1.3_PHYSICS.xlsx (Master 1.3; newest recovered), including vocabulary, semantic classes, examples, compatibility, parser rules, architecture, core rules and Domains. See docs/canonical-rules.md and docs/recovered-master-1.3.md for the recovered summaries. All listed words remain in scope as design targets; the 110-entry Master 1.0 inventory is historical, not a limit; Locked, Specified and Draft retain their distinct approval status. Draft entries are candidates, not automatically finalized mechanics.

## Development order

Expand coherent families of words through the shared runtime, fixing existing interactions when they obstruct the next useful mechanic. Do not block vocabulary progress on cosmetic polish or final numerical balance. Do not sacrifice server safety, player-owned knowledge, multiplayer isolation, resource accounting, persistence integrity or canonical semantics. Keep tests and explicit provisional decisions. Existing experimental compatibility paths are not the final language.

## Functional presentation is part of the mechanic

The private alpha does not need release-grade art, elaborate animations, perfectly tuned effects, or public tutorials. It DOES need sufficient readable presentation for players to observe and reason about their creations. A registered or parsable word alone is not completion. For each implemented word, evaluate:
- Runtime behavior and applicable inputs/outputs, incompatible-context behavior, composition with relevant existing words.
- Resource accounting and lifecycle.
- Visible or inspectable feedback appropriate to the semantic class: actual motion for motion words; persistent forms for manifestations; visible relationships for LINK; meaningful events for impact/trigger words; context and condition feedback in the workbench/debug view rather than compulsory particles for invisible logic.
- Avoid effects that falsely imply damage, collision, area, lifetime, targeting, or payment. Visual feedback derives from actual authoritative state; presentation does not become authority.
- For important signature manifestations and Domain concepts, adequate visual identity and readability matter even in private testing; do not postpone all presentation until after the entire language exists.

Examples of desired playtest readability (engineering proposals, not new canonical visual specifications): FLOAT should visibly suspend without appearing frozen by DELAY; ACCELERATE/DECELERATE should reveal changing movement; SUSTAIN should have understandable active/payment-failure feedback; LINK should make real relationships legible. Use shared presentation primitives where useful, not a separate named effect for every spell. Preserve approved Grimoire artwork.

Track progress per word as registered/compiled, runtime implemented, relevant compositions verified, readable feedback, and live playtest verified. Record limitations instead of declaring words complete just because they compile. The final goal remains the full programmable language and its emergent spell construction, including Domains, not merely a functional subset. The private milestone is a usable opportunity for the group to discover shortcomings and refine the full design.

Keep main untouched; use recoverable development commits. No public-release optimization or polish pass required at this stage.
