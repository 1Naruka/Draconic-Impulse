package com.draconicimpulse;

import com.draconicimpulse.client.ClientConfigScreen;
import com.draconicimpulse.client.SirenAtmosphereClient;
import com.draconicimpulse.compat.irons.IronsCompat;
import com.draconicimpulse.entity.CyclopsGrab;
import com.draconicimpulse.entity.DragonPlatformAccess;
import com.draconicimpulse.entity.DragonSacrificeEvents;
import com.draconicimpulse.entity.ModEntities;
import com.draconicimpulse.item.ModItems;
import com.draconicimpulse.network.ModNetworking;
import com.draconicimpulse.network.S2CDragonSkillConfigPacket;
import com.draconicimpulse.particle.ModParticles;
import com.draconicimpulse.world.SkyDragonSpawner;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;

@Mod(DraconicImpulse.MODID)
public class DraconicImpulse {
    public static final String MODID = "draconicimpulse";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DraconicImpulse(FMLJavaModLoadingContext context) {
        IEventBus modEventBus = context.getModEventBus();
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::onConfigReload);

        ModItems.register(modEventBus);
        ModEntities.register(modEventBus);
        ModParticles.register(modEventBus);
        IronsCompat.init(modEventBus);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            SirenAtmosphereClient.registerModBusListeners(modEventBus);
            ClientConfigScreen.register(context);
        });

        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(CyclopsGrab.class);
        MinecraftForge.EVENT_BUS.register(DragonSacrificeEvents.class);
        MinecraftForge.EVENT_BUS.register(SkyDragonSpawner.class);
        context.registerConfig(ModConfig.Type.CLIENT, DraconicImpulseConfig.CLIENT_SPEC);
        context.registerConfig(ModConfig.Type.COMMON, DraconicImpulseConfig.COMMON_SPEC);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        ModNetworking.register();
    }

    private void onConfigReload(final ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != DraconicImpulseConfig.COMMON_SPEC) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            server.execute(() -> ModNetworking.CHANNEL.send(
                    PacketDistributor.ALL.noArg(),
                    S2CDragonSkillConfigPacket.fromConfig()
            ));
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            ModNetworking.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> serverPlayer),
                    S2CDragonSkillConfigPacket.fromConfig()
            );
        }
    }

    @SubscribeEvent
    public void onPlayerStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer
                && event.getTarget() instanceof DragonPlatformAccess platform
                && platform.draconicimpulse$isOrbitMode()) {
            platform.draconicimpulse$syncOrbitStateToPlayer(serverPlayer);
        }
    }
}
