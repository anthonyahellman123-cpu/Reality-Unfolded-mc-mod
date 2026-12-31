package com.anthonyahellman.realityunfolded.spell;

import com.anthonyahellman.realityunfolded.spell.word.*;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class WordRegistry {
    public static final SpellWordPresentation.ParameterSpec CHAIN_TARGETS =
        new SpellWordPresentation.ParameterSpec(1, 8, 3, 1, "targets");
    public static final SpellWordPresentation.ParameterSpec TICKS =
        new SpellWordPresentation.ParameterSpec(1, 200, 20, 5, "ticks");
    private static final Map<SpellWordId, SpellWord> WORDS = new EnumMap<>(SpellWordId.class);
    private static final Map<SpellWordId, SpellWordPresentation> PRESENTATIONS =
        new EnumMap<>(SpellWordId.class);

    static {
        register(SpellWordId.HARM, new LivingEffectWord(), "Harm", "✦", "EFFECT",
            "Deals direct magical damage to one resolved living target. Use Touch, Nearest, Chain or Impact.");
        register(SpellWordId.HEAL, new LivingEffectWord(), "Heal", "+", "EFFECT",
            "Restores health to one resolved living target. Use Caster to heal yourself.");
        register(SpellWordId.FREEZE, new LivingEffectWord(), "Freeze", "❄", "EFFECT",
            "Chills and slows a resolved living target. Does not freeze terrain.");
        register(SpellWordId.INVISIBLE, new LivingEffectWord(), "Invisible", "◌", "EFFECT",
            "Temporarily grants invisibility to one resolved living target.");
        register(SpellWordId.LIGHTNING, new LightningWord(), "Lightning", "ϟ", "EFFECT",
            "Strikes one resolved living target or a small area at a point. Does not start fires.");
        register(SpellWordId.ALIVE, new LivingConditionWord(), "Alive", "♥", "LOGIC",
            "Tests whether the current resolved living subject is still alive. Use with If.");
        register(SpellWordId.SNEAKING, new LivingConditionWord(), "Sneaking", "↓", "LOGIC",
            "Tests whether the current resolved living subject is sneaking. Use with If.");
        register(SpellWordId.ROCK, new SpaceWord(), "Rock", "⬟", "LOGIC",
            "Tests for a block in the rock tag. Ore has a separate test.");
        register(SpellWordId.AVOID_WALLS, new TravelWord(), "Avoid Walls", "↱", "MOTION",
            "Bend a bolt around a nearby obstruction if there is a clear way back to its course.");
        register(SpellWordId.CONVERGE, new ConvergeWord(), "Converge", "◎", "MOTION",
            "Gather at a point or shared center. After IMPACT, steer the volley to the first living hit. Use POSITION to fix a point.");
        register(SpellWordId.VELOCITY, new VelocityWord(), "Velocity", "⇢", "MOTION",
            "Read or copy a target's motion to a form. Details uses blocks/tick; command numbers use tenths.",
            new SpellWordPresentation.ParameterSpec(-1, 40, -1, 1, "× 0.1 b/t"));
        register(SpellWordId.RETRACE, new RetraceWord(), "Retrace", "↶", "MOTION",
            "Return along this form's own recorded path. New obstacles can interrupt the return.");
        register(SpellWordId.CHAIN, new ChainWord(), "Chain", "↝", "FLOW",
            "Pay per distinct nearby match to run the next words. The first target counts.", CHAIN_TARGETS);
        register(SpellWordId.FLIGHT, new TravelWord(), "Flight", "↗", "MOTION",
            "Maintains travel speed in air and cancels existing gravity. Keeps vertical motion.");
        register(SpellWordId.BOUNCE, new TravelWord(), "Bounce", "↸", "MOTION",
            "Rebounds from block faces. Each armed impact runs once.");
        register(SpellWordId.POSITION, new PositionWord(), "Position", "⌖", "CONTEXT",
            "Captures a fixed point from a subject, block, impact or current origin.");
        register(SpellWordId.AIR, new SpaceWord(), "Air", "◌", "LOGIC",
            "Tests for open, fluid-free space at the selected location.");
        register(SpellWordId.LAND, new SpaceWord(), "Land", "▴", "LOGIC",
            "Tests the selected surface for a solid supporting face.");
        register(SpellWordId.ORE, new SpaceWord(), "Ore", "◈", "LOGIC",
            "Tests the selected block against the Forge ores tag.");
        register(SpellWordId.DETECT, new DetectWord(), "Detect", "◉", "LOGIC",
            "Checks the current query or subject and keeps it available for later words.");
        register(SpellWordId.RISE, new VerticalTravelWord(), "Rise", "⇡", "MOTION",
            "Gradually moves the current manifestation upward through open space or fluid.");
        register(SpellWordId.SINK, new VerticalTravelWord(), "Sink", "⇣", "MOTION",
            "Gradually moves the current manifestation downward through open space or fluid.");
        register(SpellWordId.BLAST, new ImpulseWord(), "Blast", "»", "MOTION",
            "Pushes a selected subject forward, or surrounding subjects outward from a point.");
        register(SpellWordId.VACUUM, new ImpulseWord(), "Vacuum", "◎", "MOTION",
            "Pulls nearby physical subjects toward the selected point once.");
        register(SpellWordId.REDIRECT, new RedirectWord(), "Redirect", "↪", "MOTION",
            "Strengthens course corrections on this manifestation when steering is active.");
        register(SpellWordId.BOLT, new BoltWord(), "Bolt", "◆", "MANIFESTATION",
            "Creates a directed bolt manifestation.");
        register(SpellWordId.BREAK, new BreakWord(), "Break", "▰", "WORLD",
            "Breaks a permitted block using ordinary player drop rules.");
        register(SpellWordId.MINE, new BreakWord(), "Mine", "⛏", "WORLD",
            "Harvests a permitted block. Survival requires a suitable main-hand tool.");
        register(SpellWordId.IGNITE, new IgniteWord(), "Ignite", "♨", "EFFECT",
            "Ignites the impacted entity or surface.");
        register(SpellWordId.IMPACT, new ImpactWord(), "Impact", "⊙", "FLOW",
            "Defers following words until impact.");
        register(SpellWordId.EXPLOSION, new ExplosionWord(), "Explosion", "✦", "EFFECT",
            "Releases a damaging blast.");
        register(SpellWordId.DAMPEN, new AmplifyWord(), "Dampen", "▼", "MODIFIER",
            "Quarters the preceding operation's power with a smaller mana reduction.");
        register(SpellWordId.AMPLIFY, new AmplifyWord(), "Amplify", "▲", "MODIFIER",
            "Doubles the preceding compatible word's power.");
        register(SpellWordId.SPLIT, new SplitWord(), "Split", "⑂", "FLOW",
            "Split the form into siblings. Each runs the following words and pays its own upkeep.",
            new SpellWordPresentation.ParameterSpec(2, 16, 2, 1, "forms"));
        register(SpellWordId.LINK, new LinkWord(), "Link", "∞", "FLOW",
            "Links compatible manifestations in this cast.");
        register(SpellWordId.HOME, new HomeWord(), "Home", "⌖", "MOTION",
            "Steers toward a chosen target or query. Use OTHER HOME for a non-caster target.");
        register(SpellWordId.SELF, new SelfWord(), "Self", "◎", "CONTEXT",
            "Resolves the current manifestation as explicit target context.");
        register(SpellWordId.OTHER, new OtherWord(), "Other", "≠", "CONTEXT",
            "Excludes the caster from this branch's targets, collisions and area effects.");
        register(SpellWordId.ENTITY, new EntityWord(), "Entity", "◇", "CONTEXT",
            "Queries living entities, including the caster. Add OTHER to exclude them.");
        register(SpellWordId.PLAYER, new PlayerWord(), "Player", "♙", "CONTEXT",
            "Queries players, including the caster. Add OTHER to exclude them.");
        register(SpellWordId.NEAREST, new NearestWord(), "Nearest", "⌁", "CONTEXT",
            "Resolves the nearest candidate matching current filters.");
        register(SpellWordId.HOSTILE, new HostileWord(), "Hostile", "☠", "CONTEXT",
            "Restricts an entity query to hostile mobs.");
        register(SpellWordId.UNDEAD, new EntityPropertyWord(EntityQuery.Property.UNDEAD), "Undead", "†", "CONTEXT",
            "Restricts an entity query to undead creatures. Combines with OTHER, HOSTILE, NEAREST and CHAIN.");
        register(SpellWordId.AQUATIC, new EntityPropertyWord(EntityQuery.Property.AQUATIC), "Aquatic", "≈", "CONTEXT",
            "Restricts an entity query to creatures classified as aquatic, not merely standing in water.");
        register(SpellWordId.TOUCH, new TouchWord(), "Touch", "✋", "CONTEXT",
            "Resolves only what the caster can physically reach.");
        register(SpellWordId.SENSE, new SenseWord(), "Sense", "◉", "LOGIC",
            "Begins an immediate world-state condition query.");
        registerBranch(SpellWordId.IF, new IfWord(), "If", "?", "LOGIC",
            "Runs one of two explicit condition branches.");
        register(SpellWordId.NOT, new NotWord(), "Not", "¬", "LOGIC",
            "Negates the current boolean condition.");
        register(SpellWordId.DELAY, new DelayWord(), "Delay", "◷", "FLOW",
            "Suspends this branch and resumes it after server ticks.",
            TICKS);
        register(SpellWordId.TIMER, new DelayWord(), "Timer", "◴", "FLOW",
            "Runs the next words after N ticks while a form travels. Ends the form if last.", TICKS);
        register(SpellWordId.RELEASE, new ReleaseWord(), "Release", "▷", "FLOW",
            "Consumes an available delayed-release boundary.");
        register(SpellWordId.ACCELERATE, new AccelerateWord(), "Accelerate", "»", "MOTION",
            "Continuously increases manifestation speed; repeated words compose.");
        register(SpellWordId.GRAVITY, new GravityWord(), "Gravity", "↓", "MOTION",
            "Applies continuous downward influence.");
        register(SpellWordId.ANTI_GRAVITY, new AntiGravityWord(), "Anti Gravity", "↑", "MOTION",
            "Applies continuous upward influence; it is not FLOAT.");
        register(SpellWordId.ORB, new OrbWord(), "Orb", "●", "MANIFESTATION",
            "Creates a persistent non-impacting magical manifestation.");
        register(SpellWordId.SUSTAIN, new SustainWord(), "Sustain", "◇", "FLOW",
            "Maintains the current manifestation by continuously paying mana.");
        register(SpellWordId.CASTER, new CasterWord(), "Caster", "♙", "CONTEXT",
            "Resolves the casting entity, independent of the current manifestation.");
        register(SpellWordId.FLOAT, new FloatWord(), "Float", "↔", "MOTION",
            "Cancels vertical drift and gravitational influence without freezing execution.");
        register(SpellWordId.DECELERATE, new DecelerateWord(), "Decelerate", "«", "MOTION",
            "Continuously decreases manifestation speed; opposes ACCELERATE.");
    }

    private WordRegistry() {}

    public static SpellWord get(SpellWordId id) {
        SpellWord word = WORDS.get(id);
        if (word == null) throw new IllegalStateException("No implementation registered for " + id);
        return word;
    }

    public static SpellWordPresentation presentation(SpellWordId id) {
        SpellWordPresentation presentation = PRESENTATIONS.get(id);
        if (presentation == null) throw new IllegalStateException("No presentation registered for " + id);
        return presentation;
    }

    public static List<SpellWordPresentation> presentations() {
        return List.copyOf(PRESENTATIONS.values());
    }

    private static void register(SpellWordId id, SpellWord implementation, String displayName,
                                 String glyph, String category, String description) {
        WORDS.put(id, implementation);
        PRESENTATIONS.put(id,
            presentation(id, displayName, glyph, category, description, null, List.of(SpellPort.NEXT)));
    }

    private static void register(SpellWordId id, SpellWord implementation, String displayName,
                                 String glyph, String category, String description,
                                 SpellWordPresentation.ParameterSpec parameter) {
        WORDS.put(id, implementation);
        PRESENTATIONS.put(id,
            presentation(id, displayName, glyph, category, description, parameter, List.of(SpellPort.NEXT)));
    }

    private static void registerBranch(SpellWordId id, SpellWord implementation, String displayName,
                                       String glyph, String category, String description) {
        WORDS.put(id, implementation);
        PRESENTATIONS.put(id, presentation(id, displayName, glyph, category, description, null,
            List.of(SpellPort.TRUE, SpellPort.FALSE)));
    }

    private static SpellWordPresentation presentation(SpellWordId id, String displayName, String glyph,
                                                       String category, String description,
                                                       SpellWordPresentation.ParameterSpec parameter,
                                                       List<SpellPort> outputs) {
        return new SpellWordPresentation(id, displayName, glyph, category, subcategory(category),
            description, outputs, forces(id, category), manaCost(id, category), parameter);
    }

    private static String subcategory(String category) {
        return switch (category) {
            case "MANIFESTATION" -> "Forms";
            case "CONTEXT" -> "Selectors";
            case "LOGIC" -> "Conditions";
            case "FLOW" -> "Events & Time";
            case "MOTION" -> "Physics";
            case "EFFECT" -> "Entity & Area Effects";
            case "MODIFIER" -> "Power";
            case "WORLD" -> "World Interaction";
            default -> "General";
        };
    }

    private static Set<SpellForce> forces(SpellWordId id, String category) {
        if (id == SpellWordId.HEAL || id == SpellWordId.INVISIBLE) return EnumSet.of(SpellForce.UTILITY);
        return switch (category) {
            case "EFFECT", "MANIFESTATION", "MOTION" -> EnumSet.of(SpellForce.COMBAT);
            case "WORLD" -> EnumSet.of(SpellForce.MINING, SpellForce.UTILITY);
            case "CONTEXT", "LOGIC", "FLOW" -> EnumSet.of(SpellForce.UTILITY);
            case "MODIFIER" -> EnumSet.of(SpellForce.COMBAT, SpellForce.UTILITY);
            default -> EnumSet.of(SpellForce.UTILITY);
        };
    }

    private static int manaCost(SpellWordId id, String category) {
        if (id == SpellWordId.DAMPEN) return 0;
        if (id == SpellWordId.LIGHTNING) return 12;
        return switch (category) {
            case "MANIFESTATION" -> 8;
            case "EFFECT", "WORLD" -> 6;
            case "MOTION", "MODIFIER" -> 3;
            case "FLOW" -> 2;
            default -> 1;
        };
    }
}
