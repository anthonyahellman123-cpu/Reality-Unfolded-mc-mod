# Runtime lifecycle hardening — 2026-12-11

Paid DELAY pauses active manifestation lifetime; 200-tick DELAY can now preserve a 120-active-tick bolt. Lifetime age is persisted. Impact is ignored while suspended and the armed continuation is consumed before execution. Removed manifestations remove their queued DELAY references; owner logout, death and dimension change cancel old-level delayed work and discard suspended manifestations. Level unload and server stopping remove ephemeral queues. Saved entities marked delayed are discarded on first server tick because the queue cannot be reconstructed from existing entity NBT. This intentionally fails closed, not a refund or permanent timer-persistence policy. Legacy saves without active age begin at zero; ongoing paid delays do not survive server restart yet.

Caster lookup is level-local and alive; resumed execution without the caster in that level terminates. Stale delayed entity targets are cleared before continuation; no cross-world effects via stale references. Link particle lines are capped at 128 steps per segment (visual engineering guard, not a distance mechanic). Existing active manifestations are not globally deleted on owner logout; their further execution is guarded. Actual client/world integration tests are still required.

An impact that schedules a paid DELAY now keeps the spent manifestation until the continuation resumes; its impact is consumed and cannot be rearmed. If no additional delay is scheduled, the spent entity is removed. This prevents IMPACT → DELAY from canceling its own queued work.

## Shared manifestations and bounded dispatch

A manifestation stays suspended while any of its delayed siblings remain queued. A due callback is removed just before execution, so earlier callbacks can still cancel siblings in the same batch. Each level dispatches up to 32 due callbacks per tick in queue order. Under load, the remainder wait for another tick and the prepaid suspension stays in effect without a second charge. All roots of one callback share the existing synchronous execution budget. These dispatch limits are provisional server-work controls.

Delayed targets must still resolve to the same live entity in the execution level. BOLT and ORB stop their branch if Forge rejects the spawn. A spent impact manifestation is removed after its final continuation unless that continuation schedules another delay. Restart persistence remains open.

## Timed motion update, 2026-12-13

See [the void motion playtest](void-motion-playtest.md) for current semantics. The shared scheduler now distinguishes holds from moving timers. Both preserve active lifetime, and only a hold freezes movement. A queued spent impact remains at its contact point. Rebound contacts on live bolts consume armed continuations once and can continue traveling. The old server particle line loop has been replaced by client-side interpolated LINK geometry and a 32-step dust fallback.
