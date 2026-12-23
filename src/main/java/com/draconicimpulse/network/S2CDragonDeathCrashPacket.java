package com.draconicimpulse.network;

import com.draconicimpulse.compat.iaf.DragonKind;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class S2CDragonDeathCrashPacket {
    public final boolean isImpact;
    public final int dragonEntityId;
    public final boolean falling;
    public final double x;
    public final double y;
    public final double z;
    public final float dropHeight;
    public final int stage;
    public final boolean waterImpact;
    public final DragonKind kind;

    private S2CDragonDeathCrashPacket(
            boolean isImpact,
            int dragonEntityId,
            boolean falling,
            double x,
            double y,
            double z,
            float dropHeight,
            int stage,
            boolean waterImpact,
            DragonKind kind
    ) {
        this.isImpact = isImpact;
        this.dragonEntityId = dragonEntityId;
        this.falling = falling;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dropHeight = dropHeight;
        this.stage = stage;
        this.waterImpact = waterImpact;
        this.kind = kind;
    }

    public static S2CDragonDeathCrashPacket state(int dragonEntityId, boolean falling, double crashStartY, int stage) {
        return new S2CDragonDeathCrashPacket(false, dragonEntityId, falling, 0.0D, crashStartY, 0.0D, 0.0F, stage, false, DragonKind.FIRE);
    }

    public static S2CDragonDeathCrashPacket impact(
            int dragonEntityId,
            double x,
            double y,
            double z,
            float dropHeight,
            int stage,
            boolean waterImpact,
            DragonKind kind
    ) {
        return new S2CDragonDeathCrashPacket(true, dragonEntityId, false, x, y, z, dropHeight, stage, waterImpact, kind);
    }

    public static void encode(S2CDragonDeathCrashPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.isImpact);
        buf.writeVarInt(msg.dragonEntityId);
        buf.writeByte(msg.stage);
        if (!msg.isImpact) {
            buf.writeBoolean(msg.falling);
            buf.writeDouble(msg.y);
        } else {
            buf.writeDouble(msg.x);
            buf.writeDouble(msg.y);
            buf.writeDouble(msg.z);
            buf.writeFloat(msg.dropHeight);
            buf.writeBoolean(msg.waterImpact);
            buf.writeEnum(msg.kind);
        }
    }

    public static S2CDragonDeathCrashPacket decode(FriendlyByteBuf buf) {
        boolean isImpact = buf.readBoolean();
        int entityId = buf.readVarInt();
        int stage = buf.readByte();
        if (!isImpact) {
            boolean falling = buf.readBoolean();
            double startY = buf.readDouble();
            return state(entityId, falling, startY, stage);
        }
        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        float dropHeight = buf.readFloat();
        boolean waterImpact = buf.readBoolean();
        DragonKind kind = buf.readEnum(DragonKind.class);
        return impact(entityId, x, y, z, dropHeight, stage, waterImpact, kind);
    }

    public static void handle(S2CDragonDeathCrashPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> ClientPacketHandlers.handleDragonDeathCrash(msg)
        ));
        ctx.setPacketHandled(true);
    }
}
