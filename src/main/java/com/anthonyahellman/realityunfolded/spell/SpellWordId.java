package com.anthonyahellman.realityunfolded.spell;

import java.util.Locale;

public enum SpellWordId {
    BOLT(true),
    BREAK(false),
    IGNITE(true),
    IMPACT(false),
    EXPLOSION(true),
    AMPLIFY(false),
    SPLIT(false),
    LINK(false),
    HOME(false),
    SELF(false),
    ENTITY(false),
    PLAYER(false),
    NEAREST(false),
    HOSTILE(false),
    TOUCH(false),
    SENSE(false),
    IF(false),
    NOT(false),
    DELAY(false),
    RELEASE(false),
    ACCELERATE(false),
    GRAVITY(false),
    ANTI_GRAVITY(false),
    ORB(true),
    SUSTAIN(false),
    CASTER(false),
    FLOAT(false),
    DECELERATE(false),
    BLAST(true),
    VACUUM(true),
    REDIRECT(false),
    RISE(false),
    SINK(false),
    POSITION(false),
    AIR(false),
    LAND(false),
    ORE(false),
    DETECT(false),
    TIMER(false),
    FLIGHT(false),
    BOUNCE(false),
    DAMPEN(false),
    MINE(false),
    OTHER(false),
    CHAIN(false),
    VELOCITY(false),
    RETRACE(false),
    CONVERGE(false),
    AVOID_WALLS(false),
    ROCK(false),
    UNDEAD(false),
    AQUATIC(false),
    HARM(true),
    HEAL(true),
    FREEZE(true),
    INVISIBLE(true),
    LIGHTNING(true),
    ALIVE(false),
    SNEAKING(false);

    private final boolean acceptsPower;

    SpellWordId(boolean acceptsPower) {
        this.acceptsPower = acceptsPower;
    }

    public boolean isPowerModifier() {
        return this == AMPLIFY || this == DAMPEN;
    }

    public double modifyPower(double previous) {
        return switch (this) {
            case AMPLIFY -> previous * 2.0;
            case DAMPEN -> previous * .25;
            default -> throw new IllegalArgumentException("Expected a power modifier");
        };
    }

    public boolean isTimed() {
        return this == DELAY || this == TIMER;
    }

    public boolean acceptsPower() {
        return acceptsPower;
    }

    public static SpellWordId parse(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }
}
