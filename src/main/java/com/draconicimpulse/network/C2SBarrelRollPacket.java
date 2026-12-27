package com.draconicimpulse.network;

import com.draconicimpulse.entity.DragonRollAccess;
import com.draconicimpulse.entity.DragonSeats;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record C2SBarrelRollPacket(int dragonId, int direction) {
    public static void encode(C2SBarrelRollPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.dragonId);
        buf.writeBoolean(msg.direction < 0);
    }

    public static C2SBarrelRollPacket decode(FriendlyByteBuf buf) {
        return new C2SBarrelRollPacket(buf.readVarInt(), buf.readBoolean() ? -1 : 1);
    }

    public static void handle(C2SBarrelRollPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null && player.getVehicle() instanceof TamableAnimal dragon
                    && dragon.getId() == msg.dragonId && dragon instanceof DragonRollAccess roll
                    && DragonSeats.isControllingPilot(dragon, player)) {
                roll.draconicimpulse$tryStartBarrelRoll(msg.direction);
            }
        });
        ctx.setPacketHandled(true);
    }
}
