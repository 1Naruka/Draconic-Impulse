package com.draconicimpulse.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class S2CDragonRescueStatePacket {
    public final int dragonEntityId;
    public final byte mode;
    public final int rescuedPlayerId;
    public final float initialSeatOffsetY;

    public S2CDragonRescueStatePacket(int dragonEntityId, byte mode, int rescuedPlayerId, float initialSeatOffsetY) {
        this.dragonEntityId = dragonEntityId;
        this.mode = mode;
        this.rescuedPlayerId = rescuedPlayerId;
        this.initialSeatOffsetY = initialSeatOffsetY;
    }

    public static void encode(S2CDragonRescueStatePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.dragonEntityId);
        buf.writeByte(msg.mode);
        buf.writeVarInt(msg.rescuedPlayerId);
        buf.writeFloat(msg.initialSeatOffsetY);
    }

    public static S2CDragonRescueStatePacket decode(FriendlyByteBuf buf) {
        int dragonId = buf.readVarInt();
        byte mode = buf.readByte();
        int playerId = buf.readVarInt();
        float seatOffset = buf.readFloat();
        return new S2CDragonRescueStatePacket(dragonId, mode, playerId, seatOffset);
    }

    public static void handle(S2CDragonRescueStatePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> ClientPacketHandlers.handleDragonRescueState(msg)
        ));
        ctx.setPacketHandled(true);
    }
}
