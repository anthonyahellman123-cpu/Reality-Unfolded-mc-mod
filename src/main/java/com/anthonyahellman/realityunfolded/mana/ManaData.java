package com.anthonyahellman.realityunfolded.mana;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Player-owned ledger. Access and mutations belong to the server thread. */
public final class ManaData {
    public static final double DEFAULT_MAX_MANA = 100.0D;
    public static final double DEFAULT_REGEN_PER_SECOND = 1.0D;
    private static final String ROOT_KEY = "reality_unfolded_mana";
    private static final String CURRENT = "current";
    private static final String MAXIMUM = "maximum";
    private static final String REGEN = "regen_per_second";
    private final CompoundTag tag;

    ManaData(CompoundTag tag) {
        this.tag = tag;
        if (tag.isEmpty()) {
            tag.putDouble(MAXIMUM, DEFAULT_MAX_MANA);
            tag.putDouble(CURRENT, DEFAULT_MAX_MANA);
            tag.putDouble(REGEN, DEFAULT_REGEN_PER_SECOND);
        }
        tag.putBoolean("initialized", true);
        double max = nonnegative(MAXIMUM, DEFAULT_MAX_MANA);
        tag.putDouble(MAXIMUM, max);
        tag.putDouble(CURRENT, Math.min(max, nonnegative(CURRENT, 0)));
        tag.putDouble(REGEN, nonnegative(REGEN, DEFAULT_REGEN_PER_SECOND));
    }

    public static ManaData get(ServerPlayer player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag mana = persisted.getCompound(ROOT_KEY);
        persisted.put(ROOT_KEY, mana);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        return new ManaData(mana);
    }

    public double current() { return tag.getDouble(CURRENT); }
    public double maximum() { return tag.getDouble(MAXIMUM); }
    public double regenPerSecond() { return tag.getDouble(REGEN); }

    public ManaSnapshot snapshot() {
        return new ManaSnapshot(current(), maximum(), regenPerSecond());
    }

    /** Preserve the ledger across entity replacement without replacing other mods' data. */
    static void copyTo(Player original, ServerPlayer replacement) {
        CompoundTag oldPersisted = original.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!oldPersisted.contains(ROOT_KEY, Tag.TAG_COMPOUND)) return;
        CompoundTag newPersisted = replacement.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        newPersisted.put(ROOT_KEY, oldPersisted.getCompound(ROOT_KEY).copy());
        replacement.getPersistentData().put(Player.PERSISTED_NBT_TAG, newPersisted);
    }

    /** Fail closed, including values too small to change the stored balance. */
    public boolean consume(double amount) {
        double before = current();
        if (!Double.isFinite(amount) || amount <= 0 || amount > before) return false;
        double next = before - amount;
        if (next >= before || next < 0) return false;
        tag.putDouble(CURRENT, next);
        return true;
    }

    public boolean regenerate(int elapsedTicks) {
        if (elapsedTicks <= 0 || current() >= maximum()) return false;
        double amount = snapshot().effectiveRegeneration() * (elapsedTicks / 20.0D);
        double next = Math.min(maximum(), current() + amount);
        if (!Double.isFinite(next) || next <= current()) return false;
        tag.putDouble(CURRENT, next);
        return true;
    }

    private double nonnegative(String key, double fallback) {
        if (!tag.contains(key, Tag.TAG_ANY_NUMERIC)) return fallback;
        double value = tag.getDouble(key);
        return Double.isFinite(value) && value >= 0 ? value : fallback;
    }
}
