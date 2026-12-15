# Claude contribution intake — 2026-12-15

Status: imported unchanged; CI and in-game verification pending at intake.
Original patch: Reality-Unfolded-decelerate-timer-converge-tests.patch
Original commit: 5cf015409e7c8c93efc2ce86bb2221e604640259
Contributor as identified in supplied patch: Claude Sonnet 5.5.
Imported commit: 78345e19de5e719831b49953451016c968f429b6
Reviewed base: c3376f6421dfed6251e7a044930e5dadaf393584 (0.7.3).
All five imported Git blob hashes match the uploaded patch. 344 added lines, four JUnit classes (20 test methods), one review; no production changes.

Original review: [DECELERATE, TIMER, CONVERGE](review-decelerate-timer-converge-2026-12-15.md).
Treat it as an independent review, not a canonical specification.

## Ordis triage and follow-up

| ID | Priority (proposed) | Finding / evidence | Next action |
| --- | --- | --- | --- |
| CL-01 | High | Delayed impact convergence: SpellManifestationEntity.onHit finally removes source from ImpactVolley; TIMER retains IMPACT phase, DELAY changes phase; ConvergenceRuntime.onImpact/join then cannot signal as intended. Source-level evidence, not server-reproduced. | Add dedicated server reproduction for both timing words; preserve captured impact and valid same-cast peers, or explicitly reject unsupported composition pending design. Ensure cancellation, cleanup and single-use gate remain correct. |
| CL-02 | High | DelayedSpellRuntime caps outstanding continuations at 32 per cast and 256 per level. Claude reports 64 estimated manifestations in ORB SPLIT(8) TIMER(5) SPLIT(8) TIMER(5); overflow can terminate branches. Exact reachability, form lifetime and mana consequences require reproduction. Scheduler logs SCHEDULE_REJECTED; not wholly silent. | Test accepted graphs versus scheduler limits, terminal TIMER rejection, lifetime, mana and concurrent casts. Keep server safety limits; avoid silently dropping paid behavior. |
| CL-03 | Medium | SpellManifestationEntity.tick applies speedStep in free flight; guidance/retrace can bypass the trend. | Test combined DECELERATE/ACCELERATE with impact pursuit, timed group convergence and RETRACE. Decide how steering, speed and arrival synchronization compose before changing behavior. |
| CL-04 | Design | Claude reports stopped forms cannot enter guidance or prevent timed group planning. | Verify and decide whether explicit motion can restart a stopped form; no automatic acceleration invented. |
| CL-05 | Design | beginImpactGuidance clears HOME. Claude reports no HOME fallback on target loss. | Verify dead/unloaded target behavior and document desired precedence/fallback. |
| CL-06 | Design | DECELERATE rate/bounds remain provisional. | Do not lock numerical tuning merely because tests exist; review hardcoded cost expectations when tuning mana. |

Correction to original review: DelayedSpellRuntime.Continuation retains SpellExecutionContext and SpellProgram, not only UUIDs. ImpactVolley UUID membership is distinct from scheduler retention. Audit lifetime/cancellation separately. TIMER/DELAY pending state is not resumed across restart; orphan handling is not persistent scheduling.

## Verification and integration gate

- Patch application validated against an empty staging tree (all five additions); checked destination tree for path collisions and verified imported blob hashes exactly.
- No Forge/JUnit execution performed locally by Ordis at intake. Check GitHub Actions for this commit or descendants; record actual run result before calling it build-verified.
- New tests cover pure motion, convergence planning/persistence, volley gates and parser/graph/NBT/mana composition. They do not reproduce CL-01/CL-02 on a running server. Add server fixtures before claiming defects resolved.
- No canonical rules, gameplay balance, production runtime or main branch changed.
- Do not expose private Claude session URLs in project docs.
- Future handoffs: identify contributor, original patch/commit, destination base, imported files, independent source evidence, unresolved assumptions, and actual test results. Do not equate AI agreement or green compilation with gameplay verification.
