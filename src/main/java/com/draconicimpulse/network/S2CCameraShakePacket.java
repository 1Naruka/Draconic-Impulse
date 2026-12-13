package com.draconicimpulse.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class S2CCameraShakePacket {
    public final float intensity;

    public S2CCameraShakePacket(float intensity) {
        this.intensity = intensity;
    }

    public static void encode(S2CCameraShakePacket msg, FriendlyByteBuf buf) {
        buf.writeFloat(msg.intensity);
    }

    public static S2CCameraShakePacket decode(FriendlyByteBuf buf) {
        return new S2CCameraShakePacket(buf.readFloat());
    }

    public static void handle(S2CCameraShakePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> ClientPacketHandlers.handleCameraShake(msg)
        ));
        ctx.setPacketHandled(true);
    }
}
