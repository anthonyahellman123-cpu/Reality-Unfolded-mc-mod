package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import com.anthonyahellman.realityunfolded.entity.VoidTrail;
import com.anthonyahellman.realityunfolded.entity.SpellManifestationEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import com.anthonyahellman.realityunfolded.network.SpellVisualPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Bounded cosmetic queue, confined to the client thread and the current level instance. */
@Mod.EventBusSubscriber(modid = RealityUnfolded.MOD_ID, value = Dist.CLIENT)
public final class VoidEffects {
    private static final int MAX_EVENTS = 64;
    private static final int MAX_DUST_PER_TICK = 320;
    private static final List<Pulse> ACTIVE = new ArrayList<>();
    private static final Map<SpellManifestationEntity, Map<SpellManifestationEntity, Long>> LINKS = new HashMap<>();
    private static ClientLevel world;
    private static int remaining;

    private VoidEffects() {}

    public static void accept(SpellVisualPacket event) {
        ClientLevel level = Minecraft.getInstance().level;
        bind(level);
        if (level == null || !level.dimension().location().equals(event.dimension())) return;
        if (event.kind() == SpellVisualPacket.Kind.LINK
            && level.getEntity(event.fromId()) instanceof SpellManifestationEntity from
            && level.getEntity(event.toId()) instanceof SpellManifestationEntity to) {
            // A heartbeat refreshes the association. The renderer interpolates both ends each frame.
            // A missing endpoint falls back to the bounded server-sampled dust line.
            if (LINKS.size() < 128 || LINKS.containsKey(from)) {
                var ends = LINKS.computeIfAbsent(from, ignored -> new HashMap<>());
                if (ends.size() < 16 || ends.containsKey(to)) ends.put(to, level.getGameTime() + 7);
            }
            return;
        }
        if (ACTIVE.size() < MAX_EVENTS) ACTIVE.add(new Pulse(event));
    }

    static Set<SpellManifestationEntity> linksFrom(SpellManifestationEntity from) {
        var ends = LINKS.get(from);
        return ends == null ? Set.of() : ends.keySet();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getInstance();
        bind(client.level);
        if (world == null || client.isPaused()) return;
        long now = world.getGameTime();
        LINKS.entrySet().removeIf(entry -> {
            entry.getValue().entrySet().removeIf(end -> end.getKey().isRemoved() || end.getValue() <= now);
            return entry.getKey().isRemoved() || entry.getValue().isEmpty();
        });
        remaining = MAX_DUST_PER_TICK;
        for (Iterator<Pulse> iterator = ACTIVE.iterator(); iterator.hasNext();) {
            Pulse pulse = iterator.next();
            if (remaining > 0) VoidParticlePaths.sample(pulse.event, pulse.age, VoidEffects::spawn);
            if (++pulse.age >= VoidParticlePaths.PULSE_TICKS || pulse.event.kind() == SpellVisualPacket.Kind.LINK) {
                iterator.remove();
            }
        }
    }

    private static void bind(ClientLevel next) {
        if (next == world) return;
        ACTIVE.clear();
        LINKS.clear();
        world = next;
    }

    private static void spawn(Vec3 point, boolean silver) {
        if (remaining <= 0) return;
        remaining--;
        world.addParticle(silver ? VoidTrail.SILVER : VoidTrail.INDIGO, point.x, point.y, point.z, 0, 0, 0);
    }

    private static final class Pulse {
        final SpellVisualPacket event;
        int age;
        Pulse(SpellVisualPacket event) { this.event = event; }
    }
}
