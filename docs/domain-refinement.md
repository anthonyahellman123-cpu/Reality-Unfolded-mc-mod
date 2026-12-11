# Domain refinement — owner design direction

2026-12-11. Supplements the canonical Domain rules in docs/canonical-rules.md and the Master workbook. No runtime implementation or numerical balance formula is introduced by this document.

## Mana commitment (all frameworks)
- On activation commit 100% of the caster's currently stored mana, regardless of refinement, graph size or framework.
- The reserve is bound to the active Domain, inaccessible for ordinary spell spending. Keep the mana bar visibly locked while active; this does not mean the whole reserve is immediately consumed.
- Successful law interactions drain that reserve under the established condition-before-effect rules. Unmet conditions and idle words do not intrinsically consume mana.
- Refinement does not reduce the initial 100% commitment.
- Preserve reduced post-collapse regeneration. Exact active regeneration treatment, unused-reserve settlement, exhaustion, interaction pricing and concurrent-spell policies still require resolution; do not silently settle these by implementing an interface.

## Refinement
Owner clarification: refinement measures how fluidly and coherently a Domain's laws operate together, not simplicity or word count. Arbitrarily intricate interlocking systems can attain greater refinement than simple systems if their interactions genuinely work together. Complexity alone must not decrease refinement, impose a semantic word cap, or incur a disguised blanket penalty. More complexity alone must not increase refinement either.

Domain construction should expose live percentage feedback derived from the actual graph and its meaningful interactions, with diagnostic reasons for changes. A coherent, sophisticated design should be capable of improving refinement as useful interconnections are added; conflicting, redundant or counterproductive behavior can reduce it. Evaluate semantic intent and actual runtime behavior, not merely graph topology, number of edges, repeated glyphs, or a superficial complexity statistic. Do not punish intentional independent laws or mutually exclusive condition branches merely because they are independent. Legitimate repeating behavior is not inherently incoherent.

Refinement should matter to actual Domain performance; precise impact on efficiency, law behavior and stability, the measurement algorithm, normalization and thresholds remain open design questions. Avoid arbitrary scores presented as authoritative. Keep runtime safety limits separate from refinement and mana accounting. The previous illustrative UI model that penalized raw complexity is explicitly not the design.

Potential editor feedback (provisional): distinguish predicted refinement from observed behavior in Test Reality; highlight actual conflicts, redundant work, useful shared contexts and coordinated laws. Do not require specific recipes, named spells, or extra words solely to maximize a score. Provide readable diagnostics without exposing a misleading claim that arbitrary program behavior can always be predicted exactly.
