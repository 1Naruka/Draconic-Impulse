package com.draconicimpulse.network;

import com.draconicimpulse.client.SpellAreaRenderer;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

public record S2CSpellAreaPacket(ResourceLocation dimension, int element, Shape shape, Vec3 start, Vec3 end,
                                 double radius, double innerRadius, long tick, List<Vec3> targets) {
    public enum Shape {
        IMPACT, BAND, SEGMENT, BOX
    }

    public static void send(ServerLevel level, int element, Shape shape, Vec3 start, Vec3 end,
                            double radius, double innerRadius, List<Vec3> targets) {
        Vec3 middle = start.lerp(end, 0.5D);
        double range = 128.0D + radius + start.distanceTo(end) * 0.5D;
        ModNetworking.CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        middle.x, middle.y, middle.z, range, level.dimension())),
                new S2CSpellAreaPacket(level.dimension().location(), element, shape, start, end,
                        radius, innerRadius, level.getGameTime(), targets));
    }

    private static void writePoint(FriendlyByteBuf buf, Vec3 point) {
        buf.writeDouble(point.x);
        buf.writeDouble(point.y);
        buf.writeDouble(point.z);
    }

    private static Vec3 readPoint(FriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public static void encode(S2CSpellAreaPacket msg, FriendlyByteBuf buf) {
        buf.writeResourceLocation(msg.dimension);
        buf.writeByte(msg.element);
        buf.writeEnum(msg.shape);
        writePoint(buf, msg.start);
        if (msg.shape == Shape.SEGMENT) {
            writePoint(buf, msg.end);
        }
        buf.writeDouble(msg.radius);
        if (msg.shape == Shape.BAND) {
            buf.writeDouble(msg.innerRadius);
        }
        buf.writeVarLong(msg.tick);
        buf.writeCollection(msg.targets, S2CSpellAreaPacket::writePoint);
    }

    public static S2CSpellAreaPacket decode(FriendlyByteBuf buf) {
        ResourceLocation dimension = buf.readResourceLocation();
        int element = buf.readUnsignedByte();
        Shape shape = buf.readEnum(Shape.class);
        Vec3 start = readPoint(buf);
        Vec3 end = shape == Shape.SEGMENT ? readPoint(buf) : start;
        double radius = buf.readDouble();
        double inner = shape == Shape.BAND ? buf.readDouble() : 0.0D;
        return new S2CSpellAreaPacket(dimension, element, shape, start, end, radius, inner,
                buf.readVarLong(), buf.readList(S2CSpellAreaPacket::readPoint));
    }

    public static void handle(S2CSpellAreaPacket msg, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SpellAreaRenderer.add(msg)));
        ctx.setPacketHandled(true);
    }
}
