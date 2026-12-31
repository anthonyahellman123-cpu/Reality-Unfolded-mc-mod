package com.anthonyahellman.realityunfolded.spell;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/** Immutable, conjunctive entity-query description carried by one active cast branch. */
public record EntityQuery(Kind kind, Set<Property> properties, boolean includeCaster) {
    public enum Kind { ENTITY, PLAYER }
    public enum Property { HOSTILE, UNDEAD, AQUATIC }

    public EntityQuery {
        Objects.requireNonNull(kind);
        properties = Set.copyOf(properties);
    }

    /** Keep the original constructor for existing callers. */
    public EntityQuery(Kind kind, boolean hostileOnly, boolean includeCaster) {
        this(kind, hostileOnly ? Set.of(Property.HOSTILE) : Set.of(), includeCaster);
    }

    public static EntityQuery entities() {
        return new EntityQuery(Kind.ENTITY, Set.of(), true);
    }

    public static EntityQuery players() {
        return new EntityQuery(Kind.PLAYER, Set.of(), true);
    }

    public EntityQuery other() {
        return new EntityQuery(kind, properties, false);
    }

    public EntityQuery hostile() { return withProperty(Property.HOSTILE); }
    public boolean hostileOnly() { return requires(Property.HOSTILE); }
    public boolean requires(Property property) { return properties.contains(property); }

    public EntityQuery withProperty(Property property) {
        if (requires(property)) return this;
        var next = EnumSet.noneOf(Property.class);
        next.addAll(properties);
        next.add(Objects.requireNonNull(property));
        return new EntityQuery(kind, next, includeCaster);
    }
}
