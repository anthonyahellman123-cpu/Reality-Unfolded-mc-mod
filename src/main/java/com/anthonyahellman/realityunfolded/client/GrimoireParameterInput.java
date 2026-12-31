package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.spell.SpellWordId;
import com.anthonyahellman.realityunfolded.spell.SpellWordPresentation;
import java.math.BigDecimal;
import java.util.Locale;

/** Player-facing parameter syntax: VELOCITY uses real blocks/tick, not its encoded tenths. */
public final class GrimoireParameterInput {
    private GrimoireParameterInput() {}

    public static String display(SpellWordPresentation word, int value) {
        if (word.id() == SpellWordId.VELOCITY) {
            return value < 0 ? "read" : BigDecimal.valueOf(value, 1).stripTrailingZeros().toPlainString();
        }
        return Integer.toString(value);
    }

    public static int parse(SpellWordPresentation word, String text) {
        var spec = word.parameter();
        if (spec == null) throw new IllegalArgumentException("This glyph has no number to edit.");
        String value = text.strip().toLowerCase(Locale.ROOT);
        int parsed;
        try {
            if (word.id() == SpellWordId.VELOCITY) {
                if (value.equals("read") || value.equals("copy") || value.equals("read/copy")) parsed = -1;
                else {
                    // Plain decimal input, never exponents, and no negative velocities except the explicit read mode.
                    if (!value.matches("[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+")) throw new NumberFormatException();
                    parsed = new BigDecimal(value).movePointRight(1).intValueExact();
                }
            } else {
                if (!value.matches("[0-9]+")) throw new NumberFormatException();
                parsed = Integer.parseInt(value);
            }
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException(word.id() == SpellWordId.VELOCITY
                ? "Enter 0–4 blocks/tick in 0.1 increments, or 'read'." : "Enter a whole number.", e);
        }
        if (parsed < spec.minimum() || parsed > spec.maximum()) {
            throw new IllegalArgumentException("Allowed: " + display(word, spec.minimum()) + " to " + display(word, spec.maximum()));
        }
        return parsed;
    }
}
