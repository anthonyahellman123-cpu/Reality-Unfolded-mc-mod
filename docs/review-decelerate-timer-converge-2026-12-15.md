# Review: DECELERATE, TIMER, CONVERGE (2026-12-15)

Scope: branch `agent/recovery-runtime-hardening-2026-12-11`. All three words were already implemented,
registered, priced, persisted and documented, so this change adds **tests and this review only**. No
production code was modified, because existing behaviour is covered by existing tests and docs and the
issues below are design decisions, not clear-cut defects.

## What was reviewed

| Word | Entry points | Runtime state |
| --- | --- | --- |
| DECELERATE | `DecelerateWord` -> `SpellManifestationEntity.decelerate()` | `speedTrend` (bounded -4..4, saved as `speed_trend`, inherited by SPLIT children) |
| TIMER | `DelayWord` (shared with DELAY) -> `DelayedSpellRuntime.schedule` | server-owned scheduler; form keeps moving; `timerPending`; never restored from NBT |
| CONVERGE | `ConvergeWord` -> `ConvergenceRuntime.onImpact` (after IMPACT) or `.join` (timed group) | `ImpactVolley`, `ImpactGuidance`, `Convergence` |

Confirmed by reading: execution stays server-side (`level().isClientSide()` guards, scheduler and
volley hold UUIDs only); the three words go through the shared parser, graph codec, compiler, registry
and mana planner with no special cases; speed is capped by `MotionBehavior.MAX_SPEED`; saved routes and
guidance reject corrupt NBT; SPLIT copies `speedTrend`.

## Findings (from code reading; not reproduced in a running server)

1. **`IMPACT` then `TIMER`/`DELAY` then `CONVERGE` silently does nothing.** On impact the source leaves
   its volley in `onHit`'s `finally` once its continuations have been dispatched. A later `CONVERGE`
   (TIMER keeps the IMPACT phase) calls `claimImpactPeers()`, which returns empty, so no peer is signalled
   and no trace line is written. After a DELAY the phase is `DELAYED`, so `CONVERGE` takes the timed-group
   path, where `join` refuses a spent form. Decision needed: support it (hold the source in the volley
   while a timed continuation is pending), reject it at parse/compile time, or document it as unsupported
   and at least emit a trace note.
2. **The parser's manifestation cap does not account for the scheduler's per-cast cap.**
   `ORB SPLIT(8) TIMER(5) SPLIT(8) TIMER(5)` is estimated at exactly 64 manifestations (accepted), but
   the second generation needs up to 64 TIMER continuations while `MAX_CAST_CONTINUATIONS` is 32.
   Rejected `schedule` calls terminate the branch, the form is not discarded, and it lives to its
   maximum lifetime (600 ticks for an ORB) instead of ending at the TIMER. Finite casts are prepaid in
   full, so that mana is not refunded. Decision needed: validate timers per cast at parse time, raise the
   cap, or discard a form whose terminal TIMER was rejected.

## Open design decisions (not invented here)

* **Guided motion ignores the speed trend.** `speedStep` runs only in the free-flight branch of `tick()`.
  During CONVERGE pursuit, the timed CONVERGE route and RETRACE, DECELERATE/ACCELERATE have no effect;
  the follower keeps the speed it had at lock. Should the trend scale guidance speed?
* **DECELERATE can disable CONVERGE.** A form decelerated to rest (< 1e-6) cannot be locked
  (`ImpactGuidance.create` returns null), and a stopped member away from the goal prevents a timed
  `Convergence.plan`. This matches the documented "a stopped bolt cannot follow", but it is a
  consequence of composing the words, so confirm it is intended.
* **HOME is cleared on lock.** `beginImpactGuidance` disables homing permanently, so a follower whose
  target dies keeps its last heading and does not resume HOME. Confirm.
* **DECELERATE has no rate argument and no rest/stop semantics beyond the 1e-6 cutoff.** The 1.08 factor
  per tick and the +/-4 bound are marked provisional in `MotionBehavior`; the new tests pin invariants
  (monotonic, direction-preserving, bounded, eventually at rest), not those constants.

## Tests added

* `DecelerateBehaviorTest`, `ConvergenceEdgeCasesTest`, `ImpactVolleyGateTest` (pure logic).
* `MotionTimingWordsCompositionTest`: text/graph/NBT round trips of compositions with SPLIT, LINK, HOME,
  DELAY, validation of arguments, registry prices, and price relations (+3 per SPLIT child for DECELERATE
  or CONVERGE; TIMER is 2 + ceil(ticks/20) per child).

No dedicated-server (`serverTest`) fixture was added: it needs the Forge toolchain and cannot be
verified without it.
