package com.draconicimpulse.network;

import com.draconicimpulse.DraconicImpulseConfig;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class S2CDragonSkillConfigPacket {
    public final boolean dragonSpellsEnabled;
    public final double damageMultiplier;
    public final double manaCostMultiplier;
    public final int ultimateManaCost;
    public final double ultimateDamage;
    public final boolean ultimateEnabled;

    public S2CDragonSkillConfigPacket(
            boolean dragonSpellsEnabled,
            double damageMultiplier,
            double manaCostMultiplier,
            int ultimateManaCost,
            double ultimateDamage,
            boolean ultimateEnabled
    ) {
        this.dragonSpellsEnabled = dragonSpellsEnabled;
        this.damageMultiplier = damageMultiplier;
        this.manaCostMultiplier = manaCostMultiplier;
        this.ultimateManaCost = ultimateManaCost;
        this.ultimateDamage = ultimateDamage;
        this.ultimateEnabled = ultimateEnabled;
    }

    public static S2CDragonSkillConfigPacket fromConfig() {
        return new S2CDragonSkillConfigPacket(
                DraconicImpulseConfig.isDragonSpellsEnabledRaw(),
                DraconicImpulseConfig.getDragonSkillDamageMultiplierRaw(),
                DraconicImpulseConfig.getDragonSkillManaCostMultiplierRaw(),
                DraconicImpulseConfig.getUltimateSpellManaCostRaw(),
                DraconicImpulseConfig.getUltimateSpellDamageRaw(),
                DraconicImpulseConfig.isUltimateSacrificeSpellsEnabledRaw()
        );
    }

    public static void encode(S2CDragonSkillConfigPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.dragonSpellsEnabled);
        buf.writeDouble(msg.damageMultiplier);
        buf.writeDouble(msg.manaCostMultiplier);
        buf.writeVarInt(msg.ultimateManaCost);
        buf.writeDouble(msg.ultimateDamage);
        buf.writeBoolean(msg.ultimateEnabled);
    }

    public static S2CDragonSkillConfigPacket decode(FriendlyByteBuf buf) {
        return new S2CDragonSkillConfigPacket(
                buf.readBoolean(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readVarInt(),
                buf.readDouble(),
                buf.readBoolean()
        );
    }

    public static void handle(S2CDragonSkillConfigPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> ClientPacketHandlers.handleDragonSkillConfig(msg)
        ));
        ctx.setPacketHandled(true);
    }
}
