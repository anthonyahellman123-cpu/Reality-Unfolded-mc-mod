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
    BOUNCE(false);

    private final boolean acceptsPower;

    SpellWordId(boolean acceptsPower) {
        this.acceptsPower = acceptsPower;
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
