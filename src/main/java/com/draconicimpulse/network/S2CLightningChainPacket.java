package com.draconicimpulse.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class S2CLightningChainPacket {
    public record Arc(float x1, float y1, float z1, float x2, float y2, float z2) {
    }

    public final List<Arc> arcs;

    public S2CLightningChainPacket(List<Arc> arcs) {
        this.arcs = arcs;
    }

    public static void encode(S2CLightningChainPacket msg, FriendlyByteBuf buf) {
        int count = Math.min(msg.arcs.size(), 8);
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            Arc a = msg.arcs.get(i);
            buf.writeFloat(a.x1);
            buf.writeFloat(a.y1);
            buf.writeFloat(a.z1);
            buf.writeFloat(a.x2);
            buf.writeFloat(a.y2);
            buf.writeFloat(a.z2);
        }
    }

    public static S2CLightningChainPacket decode(FriendlyByteBuf buf) {
        int count = Math.min(buf.readVarInt(), 8);
        List<Arc> arcs = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            arcs.add(new Arc(
                    buf.readFloat(), buf.readFloat(), buf.readFloat(),
                    buf.readFloat(), buf.readFloat(), buf.readFloat()
            ));
        }
        return new S2CLightningChainPacket(arcs);
    }

    public static void handle(S2CLightningChainPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleLightningChain(msg)));
        ctx.setPacketHandled(true);
    }
}
