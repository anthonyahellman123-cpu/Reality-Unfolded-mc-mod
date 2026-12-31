package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphDraft;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphDraft.Node;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphDraft.Edge;
import java.util.*;

/** Reversible editor conveniences; never infer a branch or alter runtime word semantics. */
public final class GrimoireGraphTools {
    private GrimoireGraphTools() {}
    public static final int NODE_WIDTH = 106, NODE_HEIGHT = 34;
    private static final int COLUMN = NODE_WIDTH + 38, ROW = NODE_HEIGHT + 24;

    public record Point(int x, int y) {}
    public record Insertion(Node node, String error) {
        public boolean success() { return node != null; }
    }

    /** An insertion preserves the old edge's port and its destination. A branch glyph needs manual wiring. */
    public static Insertion insert(SpellGraphDraft graph, int source, SpellPort port, SpellWordId word,
                                   int x, int y) {
        var before = graph.edges().stream().filter(e -> e.from() == source && e.port() == port).findFirst().orElse(null);
        if (before == null) return new Insertion(null, "Choose an already-connected output to insert a glyph.");
        var outputs = WordRegistry.presentation(word).outputs();
        if (outputs.size() != 1) return new Insertion(null, "A branching glyph needs manual connections.");
        if (graph.node(before.to()) == null || graph.node(source) == null) {
            return new Insertion(null, "The old connection is no longer available.");
        }
        if (graph.nodes().size() >= SpellGraphDraft.MAX_NODES || graph.edges().size() >= SpellGraphDraft.MAX_EDGES) {
            return new Insertion(null, "The graph has reached its safety limit.");
        }

        Point free = openPosition(graph, x, y);
        Node added = graph.add(word, free.x(), free.y());
        if (added != null && graph.connect(source, port, added.id())
            && graph.connect(added.id(), outputs.get(0), before.to())) return new Insertion(added, "");
        // Preserve the original topology if an unexpected graph guard rejects either connection.
        if (added != null) {
            graph.remove(added.id());
            graph.connect(source, port, before.to());
        }
        return new Insertion(null, "The graph rejected that insertion.");
    }

    /** Copy the word and parameter as a loose glyph. Legacy targeting is never cloned into a new id. */
    public static Node duplicate(SpellGraphDraft graph, int id) {
        Node original = graph.node(id);
        if (original == null) return null;
        Point position = openPosition(graph, original.x(), original.y()+ROW);
        Node added = graph.add(original.word(), position.x(), position.y());
        if (added == null) return null;
        if (WordRegistry.presentation(original.word()).hasPlayerParameter()) {
            graph.setParameter(added.id(), original.integerArgument());
        }
        return graph.node(added.id());
    }

    /** Delete only an unambiguous linear glyph and reconnect its incoming paths to its existing successor. */
    public static boolean removeAndBridge(SpellGraphDraft graph, int id) {
        Node removed = graph.node(id);
        if (removed == null || id == graph.rootId()
            || WordRegistry.presentation(removed.word()).outputs().size() != 1) return false;
        List<Edge> incoming = graph.edges().stream().filter(e -> e.to() == id).toList();
        List<Edge> outgoing = graph.edges().stream().filter(e -> e.from() == id).toList();
        if (incoming.isEmpty() || outgoing.size() != 1) return false;
        int target = outgoing.get(0).to();
        if (target == id || graph.node(target) == null) return false;
        for (Edge edge : incoming) {
            Node source = graph.node(edge.from());
            if (source == null || edge.from() == target || edge.from() == id
                || !WordRegistry.presentation(source.word()).outputs().contains(edge.port())) return false;
        }
        graph.remove(id);
        for (Edge edge : incoming) graph.connect(edge.from(), edge.port(), target);
        return true;
    }

    /** Deterministic breadth-first arrangement; shared suffixes appear once. Loops keep their original wires. */
    public static void arrange(SpellGraphDraft graph) {
        if (graph.nodes().isEmpty()) return;
        Map<Integer, List<Integer>> layers = new TreeMap<>();
        Set<Integer> visited = new HashSet<>();
        ArrayDeque<Point> pending = new ArrayDeque<>();
        if (graph.node(graph.rootId()) != null) pending.add(new Point(graph.rootId(), 0));
        Map<Integer, List<Edge>> outgoing = new HashMap<>();
        for (Edge edge : graph.edges()) outgoing.computeIfAbsent(edge.from(), ignored -> new ArrayList<>()).add(edge);
        for (var edges : outgoing.values()) edges.sort(Comparator.comparing(Edge::port).thenComparingInt(Edge::to));
        while (!pending.isEmpty()) {
            Point current = pending.removeFirst();
            int id = current.x(), depth = current.y();
            if (graph.node(id) == null || !visited.add(id)) continue;
            layers.computeIfAbsent(depth, ignored -> new ArrayList<>()).add(id);
            for (Edge edge : outgoing.getOrDefault(id, List.of())) pending.addLast(new Point(edge.to(), depth+1));
        }
        int maxDepth = layers.isEmpty() ? 0 : Collections.max(layers.keySet());
        int xOrigin = -(maxDepth*COLUMN)/2;
        int lowestY = 0;
        for (var layer : layers.entrySet()) {
            var ids = layer.getValue();
            int yOrigin = -((ids.size()-1)*ROW)/2;
            for (int i = 0; i < ids.size(); i++) {
                int y = yOrigin+i*ROW;
                graph.move(ids.get(i), xOrigin+layer.getKey()*COLUMN, y);
                lowestY = Math.max(lowestY, y);
            }
        }
        var loose = graph.nodes().stream().filter(n -> !visited.contains(n.id()))
            .sorted(Comparator.comparingInt(Node::id)).toList();
        int looseColumns = Math.max(1, Math.min(8, loose.size()));
        for (int i = 0; i < loose.size(); i++) graph.move(loose.get(i).id(),
            -(looseColumns-1)*COLUMN/2 + i%looseColumns*COLUMN,
            lowestY+2*ROW+i/looseColumns*ROW);
    }

    /** Find a nearby free location within the graph's coordinate bounds. */
    public static Point openPosition(SpellGraphDraft graph, int x, int y) {
        int bound = SpellGraphDraft.MAX_COORDINATE;
        int baseX = Math.max(-bound, Math.min(bound, x));
        int baseY = Math.max(-bound, Math.min(bound, y));
        var existing = graph.nodes();
        for (int ring = 0; ring <= 10; ring++) {
            for (int dy = -ring; dy <= ring; dy++) for (int dx = -ring; dx <= ring; dx++) {
                if (Math.max(Math.abs(dx), Math.abs(dy)) != ring) continue;
                int px = baseX + dx*COLUMN, py = baseY + dy*ROW;
                if (px < -bound || px > bound || py < -bound || py > bound) continue;
                if (existing.stream().noneMatch(n -> Math.abs(n.x()-px) < NODE_WIDTH+8
                    && Math.abs(n.y()-py) < NODE_HEIGHT+8)) return new Point(px,py);
            }
        }
        // Even at a coordinate corner the scan has more candidates than the graph's 64 nodes.
        return new Point(baseX, baseY);
    }
}
