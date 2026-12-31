package com.anthonyahellman.realityunfolded.item;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** One expandable home for Reality Unfolded items, independent of vanilla creative categories. */
public final class ModCreativeTabs {
    // Vanilla model override, used only on the tab's icon stack. No dummy item or new item ID.
    public static final int VOID_SIGIL_MODEL_DATA = 87401;
    private static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RealityUnfolded.MOD_ID);

    public static final RegistryObject<CreativeModeTab> REALITY_UNFOLDED = TABS.register("reality_unfolded",
        () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.reality_unfolded"))
            .icon(ModCreativeTabs::voidIcon)
            .displayItems((parameters, output) -> {
                output.accept(ModItems.GRIMOIRE.get());
                output.accept(ModItems.VOID_CASTER_GAUNTLET.get());
            })
            .build());

    private ModCreativeTabs() {}

    private static ItemStack voidIcon() {
        ItemStack icon = new ItemStack(ModItems.GRIMOIRE.get());
        icon.getOrCreateTag().putInt("CustomModelData", VOID_SIGIL_MODEL_DATA);
        return icon;
    }

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }
}
