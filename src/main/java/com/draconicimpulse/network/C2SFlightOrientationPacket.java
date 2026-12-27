package com.draconicimpulse.network;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonFlightOrientationAccess;
import com.draconicimpulse.entity.DragonSeats;

import org.joml.Quaternionf;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record C2SFlightOrientationPacket(int dragonId, Quaternionf orientation) {
    public static void encode(C2SFlightOrientationPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.dragonId);
        buf.writeQuaternion(msg.orientation);
    }

    public static C2SFlightOrientationPacket decode(FriendlyByteBuf buf) {
        return new C2SFlightOrientationPacket(buf.readVarInt(), buf.readQuaternion());
    }

    public static void handle(C2SFlightOrientationPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null || !(player.getVehicle() instanceof TamableAnimal dragon)
                    || dragon.getId() != msg.dragonId || !(dragon instanceof DragonFlightOrientationAccess access)
                    || !DragonSeats.isControllingPilot(dragon, player)) {
                return;
            }
            float norm = msg.orientation.lengthSquared();
            if (norm == 0.0F) {
                access.draconicimpulse$setSyncedFlightOrientation(msg.orientation);
            } else if (Math.abs(norm - 1.0F) < 0.001F && !dragon.onGround() && !dragon.isInWater() && !dragon.isInLava()
                    && (IafCompat.dragon(dragon).iaf$isFlying() || IafCompat.dragon(dragon).iaf$isHovering())) {
                access.draconicimpulse$setSyncedFlightOrientation(msg.orientation.normalize());
            }
        });
        ctx.setPacketHandled(true);
    }
}
