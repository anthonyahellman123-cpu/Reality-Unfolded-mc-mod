package com.anthonyahellman.realityunfolded.network;

import com.anthonyahellman.realityunfolded.grimoire.GrimoireData;
import com.anthonyahellman.realityunfolded.grimoire.GrimoireSpellService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record SaveGrimoireSlotPacket(int slot, String name, String graph, boolean select, String expectedRevision) {
    public static void encode(SaveGrimoireSlotPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.slot);
        buffer.writeUtf(packet.name, GrimoireData.MAX_NAME_LENGTH);
        buffer.writeUtf(packet.graph, GrimoireData.MAX_GRAPH_LENGTH);
        buffer.writeBoolean(packet.select);
        buffer.writeUtf(packet.expectedRevision, 64);
    }

    public static SaveGrimoireSlotPacket decode(FriendlyByteBuf buffer) {
        return new SaveGrimoireSlotPacket(buffer.readVarInt(),
            buffer.readUtf(GrimoireData.MAX_NAME_LENGTH),
            buffer.readUtf(GrimoireData.MAX_GRAPH_LENGTH), buffer.readBoolean(), buffer.readUtf(64));
    }

    public static void handle(SaveGrimoireSlotPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        ServerPlayer player = contextSupplier.get().getSender();
        if (player != null) contextSupplier.get().enqueueWork(() -> save(player, packet));
        contextSupplier.get().setPacketHandled(true);
    }

    private static void save(ServerPlayer player, SaveGrimoireSlotPacket packet) {
        if (!ModNetwork.isHoldingGrimoire(player)) {
            ModNetwork.feedback(player, "INVALID: Hold the Grimoire while editing.", false, -1);
            return;
        }
        GrimoireSpellService.Result result = GrimoireSpellService.saveGraphIfRevision(
            GrimoireData.get(player), packet.slot, packet.expectedRevision, packet.name, packet.graph, packet.select);
        // Always return the authoritative library, including on a revision conflict.
        ModNetwork.updateGrimoire(player, result.message(), result.success(), result.manifestations());
    }
}
