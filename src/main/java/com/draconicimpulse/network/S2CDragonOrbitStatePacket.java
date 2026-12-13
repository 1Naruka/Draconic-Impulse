package com.draconicimpulse.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class S2CDragonOrbitStatePacket {
    public final int dragonEntityId;
    public final boolean active;
    public final double centerX;
    public final double centerZ;
    public final double altitude;
    public final double radius;
    public final double angleRad;
    public final int direction;

    public S2CDragonOrbitStatePacket(
            int dragonEntityId,
            boolean active,
            double centerX,
            double centerZ,
            double altitude,
            double radius,
            double angleRad,
            int direction
    ) {
        this.dragonEntityId = dragonEntityId;
        this.active = active;
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.altitude = altitude;
        this.radius = radius;
        this.angleRad = angleRad;
        this.direction = direction;
    }

    public static void encode(S2CDragonOrbitStatePacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.dragonEntityId);
        buf.writeBoolean(msg.active);
        if (msg.active) {
            buf.writeDouble(msg.centerX);
            buf.writeDouble(msg.centerZ);
            buf.writeDouble(msg.altitude);
            buf.writeDouble(msg.radius);
            buf.writeDouble(msg.angleRad);
            buf.writeByte(msg.direction);
        }
    }

    public static S2CDragonOrbitStatePacket decode(FriendlyByteBuf buf) {
        int entityId = buf.readInt();
        boolean active = buf.readBoolean();
        if (active) {
            double cx = buf.readDouble();
            double cz = buf.readDouble();
            double alt = buf.readDouble();
            double rad = buf.readDouble();
            double ang = buf.readDouble();
            int dir = buf.readByte();
            return new S2CDragonOrbitStatePacket(entityId, true, cx, cz, alt, rad, ang, dir);
        }
        return new S2CDragonOrbitStatePacket(entityId, false, 0.0D, 0.0D, 0.0D, 20.0D, 0.0D, 1);
    }

    public static void handle(S2CDragonOrbitStatePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> ClientPacketHandlers.handleDragonOrbitState(msg)
        ));
        ctx.setPacketHandled(true);
    }
}
