package com.anthonyahellman.realityunfolded.spell.runtime;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import com.anthonyahellman.realityunfolded.entity.SpellManifestationEntity;
import com.anthonyahellman.realityunfolded.mana.ManaData;
import com.anthonyahellman.realityunfolded.mana.SpellManaCost;
import com.anthonyahellman.realityunfolded.network.ModNetwork;
import com.anthonyahellman.realityunfolded.spell.SpellValidationException;
import net.minecraft.network.chat.Component;
import com.anthonyahellman.realityunfolded.spell.SpellExecutionContext;
import com.anthonyahellman.realityunfolded.spell.SpellExecutor;
import com.anthonyahellman.realityunfolded.spell.SpellProgram;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Bounded server-owned continuation scheduler for DELAY. */
@Mod.EventBusSubscriber(modid = RealityUnfolded.MOD_ID)
public final class DelayedSpellRuntime {
    public static final int MAX_DELAY_TICKS = 200;
    public static final int MAX_LEVEL_CONTINUATIONS = 256;
    public static final int MAX_CAST_CONTINUATIONS = 32;
    private static final int MAX_RESUMES_PER_LEVEL_TICK = 32;
    private static final Map<ServerLevel, List<Continuation>> CONTINUATIONS = new WeakHashMap<>();

    private DelayedSpellRuntime() {}

    public static synchronized boolean schedule(SpellProgram program, List<Integer> nodes,
                                                SpellExecutionContext context, int delayTicks) {
        SpellManifestationEntity manifestation = context.manifestation();
        if (manifestation != null && (manifestation.isRemoved()
            || context.level().getEntity(manifestation.getUUID()) != manifestation)) return false;
        List<Continuation> levelContinuations = CONTINUATIONS.getOrDefault(context.level(), List.of());
        long castCount = levelContinuations.stream()
            .filter(continuation -> continuation.context.castId().equals(context.castId())).count();
        if (levelContinuations.size() >= MAX_LEVEL_CONTINUATIONS || castCount >= MAX_CAST_CONTINUATIONS) {
            RealityUnfolded.LOGGER.warn("[RU SPELL] DELAY_REJECTED cast={} levelCount={} castCount={}",
                context.castId(), levelContinuations.size(), castCount);
            return false;
        }
        if (program.segmentedPayment()) {
            ServerPlayer payer = context.caster();
            if (payer == null) return false;
            double inheritedPower = context.manifestation() == null ? context.basePower()
                : Math.max(context.basePower(), context.manifestation().spellPower());
            int payment;
            try {
                payment = SpellManaCost.quoteContinuation(program, nodes, inheritedPower);
            } catch (SpellValidationException invalid) {
                RealityUnfolded.LOGGER.warn("[RU SPELL] Continuation refused: {}", invalid.getMessage());
                return false;
            }
            if (payment > 0) {
                if (!ManaData.get(payer).consume(payment)) {
                    payer.displayClientMessage(Component.literal("[RU] Insufficient mana to preserve next spell segment"), true);
                    return false;
                }
                ModNetwork.syncMana(payer);
            }
        }
        int safeDelay = Math.max(1, Math.min(MAX_DELAY_TICKS, delayTicks));
        CONTINUATIONS.computeIfAbsent(context.level(), ignored -> new ArrayList<>())
            .add(new Continuation(context.level().getGameTime() + safeDelay,
                program, List.copyOf(nodes), context.delayed()));
        if (manifestation != null) manifestation.suspendForDelay();
        RealityUnfolded.LOGGER.info("[RU SPELL] CONTINUATION_SUSPENDED cast={} branch={} ticks={} nodes={}",
            context.castId(), context.branchId(), safeDelay, nodes);
        return true;
    }

    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.level.isClientSide()
            || !(event.level instanceof ServerLevel level)) return;
        resumeDue(level);
    }

    static synchronized void resumeDue(ServerLevel level) {
        List<Continuation> continuations = CONTINUATIONS.get(level);
        if (continuations == null) return;
        long now = level.getGameTime();
        try {
            resumeBatch(continuations, continuation -> continuation.dueTick <= now,
                DelayedSpellRuntime::resume);
        } finally {
            if (continuations.isEmpty()) CONTINUATIONS.remove(level, continuations);
        }
    }

    static <T> void resumeBatch(List<T> pending, Predicate<T> isDue, Consumer<T> resume) {
        List<T> ready = pending.stream().filter(isDue).limit(MAX_RESUMES_PER_LEVEL_TICK).toList();
        for (T continuation : ready) {
            // Earlier callbacks may cancel later work in this same batch.
            if (pending.remove(continuation)) resume.accept(continuation);
        }
    }

    private static void resume(Continuation continuation) {
        SpellExecutionContext context = continuation.context;
        SpellManifestationEntity manifestation = context.manifestation();
        if (context.caster() == null || (manifestation != null && (manifestation.isRemoved()
            || context.level().getEntity(manifestation.getUUID()) != manifestation))) {
            discardSuspended(continuation);
            RealityUnfolded.LOGGER.info("[RU SPELL] CONTINUATION_DROPPED cast={} branch={} reason=owner_or_manifestation_gone",
                context.castId(), context.branchId());
            return;
        }
        RealityUnfolded.LOGGER.info("[RU SPELL] CONTINUATION_RESUMED cast={} branch={} nodes={}",
            context.castId(), context.branchId(), continuation.nodes);
        if (manifestation != null && CONTINUATIONS.getOrDefault(context.level(), List.of()).stream()
            .noneMatch(pending -> pending.context.manifestation() == manifestation)) {
            manifestation.resumeFromDelay();
        }
        // A previously captured target can die, unload or change dimensions.
        if (context.entityTarget() != null && (!context.entityTarget().isAlive()
            || context.level().getEntity(context.entityTarget().getUUID()) != context.entityTarget())) {
            context = context.withEntityTarget(null);
        }
        SpellExecutor.execute(continuation.program, continuation.nodes, context);
        if (manifestation != null) manifestation.discardAfterImpactIfReady();
    }

    static synchronized int continuationCount(ServerLevel level, UUID castId) {
        return (int) CONTINUATIONS.getOrDefault(level, List.of()).stream()
            .filter(value -> value.context.castId().equals(castId)).count();
    }

    public static synchronized int cancelCaster(ServerLevel level, UUID casterId) {
        List<Continuation> continuations = CONTINUATIONS.get(level);
        if (continuations == null) return 0;
        List<Continuation> cancelled = continuations.stream()
            .filter(value -> casterId.equals(value.context.casterId())).toList();
        continuations.removeAll(cancelled);
        if (continuations.isEmpty()) CONTINUATIONS.remove(level);
        cancelled.forEach(DelayedSpellRuntime::discardSuspended);
        int removed = cancelled.size();
        if (removed > 0) RealityUnfolded.LOGGER.info(
            "[RU SPELL] CONTINUATIONS_CANCELLED caster={} count={}", casterId, removed);
        return removed;
    }

    public static synchronized void cancelManifestation(ServerLevel level, SpellManifestationEntity manifestation) {
        List<Continuation> continuations = CONTINUATIONS.get(level);
        if (continuations == null) return;
        continuations.removeIf(value -> value.context.manifestation() == manifestation);
        if (continuations.isEmpty()) CONTINUATIONS.remove(level);
    }

    private static void discardSuspended(Continuation continuation) {
        SpellManifestationEntity entity = continuation.context.manifestation();
        if (entity != null && !entity.isRemoved()) entity.discard();
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            for (ServerLevel level : player.getServer().getAllLevels()) cancelCaster(level, player.getUUID());
        }
    }

    @SubscribeEvent
    public static void died(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            for (ServerLevel level : player.getServer().getAllLevels()) cancelCaster(level, player.getUUID());
        }
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ServerLevel former = player.getServer().getLevel(event.getFrom());
            if (former != null) cancelCaster(former, player.getUUID());
        }
    }

    @SubscribeEvent
    public static synchronized void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) clearLevel(level);
    }

    @SubscribeEvent
    public static synchronized void stopping(ServerStoppingEvent event) {
        for (ServerLevel level : event.getServer().getAllLevels()) clearLevel(level);
    }

    private static void clearLevel(ServerLevel level) {
        List<Continuation> removed = CONTINUATIONS.remove(level);
        if (removed != null) removed.clear();
    }

    private record Continuation(long dueTick, SpellProgram program, List<Integer> nodes,
                                SpellExecutionContext context) {}
}
