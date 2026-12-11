package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import com.anthonyahellman.realityunfolded.item.ModItems;
import com.anthonyahellman.realityunfolded.mana.ManaSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.Locale;

@Mod.EventBusSubscriber(modid = RealityUnfolded.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ManaHud {
    private ManaHud() {}

    @SubscribeEvent
    public static void register(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("mana", (gui, graphics, partialTick, width, height) -> {
            Minecraft minecraft = Minecraft.getInstance();
            LocalPlayer player = minecraft.player;
            ManaSnapshot mana = ClientManaState.snapshot();
            if (minecraft.options.hideGui || player == null || player.isSpectator() || mana == null) return;
            if (mana.current() >= mana.maximum() && !magicItem(player.getMainHandItem())
                && !magicItem(player.getOffhandItem())) return;
            int x = 9, y = 9, barWidth = 112;
            graphics.fill(x - 3, y - 3, x + barWidth + 3, y + 21, 0xB0100C1C);
            graphics.drawString(minecraft.font, String.format(Locale.ROOT, "Mana %.1f / %.0f",
                mana.current(), mana.maximum()), x, y, 0xFFE4D9FA, false);
            graphics.fill(x, y + 11, x + barWidth, y + 17, 0xFF322344);
            graphics.fill(x, y + 11, x + (int) Math.round(barWidth * mana.fraction()), y + 17, 0xFF9860ED);
        });
    }

    private static boolean magicItem(ItemStack stack) {
        return stack.is(ModItems.GRIMOIRE.get()) || stack.is(ModItems.VOID_CASTER_GAUNTLET.get());
    }

    @Mod.EventBusSubscriber(modid = RealityUnfolded.MOD_ID, value = Dist.CLIENT)
    public static final class Lifecycle {
        @SubscribeEvent
        public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientManaState.clear();
        }
    }
}
