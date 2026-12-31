package com.anthonyahellman.realityunfolded.grimoire;

import net.minecraft.nbt.CompoundTag;
import com.anthonyahellman.realityunfolded.spell.SpellLanguageVersion;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

public final class GrimoireData {
    public static final int SLOT_COUNT = 8;
    public static final int MAX_NAME_LENGTH = 48;
    public static final int MAX_SOURCE_LENGTH = 1024;
    public static final int MAX_GRAPH_LENGTH = 16_384;
    private static final String ROOT_KEY = "reality_unfolded_grimoire";
    private static final String INITIALIZED_KEY = "initialized";
    private static final String SELECTED_KEY = "selected_slot";

    private final CompoundTag tag;

    GrimoireData(CompoundTag tag) {
        this.tag = tag;
        initialize();
    }

    public static GrimoireData get(Player player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag grimoire = persisted.getCompound(ROOT_KEY);
        persisted.put(ROOT_KEY, grimoire);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        return new GrimoireData(grimoire);
    }

    private void initialize() {
        if (!tag.getBoolean(INITIALIZED_KEY)) {
            tag.putInt(SELECTED_KEY, 0);
            for (int i = 0; i < SLOT_COUNT; i++) {
                tag.putString(nameKey(i), "Spell " + (i + 1));
                tag.putString(sourceKey(i), "");
                tag.putString(graphKey(i), "");
            }
            tag.putBoolean(INITIALIZED_KEY, true);
        }
        int version = tag.getInt("language_version");
        if (version < SpellLanguageVersion.CURRENT) {
            for (int i = 0; i < SLOT_COUNT; i++) {
                if (tag.getString(graphKey(i)).isBlank() && !tag.getString(sourceKey(i)).isBlank()) {
                    if (version < SpellLanguageVersion.SELF_IS_FORM) {
                        tag.putString(sourceKey(i), SpellLanguageVersion.migrateLegacySource(tag.getString(sourceKey(i))));
                    }
                    tag.putBoolean(legacyKey(i), version < SpellLanguageVersion.EXPLICIT_OTHER);
                }
            }
            tag.putInt("language_version", SpellLanguageVersion.CURRENT);
        }
        tag.putInt(SELECTED_KEY, clampSlot(tag.getInt(SELECTED_KEY)));
    }

    public int selectedSlot() {
        return clampSlot(tag.getInt(SELECTED_KEY));
    }

    public void setSelectedSlot(int slot) {
        tag.putInt(SELECTED_KEY, clampSlot(slot));
    }

    public SpellSlot slot(int slot) {
        int safeSlot = clampSlot(slot);
        return new SpellSlot(tag.getString(nameKey(safeSlot)), tag.getString(sourceKey(safeSlot)),
            tag.getString(graphKey(safeSlot)), tag.getBoolean(legacyKey(safeSlot)));
    }

    public void saveSlot(int slot, String name, String source) {
        saveSlot(slot, name, source, "");
    }

    public void saveSlot(int slot, String name, String source, String graph) {
        int safeSlot = clampSlot(slot);
        tag.remove(legacyKey(safeSlot));
        tag.putString(nameKey(safeSlot), normalizedName(safeSlot, name));
        tag.putString(sourceKey(safeSlot), sanitize(source, MAX_SOURCE_LENGTH, ""));
        tag.putString(graphKey(safeSlot), sanitize(graph, MAX_GRAPH_LENGTH, ""));
    }

    public Snapshot snapshot() {
        List<SpellSlot> slots = new ArrayList<>(SLOT_COUNT);
        for (int i = 0; i < SLOT_COUNT; i++) slots.add(slot(i));
        return new Snapshot(selectedSlot(), slots);
    }

    public static boolean isValidSlot(int slot) {
        return slot >= 0 && slot < SLOT_COUNT;
    }

    public static String normalizedName(int slot, String name) {
        return sanitize(name, MAX_NAME_LENGTH, "Spell " + (clampSlot(slot) + 1));
    }

    private static String sanitize(String value, int maximum, String fallback) {
        String safe = value == null ? fallback : value.strip();
        if (safe.isEmpty() && !fallback.isEmpty()) safe = fallback;
        return safe.length() <= maximum ? safe : safe.substring(0, maximum);
    }

    private static int clampSlot(int slot) {
        return Math.max(0, Math.min(SLOT_COUNT - 1, slot));
    }

    private static String nameKey(int slot) {
        return "slot_" + slot + "_name";
    }

    private static String sourceKey(int slot) {
        return "slot_" + slot + "_source";
    }

    private static String graphKey(int slot) {
        return "slot_" + slot + "_graph";
    }

    private static String legacyKey(int slot) {
        return "slot_" + slot + "_legacy_targeting";
    }

    public record SpellSlot(String name, String source, String graph, boolean legacyTargeting) {
        public SpellSlot(String name, String source, String graph) { this(name, source, graph, false); }
        public SpellSlot(String name, String source) { this(name, source, ""); }
        public String revision() { return GrimoireSlotRevision.of(name, source, graph, legacyTargeting); }
    }

    public record Snapshot(int selectedSlot, List<SpellSlot> slots) {
        public Snapshot {
            slots = List.copyOf(slots);
        }
    }
}

