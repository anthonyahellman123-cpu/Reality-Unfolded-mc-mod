# Domain presentation requirements

Owner direction, 2026-12-11: Domain visuals are required even for the private alpha. A Domain must communicate authority, identity, activation and meaningful law feedback; spectacle is part of the intended experience.

## Affected-player entry notification

Display a screen notification to a player upon coming under another player's Domain authority. Do not display this notification to the Domain's own caster, or for a Domain that does not affect players. This applies across all six frameworks, not just those with a visible enclosing shell.

Proposed implementation (presentation and lifecycle details provisional):
- Compute applicability server-side using the Domain's actual authority and player eligibility rules, not merely distance or visible geometry.
- Notify on transition from not subject to subject, including an initial expansion over a player, entry into existing authority, or eligibility changing while within it. A particular law need not have triggered yet.
- Do not repeat the notification each tick while continuously subject to the same Domain instance. Re-entry may notify again. Track membership by player UUID and Domain instance; clean up on removal, logout, dimension changes and collapse.
- Send only to the eligible affected player. Display caster identity, and Domain name if available. Suggested text: "You are now under [caster]'s Domain."
- A short stylized title/overlay, not a modal that blocks controls. Duration, animation, color, sound, overlapping-notification handling and any optional exit cue are presentation decisions still open.
- Do not conflate notification eligibility with actual damage, law activation, immunity, Domain conflict resolution, or reserve drain. In particular, no implicit caster immunity is introduced by suppressing the caster's own entry notification.

No Domain runtime is implemented by this documentation change. Test entry, expansion, non-player-targeting Domains, caster exclusion from notices, repeated ticks, exit/re-entry, and cleanup when the runtime exists.

## HUD placement
Owner preference: horizontally centered, upper-middle of the screen (x=5, y=7 on a 10×10 bottom-origin coordinate grid). Anchor at 50% of GUI width and 30% of GUI height measured from the top (70% from bottom). Scale with GUI dimensions, not fixed physical pixels. Keep the crosshair and hotbar clear; the exact overlay size, typography and animation remain provisional.
