package com.anthonyahellman.realityunfolded.spell;

/** A saved definition must retain its original intent across semantic corrections. */
public final class SpellLanguageVersion {
    public static final int CURRENT = 2;
    private SpellLanguageVersion() {}

    public static SpellWordId migrateLegacyWord(SpellWordId word) {
        return word == SpellWordId.SELF ? SpellWordId.CASTER : word;
    }

    public static String migrateLegacySource(String source) {
        return source.replaceAll("(?i)(?<![A-Z0-9_])SELF(?![A-Z0-9_])", "CASTER");
    }
}
