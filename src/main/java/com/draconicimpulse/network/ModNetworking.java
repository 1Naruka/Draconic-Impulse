package com.draconicimpulse.network;

import com.draconicimpulse.DraconicImpulse;

import java.util.Optional;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetworking {
    private static final String PROTOCOL_VERSION = "4";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.tryBuild(DraconicImpulse.MODID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static boolean registered = false;

    private ModNetworking() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;

        int id = 0;
        CHANNEL.registerMessage(
                id++,
                C2SRemountDragonPacket.class,
                C2SRemountDragonPacket::encode,
                C2SRemountDragonPacket::decode,
                C2SRemountDragonPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
        CHANNEL.registerMessage(
                id++,
                S2CDragonRescueStatePacket.class,
                S2CDragonRescueStatePacket::encode,
                S2CDragonRescueStatePacket::decode,
                S2CDragonRescueStatePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                id++,
                C2SAerialSprintPacket.class,
                C2SAerialSprintPacket::encode,
                C2SAerialSprintPacket::decode,
                C2SAerialSprintPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
        CHANNEL.registerMessage(
                id++,
                S2CDragonOrbitStatePacket.class,
                S2CDragonOrbitStatePacket::encode,
                S2CDragonOrbitStatePacket::decode,
                S2CDragonOrbitStatePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                id++,
                C2SCancelDragonOrbitPacket.class,
                C2SCancelDragonOrbitPacket::encode,
                C2SCancelDragonOrbitPacket::decode,
                C2SCancelDragonOrbitPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
        CHANNEL.registerMessage(
                id++,
                CancelDragonCastPacket.class,
                CancelDragonCastPacket::encode,
                CancelDragonCastPacket::decode,
                CancelDragonCastPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
        CHANNEL.registerMessage(
                id++,
                S2CDragonSacrificeStatePacket.class,
                S2CDragonSacrificeStatePacket::encode,
                S2CDragonSacrificeStatePacket::decode,
                S2CDragonSacrificeStatePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                id++,
                S2CCameraShakePacket.class,
                S2CCameraShakePacket::encode,
                S2CCameraShakePacket::decode,
                S2CCameraShakePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                id++,
                S2CDragonSkillConfigPacket.class,
                S2CDragonSkillConfigPacket::encode,
                S2CDragonSkillConfigPacket::decode,
                S2CDragonSkillConfigPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                id++,
                S2CDragonDeathCrashPacket.class,
                S2CDragonDeathCrashPacket::encode,
                S2CDragonDeathCrashPacket::decode,
                S2CDragonDeathCrashPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                id++,
                S2CLightningChainPacket.class,
                S2CLightningChainPacket::encode,
                S2CLightningChainPacket::decode,
                S2CLightningChainPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                id++,
                C2SBarrelRollPacket.class,
                C2SBarrelRollPacket::encode,
                C2SBarrelRollPacket::decode,
                C2SBarrelRollPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
        CHANNEL.registerMessage(
                id++,
                C2SFlightOrientationPacket.class,
                C2SFlightOrientationPacket::encode,
                C2SFlightOrientationPacket::decode,
                C2SFlightOrientationPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
        CHANNEL.registerMessage(
                id++,
                S2CSpellAreaPacket.class,
                S2CSpellAreaPacket::encode,
                S2CSpellAreaPacket::decode,
                S2CSpellAreaPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
    }
}
