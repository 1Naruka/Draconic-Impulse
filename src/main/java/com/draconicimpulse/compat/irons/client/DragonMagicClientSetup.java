package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.entity.IronsMagicEntities;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;

public final class DragonMagicClientSetup {
    private DragonMagicClientSetup() {
    }

    public static void init(IEventBus modEventBus) {
        MinecraftForge.EVENT_BUS.register(DragonMagicClientEvents.class);
        modEventBus.addListener(DragonMagicClientSetup::onRegisterRenderers);
        modEventBus.addListener(DragonMagicClientSetup::onRegisterAdditionalModels);
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(IronsMagicEntities.DRAGON_VORTEX.get(), DragonVortexRenderer::new);
        event.registerEntityRenderer(IronsMagicEntities.DRAGON_LANCE.get(), DragonLanceRenderer::new);
        event.registerEntityRenderer(IronsMagicEntities.DRAGON_CONSTRUCT.get(), DragonConstructRenderer::new);
        event.registerEntityRenderer(IronsMagicEntities.DRAGON_WAVE.get(), DragonWaveRenderer::new);
        event.registerEntityRenderer(IronsMagicEntities.DRAGON_ULTIMATE.get(), DragonUltimateRenderer::new);
    }

    private static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "item/scroll_primitive_fire"));
        event.register(ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "item/scroll_primitive_ice"));
        event.register(ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "item/scroll_primitive_lightning"));
    }
}
