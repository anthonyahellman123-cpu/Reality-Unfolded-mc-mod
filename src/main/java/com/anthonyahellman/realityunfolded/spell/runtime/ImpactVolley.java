package com.anthonyahellman.realityunfolded.spell.runtime;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One split or explicit link shares this index, never a world or an entity reference.
 * A claim consumes the signal for one IMPACT gate. Every bolt keeps its own continuation.
 */
public final class ImpactVolley {
    private final Map<UUID, Integer> waiting = new LinkedHashMap<>();

    public void arm(UUID bolt, int gate) {
        waiting.put(bolt, gate);
    }

    public void leave(UUID bolt) {
        waiting.remove(bolt);
    }

    public List<UUID> claim(UUID source) {
        Integer gate = waiting.get(source);
        if (gate == null) return List.of();
        List<UUID> selected = waiting.entrySet().stream()
            .filter(entry -> gate.equals(entry.getValue()) && !source.equals(entry.getKey()))
            .map(Map.Entry::getKey).toList();
        waiting.remove(source);
        selected.forEach(waiting::remove);
        return selected;
    }
}
