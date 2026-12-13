package com.anthonyahellman.realityunfolded.spell;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SpellProgram {
    public static final int TERMINAL = -1;

    private final int rootNode;
    private final Map<Integer, SpellNode> nodes;
    private final String source;
    private final boolean segmentedPayment;
    private final boolean needsHistory;
    private final boolean hasChain;

    public SpellProgram(int rootNode, List<SpellNode> nodes, String source) {
        this(rootNode, nodes, source, false);
    }

    private SpellProgram(int rootNode, List<SpellNode> nodes, String source, boolean segmentedPayment) {
        this.segmentedPayment = segmentedPayment;
        this.rootNode = rootNode;
        this.nodes = new LinkedHashMap<>();
        for (SpellNode node : nodes) this.nodes.put(node.id(), node);
        this.source = source;
        this.hasChain = nodes.stream().anyMatch(n -> n.word() == SpellWordId.CHAIN);
        this.needsHistory = nodes.stream().anyMatch(n -> n.word() == SpellWordId.RETRACE);
    }

    public boolean hasChain() { return hasChain; }

    public boolean needsHistory() { return needsHistory; }

    public boolean segmentedPayment() { return segmentedPayment; }

    public SpellProgram withSegmentedPayment(boolean value) {
        return new SpellProgram(rootNode, nodes(), source, value);
    }

    public int rootNode() {
        return rootNode;
    }

    public SpellNode node(int id) {
        return nodes.get(id);
    }

    public List<SpellNode> nodes() {
        return List.copyOf(nodes.values());
    }

    public String source() {
        return source;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("root", rootNode);
        tag.putInt("language_version", SpellLanguageVersion.CURRENT);
        tag.putBoolean("segmented_payment", segmentedPayment);
        tag.putString("source", source);
        ListTag serializedNodes = new ListTag();
        for (SpellNode node : nodes.values()) serializedNodes.add(node.save());
        tag.put("nodes", serializedNodes);
        return tag;
    }

    public static SpellProgram load(CompoundTag tag) {
        int version = tag.getInt("language_version");
        boolean legacy = version < SpellLanguageVersion.SELF_IS_FORM;
        ListTag serializedNodes = tag.getList("nodes", Tag.TAG_COMPOUND);
        List<SpellNode> nodes = new java.util.ArrayList<>();
        for (int i = 0; i < serializedNodes.size(); i++) {
            SpellNode node = SpellNode.load(serializedNodes.getCompound(i));
            if (legacy && node.word() == SpellWordId.SELF) {
                node = new SpellNode(node.id(), SpellLanguageVersion.migrateLegacyWord(node.word()),
                    node.integerArgument(), node.powerMultiplier(), node.next());
            }
            if (version < SpellLanguageVersion.EXPLICIT_OTHER && SpellLanguageVersion.targetingChanged(node.word())) {
                node = new SpellNode(node.id(), node.word(), node.integerArgument(), node.powerMultiplier(), node.next(), true);
            }
            nodes.add(node);
        }
        return new SpellProgram(tag.getInt("root"), nodes, legacy ? SpellLanguageVersion.migrateLegacySource(tag.getString("source"))
            : tag.getString("source"), tag.getBoolean("segmented_payment"));
    }
}
