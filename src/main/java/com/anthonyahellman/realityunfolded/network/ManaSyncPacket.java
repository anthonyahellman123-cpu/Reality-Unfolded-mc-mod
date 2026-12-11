package com.anthonyahellman.realityunfolded.network;

import com.anthonyahellman.realityunfolded.client.ClientManaState;
import com.anthonyahellman.realityunfolded.mana.ManaSnapshot;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

/** PLAY_TO_CLIENT only. The client cannot set or request an authoritative balance. */
public record ManaSyncPacket(ManaSnapshot snapshot) {
    public static void encode(ManaSyncPacket packet, FriendlyByteBuf buffer) {
        buffer.writeDouble(packet.snapshot.current());
        buffer.writeDouble(packet.snapshot.maximum());
        buffer.writeDouble(packet.snapshot.regenPerSecond());
    }

    public static ManaSyncPacket decode(FriendlyByteBuf buffer) {
        return new ManaSyncPacket(new ManaSnapshot(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()));
    }

    public static void handle(ManaSyncPacket packet, Supplier<NetworkEvent.Context> supplier) {
        supplier.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
            () -> () -> ClientManaState.accept(packet.snapshot())));
        supplier.get().setPacketHandled(true);
    }
}
