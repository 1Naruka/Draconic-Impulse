package com.draconicimpulse.network;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonMomentumAccess;
import com.draconicimpulse.entity.DragonSeats;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class C2SAerialSprintPacket {
    private final int dragonEntityId;
    private final boolean active;

    public C2SAerialSprintPacket(int dragonEntityId, boolean active) {
        this.dragonEntityId = dragonEntityId;
        this.active = active;
    }

    public static void encode(C2SAerialSprintPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.dragonEntityId);
        buf.writeBoolean(msg.active);
    }

    public static C2SAerialSprintPacket decode(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        boolean active = buf.readBoolean();
        return new C2SAerialSprintPacket(id, active);
    }

    public static void handle(C2SAerialSprintPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) {
                return;
            }
            Entity entity = player.level().getEntity(msg.dragonEntityId);
            if (!(IafCompat.asDragonObj(entity) instanceof TamableAnimal dragon)) {
                return;
            }
            if (player.getVehicle() != dragon || !DragonSeats.isControllingPilot(dragon, player)) {
                return;
            }
            if (dragon instanceof DragonMomentumAccess momentum) {
                boolean airborne = (IafCompat.dragon(dragon).iaf$isFlying() || IafCompat.dragon(dragon).iaf$isHovering())
                        && !dragon.onGround()
                        && !dragon.isInWater()
                        && !dragon.isInLava()
                        && !IafCompat.dragon(dragon).iaf$isModelDead();
                momentum.draconicimpulse$setAerialSprinting(msg.active && airborne);
            }
        });
        ctx.setPacketHandled(true);
    }
}
