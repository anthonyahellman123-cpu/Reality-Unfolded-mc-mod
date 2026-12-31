package com.anthonyahellman.realityunfolded.network;

import com.anthonyahellman.realityunfolded.grimoire.GrimoireData;
import com.anthonyahellman.realityunfolded.grimoire.GrimoireSpellService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Read-only server check of the unsaved graph sent by the editor. */
public record CheckGrimoireGraphPacket(int slot, String graph) {
    public static void encode(CheckGrimoireGraphPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.slot);
        buffer.writeUtf(packet.graph, GrimoireData.MAX_GRAPH_LENGTH);
    }

    public static CheckGrimoireGraphPacket decode(FriendlyByteBuf buffer) {
        return new CheckGrimoireGraphPacket(buffer.readVarInt(), buffer.readUtf(GrimoireData.MAX_GRAPH_LENGTH));
    }

    public static void handle(CheckGrimoireGraphPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player != null) context.enqueueWork(() -> {
            if (!ModNetwork.isHoldingGrimoire(player)) {
                ModNetwork.feedback(player, "Hold the Grimoire to check a spell.", false, -1);
                return;
            }
            var result = GrimoireSpellService.checkGraph(GrimoireData.get(player), packet.slot, packet.graph);
            ModNetwork.feedback(player, result.message(), result.success(), result.manifestations());
        });
        context.setPacketHandled(true);
    }
}
