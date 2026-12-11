# Reference architecture observations — 2026-12-11
Supplied SilentTinkers-Mod_ref main tree contains README.md, INVESTIGATION.md, REFERENCE_MODS.md only. Its notes cover Silent Gear, Tinkers, compatibility and FTB Quests reference JARs; the JARs and magic mod source are not present in this Git tree. Use the following separately verified upstream Forge-era source references for design study, not copying. Exact local reference JAR versions not recovered.

## Ars Nouveau
[1.20 source at 1d88b27](https://github.com/baileyholl/Ars-Nouveau/tree/1d88b27f8368f5e224b48842db6cfb6dced64cbd/src/main/java/com/hollingsworth/arsnouveau/api/spell)
Inspected SpellContext, SpellResolver and EntitySpellResolver. Execution context is distinct from spell definition; resolver handles cast affordability, different delivery entry points, resume and effect events. Adapt the separation of definition, context, lifecycle and extensibility events. RU keeps its own freeform graph, not Ars's cast-method/effect sequence.

## Psi
[1.20 source at 1703d83](https://github.com/VazkiiMods/Psi/tree/1703d83c90c749fd4148f9bf06e9bd7c984695aa/src/main/java/vazkii/psi)
Inspected api/spell/SpellParam, CompiledSpell, SpellContext and common/spell/SpellCompiler. Parameter acceptance checks assignability/constant constraints; compilation reports missing/invalid parameters and loops; compiled execution handles runtime errors. Adapt typed value/input/output contracts and diagnostic location, not Psi's strict static loop ban or grid/spell limits. RU can allow experimental cycles with explicit execution budgets.

## Iron's Spells 'n Spellbooks
[1.20.1-legacy source at b928995](https://github.com/iron431/irons-spells-n-spellbooks/tree/b928995887aa362467fa999a9c9fb86419f00f2d/src/main/java/io/redspace/ironsspellbooks)
Inspected api/magic/MagicData, api/spells/AbstractSpell, capabilities/magic/MagicManager and SyncedSpellData. Server cast initiation, preconditions, mana synchronization, cast start/finish notifications and tracking-player sync are separate responsibilities. Adapt lifecycle and server-authoritative state synchronization, not hardcoded spells or their assets.

## Application
One RU cast entry point, one typed semantic intermediate representation, server execution instance and ownership model. Client editor proposes data, server validates and pays. Expose suitable pre/post events and synchronize only necessary state. Reference code licenses may restrict redistribution; no external code/assets copied, no dependency added, no license claims or wholesale port approved.
