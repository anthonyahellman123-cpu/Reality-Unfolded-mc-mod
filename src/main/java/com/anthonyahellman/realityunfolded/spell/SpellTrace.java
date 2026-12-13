package com.anthonyahellman.realityunfolded.spell;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One rolling, non-persistent cast per player. Never retain an entity or level in a trace. */
@Mod.EventBusSubscriber(modid = RealityUnfolded.MOD_ID)
public final class SpellTrace {
    static final int MAX_LINES = 16;
    private static final Map<UUID, Trace> LATEST = new HashMap<>();

    private record Trace(UUID cast, ArrayDeque<String> lines) {}

    private SpellTrace() {}

    static synchronized void begin(SpellExecutionContext context) {
        LATEST.put(context.casterId(), new Trace(context.castId(), new ArrayDeque<>()));
    }

    public static synchronized void note(SpellExecutionContext context, String text) {
        Trace trace = LATEST.get(context.casterId());
        if (trace == null || !trace.cast.equals(context.castId())) return;
        if (trace.lines.size() == MAX_LINES) trace.lines.removeFirst();
        String branch = context.branchId().toString().substring(0, 5);
        trace.lines.addLast("[" + branch + "] " + text);
    }

    public static synchronized List<String> latest(UUID player) {
        Trace trace = LATEST.get(player);
        return trace == null ? List.of() : List.copyOf(trace.lines);
    }

    @SubscribeEvent
    public static synchronized void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!event.getEntity().level().isClientSide()) LATEST.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static synchronized void stopping(ServerStoppingEvent event) {
        LATEST.clear();
    }
}
