package com.anthonyahellman.realityunfolded.spell.programmer;

import com.anthonyahellman.realityunfolded.spell.SpellPort;
import com.anthonyahellman.realityunfolded.spell.SpellWordId;
import com.anthonyahellman.realityunfolded.spell.WordRegistry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Editable positioned graph shared by the client canvas and server safety compiler. */
public final class SpellGraphDraft {
    public static final int MAX_NODES = 64;
    public static final int MAX_NODE_ID = 4095;
    public static final int MAX_EDGES = 128;
    public static final int MAX_COORDINATE = 8192;

    private final List<Node> nodes = new ArrayList<>();
    private final List<Edge> edges = new ArrayList<>();
    private int rootId = -1;
    private int nextId;
    private long semanticRevision;

    public List<Node> nodes() { return List.copyOf(nodes); }
    public List<Edge> edges() { return List.copyOf(edges); }
    public int rootId() { return rootId; }
    public long semanticRevision() { return semanticRevision; }

    public Node add(SpellWordId word, int x, int y) {
        if (nodes.size() >= MAX_NODES) return null;
        var parameter = WordRegistry.presentation(word).parameter();
        int argument = parameter == null ? 0 : parameter.defaultValue();
        int id = allocateId();
        Node node = new Node(id, word, argument, clampCoordinate(x), clampCoordinate(y));
        nodes.add(node);
        semanticRevision++;
        if (rootId < 0) rootId = node.id();
        return node;
    }

    private int allocateId() {
        // Preserve monotonic IDs until the wire-format range is exhausted, then reuse free IDs.
        if (nextId > MAX_NODE_ID) nextId = 0;
        while (node(nextId) != null) nextId = (nextId + 1) % (MAX_NODE_ID + 1);
        return nextId++;
    }

    public void addLoaded(Node node) {
        nodes.add(node);
        semanticRevision++;
        nextId = Math.max(nextId, node.id() + 1);
    }

    public void addLoaded(Edge edge) { edges.add(edge); semanticRevision++; }
    public void setRootId(int value) { if (rootId != value) { rootId = value; semanticRevision++; } }

    public void move(int id, int x, int y) {
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            if (node.id() == id) {
                nodes.set(i, new Node(id, node.word(), node.integerArgument(),
                    clampCoordinate(x), clampCoordinate(y), node.legacyTargeting()));
                return;
            }
        }
    }

    public void adjustParameter(int id, int direction) {
        adjustParameter(id, direction, false);
    }

    public void adjustParameter(int id, int direction, boolean fine) {
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            if (node.id() != id) continue;
            var parameter = WordRegistry.presentation(node.word()).parameter();
            if (parameter == null) return;
            int argument = Math.max(parameter.minimum(), Math.min(parameter.maximum(),
                node.integerArgument() + Integer.compare(direction, 0) * (fine ? 1 : parameter.step())));
            if (argument != node.integerArgument()) {
                nodes.set(i, new Node(id, node.word(), argument, node.x(), node.y(), node.legacyTargeting()));
                semanticRevision++;
            }
            return;
        }
    }

    /** Sets an exact player parameter without silently clamping invalid typed values. */
    public boolean setParameter(int id, int value) {
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            if (node.id() != id) continue;
            var spec = WordRegistry.presentation(node.word()).parameter();
            if (spec == null || value < spec.minimum() || value > spec.maximum()) return false;
            if (value != node.integerArgument()) {
                nodes.set(i, new Node(id, node.word(), value, node.x(), node.y(), node.legacyTargeting()));
                semanticRevision++;
            }
            return true;
        }
        return false;
    }

    public boolean connect(int from, SpellPort port, int to) {
        if (from == to || node(from) == null || node(to) == null) return false;
        if (!WordRegistry.presentation(node(from).word()).outputs().contains(port)) return false;
        edges.removeIf(edge -> edge.from() == from && edge.port() == port);
        if (edges.size() >= MAX_EDGES) return false;
        Edge edge = new Edge(from, to, port);
        if (!edges.contains(edge)) edges.add(edge);
        semanticRevision++;
        return true;
    }

    public void disconnect(int from, SpellPort port) {
        if (edges.removeIf(edge -> edge.from() == from && edge.port() == port)) semanticRevision++;
    }

    public void remove(int id) {
        if (nodes.removeIf(node -> node.id() == id)) semanticRevision++;
        if (edges.removeIf(edge -> edge.from() == id || edge.to() == id)) semanticRevision++;
        if (rootId == id) rootId = nodes.stream().min(Comparator.comparingInt(Node::id))
            .map(Node::id).orElse(-1);
    }

    public Node node(int id) {
        return nodes.stream().filter(node -> node.id() == id).findFirst().orElse(null);
    }

    public void clear() {
        if (!nodes.isEmpty() || !edges.isEmpty() || rootId != -1) semanticRevision++;
        nodes.clear();
        edges.clear();
        rootId = -1;
        nextId = 0;
    }

    private static int clampCoordinate(int value) {
        return Math.max(-MAX_COORDINATE, Math.min(MAX_COORDINATE, value));
    }

    public record Node(int id, SpellWordId word, int integerArgument, int x, int y, boolean legacyTargeting) {
        public Node(int id, SpellWordId word, int integerArgument, int x, int y) {
            this(id, word, integerArgument, x, y, false);
        }
    }
    public record Edge(int from, int to, SpellPort port) {}
}

