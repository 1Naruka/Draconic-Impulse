package com.draconicimpulse.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class S2CDragonSacrificeStatePacket {
    public final int dragonEntityId;
    public final boolean sacrificing;
    public final int ticksElapsed;

    public S2CDragonSacrificeStatePacket(int dragonEntityId, boolean sacrificing, int ticksElapsed) {
        this.dragonEntityId = dragonEntityId;
        this.sacrificing = sacrificing;
        this.ticksElapsed = ticksElapsed;
    }

    public static void encode(S2CDragonSacrificeStatePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.dragonEntityId);
        buf.writeBoolean(msg.sacrificing);
        buf.writeVarInt(msg.ticksElapsed);
    }

    public static S2CDragonSacrificeStatePacket decode(FriendlyByteBuf buf) {
        int dragonId = buf.readVarInt();
        boolean sacrificing = buf.readBoolean();
        int ticks = buf.readVarInt();
        return new S2CDragonSacrificeStatePacket(dragonId, sacrificing, ticks);
    }

    public static void handle(S2CDragonSacrificeStatePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> ClientPacketHandlers.handleDragonSacrificeState(msg)
        ));
        ctx.setPacketHandled(true);
    }
}
