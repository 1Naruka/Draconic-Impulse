package com.draconicimpulse.network;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonRemount;
import com.draconicimpulse.entity.DragonSacrificeAccess;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class C2SRemountDragonPacket {
    private final int dragonEntityId;
    private final boolean fromPlatformLookDown;

    public C2SRemountDragonPacket(int dragonEntityId, boolean fromPlatformLookDown) {
        this.dragonEntityId = dragonEntityId;
        this.fromPlatformLookDown = fromPlatformLookDown;
    }

    public static void encode(C2SRemountDragonPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.dragonEntityId);
        buf.writeBoolean(msg.fromPlatformLookDown);
    }

    public static C2SRemountDragonPacket decode(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        boolean fromPlatform = buf.readBoolean();
        return new C2SRemountDragonPacket(id, fromPlatform);
    }

    public static void handle(C2SRemountDragonPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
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
            if (DragonSacrificeAccess.isSacrificing(dragon)) {
                return;
            }
            if (!DragonRemount.canPlayerRemountDragon(player, dragon)) {
                return;
            }
            if (DragonRemount.hasPriorityRightClickAction(player, dragon, player.getMainHandItem(), false)) {
                return;
            }

            if (msg.fromPlatformLookDown) {
                if (player.getXRot() < -20.0F) {
                    return;
                }
                if (!DragonRemount.isPlayerStandingOnDragonForRemount(player, dragon)) {
                    return;
                }
            } else {
                if (!DragonRemount.isWithinDirectMountReach(player, dragon)) {
                    return;
                }
            }

            DragonRemount.performServerMount(player, dragon);
        });
        ctx.setPacketHandled(true);
    }
}
