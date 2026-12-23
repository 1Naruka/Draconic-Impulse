package com.draconicimpulse.network;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.IronsCompat;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class CancelDragonCastPacket {
    public CancelDragonCastPacket() {
    }

    public static void encode(CancelDragonCastPacket msg, FriendlyByteBuf buf) {
    }

    public static CancelDragonCastPacket decode(FriendlyByteBuf buf) {
        return new CancelDragonCastPacket();
    }

    public static void handle(CancelDragonCastPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender == null) {
                return;
            }
            if (IafCompat.asDragonObj(sender.getVehicle()) instanceof TamableAnimal dragon
                    && dragon.getControllingPassenger() == sender) {
                IafCompat.dragon(dragon).iaf$setBreathingFire(false);
                IafCompat.dragon(dragon).iaf$setFireStopTicks(0);
            }
            IronsCompat.cancelPlayerCast(sender);
        });
        ctx.setPacketHandled(true);
    }
}
