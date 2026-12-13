package com.anthonyahellman.realityunfolded.spell.runtime;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import com.anthonyahellman.realityunfolded.entity.SpellManifestationEntity;
import com.anthonyahellman.realityunfolded.spell.SpellExecutionContext;
import com.anthonyahellman.realityunfolded.spell.SpellPhase;
import com.anthonyahellman.realityunfolded.spell.WordOutcome;
import net.minecraft.world.entity.LivingEntity;
import com.anthonyahellman.realityunfolded.spell.SpellTrace;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.*;

/** Join siblings after all same-tick timers have resumed. Requests retain no world or entity. */
@Mod.EventBusSubscriber(modid = RealityUnfolded.MOD_ID)
public final class ConvergenceRuntime {
    private record Group(UUID cast, int node) {}
    private record Request(Group group, @Nullable Vec3 goal) {}
    private static final Map<ServerLevel, Map<UUID, Request>> REQUESTS = new WeakHashMap<>();
    private static final int LEVEL_LIMIT = 256;

    private ConvergenceRuntime() {}

    /** A spent source can signal its surviving peers, including a single remaining sibling. */
    public static WordOutcome onImpact(SpellExecutionContext context) {
        var source = context.manifestation();
        if (source == null || source.isRemoved()) return WordOutcome.terminate(context);
        boolean fixed = context.focus() == SpellExecutionContext.Focus.POINT;
        UUID target = null;
        if (!fixed) {
            if (!(context.entityTarget() instanceof LivingEntity living) || !living.isAlive()
                || living.isSpectator() || !context.permits(living) || living.level() != context.level()) {
                SpellTrace.note(context, "CONVERGE skipped non-living impact. Use POSITION for a fixed point.");
                return WordOutcome.terminate(context);
            }
            target = living.getUUID();
        }
        Vec3 goal = context.spatialPoint();
        if (goal == null || !Double.isFinite(goal.lengthSqr())) return WordOutcome.terminate(context);
        int count = 0;
        for (UUID id : source.claimImpactPeers()) {
            if (context.level().getEntity(id) instanceof SpellManifestationEntity other
                && other != source && context.castId().equals(other.castId())
                && other.beginImpactGuidance(target, goal)) count++;
        }
        if (count > 0) SpellTrace.note(context, "CONVERGE redirected " + count
            + (fixed ? " to point " + goal : " to target " + target));
        // Never replay another bolt's IMPACT. Only the contacting bolt executes its own suffix.
        return WordOutcome.continueWith(context);
    }

    public static boolean join(ServerLevel level, SpellManifestationEntity form, int node, @Nullable Vec3 goal) {
        if (form.level() != level || form.isRemoved() || form.impactSpent()) return false;
        var pending = REQUESTS.computeIfAbsent(level, ignored -> new LinkedHashMap<>());
        if (pending.size() >= LEVEL_LIMIT && !pending.containsKey(form.getUUID())) return false;
        pending.put(form.getUUID(), new Request(new Group(form.castId(), node), goal));
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void endTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var pending = REQUESTS.remove(level);
        if (pending == null) return;
        Map<Group, List<SpellManifestationEntity>> groups = new LinkedHashMap<>();
        pending.forEach((id, request) -> {
            if (level.getEntity(id) instanceof SpellManifestationEntity form && !form.isRemoved()
                && !form.impactSpent() && request.group().cast().equals(form.castId())) {
                groups.computeIfAbsent(request.group(), ignored -> new ArrayList<>()).add(form);
            }
        });
        for (var group : groups.values()) {
            Convergence route = Convergence.plan(group.stream().map(form -> new Convergence.Member(
                form.position(), form.effectiveMotion().length(), pending.get(form.getUUID()).goal())).toList());
            var context = group.get(0).context(SpellPhase.MANIFESTATION);
            if (route == null) {
                SpellTrace.note(context, "CONVERGE needs at least two forms able to reach the destination");
                continue;
            }
            group.forEach(form -> form.beginConvergence(route));
            SpellTrace.note(context, "CONVERGE guiding " + group.size() + " forms for " + route.ticks() + " ticks");
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) REQUESTS.remove(level);
    }
}
