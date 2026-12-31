package com.anthonyahellman.realityunfolded.network;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import com.anthonyahellman.realityunfolded.grimoire.GrimoireData;
import com.anthonyahellman.realityunfolded.grimoire.GrimoireSpellService;
import com.anthonyahellman.realityunfolded.item.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String PROTOCOL = "12";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(RealityUnfolded.MOD_ID, "main"),
        () -> PROTOCOL,
        PROTOCOL::equals,
        PROTOCOL::equals
    );
    private static int packetId;

    private ModNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(GrimoireStatePacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(GrimoireStatePacket::encode)
            .decoder(GrimoireStatePacket::decode)
            .consumerMainThread(GrimoireStatePacket::handle)
            .add();
        CHANNEL.messageBuilder(SaveGrimoireSlotPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
            .encoder(SaveGrimoireSlotPacket::encode)
            .decoder(SaveGrimoireSlotPacket::decode)
            .consumerMainThread(SaveGrimoireSlotPacket::handle)
            .add();
        CHANNEL.messageBuilder(GrimoireFeedbackPacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(GrimoireFeedbackPacket::encode)
            .decoder(GrimoireFeedbackPacket::decode)
            .consumerMainThread(GrimoireFeedbackPacket::handle)
            .add();
        CHANNEL.messageBuilder(GrimoireActionPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
            .encoder(GrimoireActionPacket::encode)
            .decoder(GrimoireActionPacket::decode)
            .consumerMainThread(GrimoireActionPacket::handle)
            .add();
        CHANNEL.messageBuilder(ManaSyncPacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(ManaSyncPacket::encode)
            .decoder(ManaSyncPacket::decode)
            .consumerMainThread(ManaSyncPacket::handle)
            .add();
        CHANNEL.messageBuilder(SpellVisualPacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(SpellVisualPacket::encode)
            .decoder(SpellVisualPacket::decode)
            .consumerMainThread(SpellVisualPacket::handle)
            .add();
        CHANNEL.messageBuilder(CheckGrimoireGraphPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
            .encoder(CheckGrimoireGraphPacket::encode)
            .decoder(CheckGrimoireGraphPacket::decode)
            .consumerMainThread(CheckGrimoireGraphPacket::handle)
            .add();
    }

    public static void visual(ServerLevel level, SpellVisualPacket.Kind kind, Vec3 from, Vec3 to, float radius) {
        visual(level, new SpellVisualPacket(level.dimension().location(), kind, from, to, radius));
    }

    public static void visual(ServerLevel level, SpellVisualPacket packet) {
        for (ServerPlayer viewer : level.players()) {
            if (packet.near(viewer.position(), 48)) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), packet);
            }
        }
    }

    public static void syncMana(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
            new ManaSyncPacket(com.anthonyahellman.realityunfolded.mana.ManaData.get(player).snapshot()));
    }

    public static void openGrimoire(ServerPlayer player, String message, boolean valid) {
        GrimoireData.Snapshot snapshot = GrimoireData.get(player).snapshot();
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
            GrimoireStatePacket.from(snapshot, message, valid, -1, true));
    }

    public static void updateGrimoire(ServerPlayer player, String message, boolean valid,
                                      int manifestations) {
        GrimoireData.Snapshot snapshot = GrimoireData.get(player).snapshot();
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
            GrimoireStatePacket.from(snapshot, message, valid, manifestations, false));
    }

    public static void saveGraph(int slot, String name, String graph, boolean select, String expectedRevision) {
        CHANNEL.sendToServer(new SaveGrimoireSlotPacket(slot, name, graph, select, expectedRevision));
    }

    public static void checkGraph(int slot, String graph) {
        CHANNEL.sendToServer(new CheckGrimoireGraphPacket(slot, graph));
    }

    public static void validateDraft(String source) {
        CHANNEL.sendToServer(new GrimoireActionPacket(
            GrimoireActionPacket.Action.VALIDATE_DRAFT, 0, source));
    }

    public static void selectSavedSlot(int slot) {
        CHANNEL.sendToServer(new GrimoireActionPacket(
            GrimoireActionPacket.Action.SELECT_SAVED, slot, ""));
    }

    public static void feedback(ServerPlayer player, String message, boolean valid, int manifestations) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
            new GrimoireFeedbackPacket(message, valid, manifestations));
    }

    public static boolean isHoldingGrimoire(ServerPlayer player) {
        return player.getMainHandItem().is(ModItems.GRIMOIRE.get())
            || player.getOffhandItem().is(ModItems.GRIMOIRE.get());
    }
}

