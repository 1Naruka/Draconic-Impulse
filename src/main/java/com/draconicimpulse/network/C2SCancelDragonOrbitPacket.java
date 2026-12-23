package com.draconicimpulse.network;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonPlatformAccess;

import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class C2SCancelDragonOrbitPacket {
    private final int dragonEntityId;

    public C2SCancelDragonOrbitPacket(int dragonEntityId) {
        this.dragonEntityId = dragonEntityId;
    }

    public static void encode(C2SCancelDragonOrbitPacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.dragonEntityId);
    }

    public static C2SCancelDragonOrbitPacket decode(FriendlyByteBuf buf) {
        return new C2SCancelDragonOrbitPacket(buf.readInt());
    }

    public static void handle(C2SCancelDragonOrbitPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender == null) {
                return;
            }
            Entity entity = sender.level().getEntity(msg.dragonEntityId);
            if (IafCompat.asDragonObj(entity) instanceof TamableAnimal dragon
                    && dragon.getControllingPassenger() == sender
                    && dragon instanceof DragonPlatformAccess platform
                    && platform.draconicimpulse$isOrbitMode()) {
                platform.draconicimpulse$cancelOrbitMode();
                sender.displayClientMessage(
                        Component.translatable("message.draconicimpulse.whistle.orbit_disabled",
                                        dragon.getDisplayName().getString())
                                .withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
        });
        ctx.setPacketHandled(true);
    }
}
