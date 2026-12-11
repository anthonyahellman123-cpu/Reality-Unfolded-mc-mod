package com.anthonyahellman.realityunfolded.mana;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Online regeneration only; no dimension bonus or offline credit is assumed. */
@Mod.EventBusSubscriber(modid = RealityUnfolded.MOD_ID)
public final class ManaEvents {
    private ManaEvents() {}

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player
            && player.isAlive() && player.tickCount % 10 == 0) {
            ManaData.get(player).regenerate(10);
        }
    }
}
