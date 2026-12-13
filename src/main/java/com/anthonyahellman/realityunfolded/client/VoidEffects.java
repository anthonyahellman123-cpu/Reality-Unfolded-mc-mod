package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import com.anthonyahellman.realityunfolded.entity.VoidTrail;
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
    private static ClientLevel world;
    private static int remaining;

    private VoidEffects() {}

    public static void accept(SpellVisualPacket event) {
        ClientLevel level = Minecraft.getInstance().level;
        bind(level);
        if (level == null || !level.dimension().location().equals(event.dimension()) || ACTIVE.size() >= MAX_EVENTS) return;
        ACTIVE.add(new Pulse(event));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getInstance();
        bind(client.level);
        if (world == null || client.isPaused()) return;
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
