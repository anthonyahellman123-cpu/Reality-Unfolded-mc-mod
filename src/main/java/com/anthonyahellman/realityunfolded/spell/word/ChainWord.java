package com.anthonyahellman.realityunfolded.spell.word;

import com.anthonyahellman.realityunfolded.network.ModNetwork;
import com.anthonyahellman.realityunfolded.network.SpellVisualPacket;
import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.runtime.TargetResolver;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Run a suffix at distinct living recipients. Each step searches from the last recipient. */
public final class ChainWord implements SpellWord {
    @Override public WordOutcome execute(SpellProgram program, SpellNode node, SpellExecutionContext context) {
        EntityQuery query = context.selectionQuery();
        LivingEntity current;
        if (context.entityTarget() instanceof LivingEntity living) {
            current = living;
            if (query == null) query = EntityQuery.entities();
        } else if (context.entityTarget() == null && query != null) {
            current = TargetResolver.nearest(context, query);
        } else {
            return WordOutcome.terminate(context.withCondition(false));
        }
        Set<UUID> visited = new HashSet<>();
        int count = Math.min(WordRegistry.CHAIN_TARGETS.maximum(), node.integerArgument());
        Vec3 previous = null;
        while (current != null && visited.size() < count && SpellExecutor.canResumeSynchronously()) {
            if (!current.isAlive() || current.isSpectator() || !context.permits(current)
                || current.level() != context.level() || !visited.add(current.getUUID())) break;
            Vec3 center = current.getBoundingBox().getCenter();
            if (previous != null) {
                ModNetwork.visual(context.level(), SpellVisualPacket.Kind.CHAIN, previous, center, 0);
            }
            var branch = context.atRecipient(current, query, center);
            SpellTrace.note(branch, "CHAIN " + visited.size() + " → " + current.getType());
            SpellExecutor.execute(program, node.next(), branch);
            if (visited.size() >= count || context.caster() == null) break;
            previous = center;
            current = TargetResolver.nextHop(context, query, center, visited);
        }
        SpellTrace.note(context, "CHAIN reached " + visited.size() + " of " + count);
        return visited.isEmpty() ? WordOutcome.terminate(context.withCondition(false)) : WordOutcome.suspend(context);
    }
}
