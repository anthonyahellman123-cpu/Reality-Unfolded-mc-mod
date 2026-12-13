package com.anthonyahellman.realityunfolded.network;

import com.anthonyahellman.realityunfolded.client.VoidEffects;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A server-confirmed visual event. An area uses a radius, a line uses its other endpoint. */
public record SpellVisualPacket(ResourceLocation dimension, Kind kind, Vec3 from, Vec3 to, float radius,
                                int fromId, int toId) {
    public SpellVisualPacket(ResourceLocation dimension, Kind kind, Vec3 from, Vec3 to, float radius) {
        this(dimension, kind, from, to, radius, -1, -1);
    }

    public enum Kind { LINK, OUTWARD, INWARD, DIRECTED, CHAIN;

        boolean hasEndpoint() {
            return this == LINK || this == DIRECTED || this == CHAIN;
        }
    }

    public boolean near(Vec3 viewer, double distance) {
        Vec3 segment = to.subtract(from);
        double lengthSquared = segment.lengthSqr();
        double t = lengthSquared < 1.0e-8 ? 0 :
            Math.max(0, Math.min(1, viewer.subtract(from).dot(segment) / lengthSquared));
        return viewer.distanceToSqr(from.add(segment.scale(t))) <= distance * distance;
    }

    public static void encode(SpellVisualPacket packet, FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(packet.dimension);
        buffer.writeEnum(packet.kind);
        buffer.writeDouble(packet.from.x);
        buffer.writeDouble(packet.from.y);
        buffer.writeDouble(packet.from.z);
        if (packet.kind.hasEndpoint()) {
            buffer.writeDouble(packet.to.x);
            buffer.writeDouble(packet.to.y);
            buffer.writeDouble(packet.to.z);
            if (packet.kind == Kind.LINK) {
                buffer.writeVarInt(packet.fromId);
                buffer.writeVarInt(packet.toId);
            }
        } else {
            buffer.writeFloat(packet.radius);
        }
    }

    public static SpellVisualPacket decode(FriendlyByteBuf buffer) {
        ResourceLocation dimension = buffer.readResourceLocation();
        Kind kind = buffer.readEnum(Kind.class);
        Vec3 from = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
        if (kind.hasEndpoint()) {
            Vec3 to = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
            if (kind == Kind.LINK) {
                return new SpellVisualPacket(dimension, kind, from, to, 0, buffer.readVarInt(), buffer.readVarInt());
            }
            return new SpellVisualPacket(dimension, kind, from, to, 0);
        }
        return new SpellVisualPacket(dimension, kind, from, from, buffer.readFloat());
    }

    public static void handle(SpellVisualPacket packet, Supplier<NetworkEvent.Context> supplier) {
        supplier.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
            () -> () -> VoidEffects.accept(packet)));
        supplier.get().setPacketHandled(true);
    }
}
