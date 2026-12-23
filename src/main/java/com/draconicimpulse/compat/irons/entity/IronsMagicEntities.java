package com.draconicimpulse.compat.irons.entity;

import com.draconicimpulse.DraconicImpulse;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class IronsMagicEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, DraconicImpulse.MODID);

    public static final RegistryObject<EntityType<DragonVortexEntity>> DRAGON_VORTEX =
            ENTITY_TYPES.register("dragon_vortex", () ->
                    EntityType.Builder.<DragonVortexEntity>of(DragonVortexEntity::new, MobCategory.MISC)
                            .sized(0.1F, 0.1F)
                            .clientTrackingRange(16)
                            .updateInterval(2)
                            .fireImmune()
                            .noSave()
                            .build("dragon_vortex")
            );

    public static final RegistryObject<EntityType<DragonLanceEntity>> DRAGON_LANCE =
            ENTITY_TYPES.register("dragon_lance", () ->
                    EntityType.Builder.<DragonLanceEntity>of(DragonLanceEntity::new, MobCategory.MISC)
                            .sized(0.1F, 0.1F)
                            .clientTrackingRange(16)
                            .updateInterval(1)
                            .fireImmune()
                            .noSave()
                            .build("dragon_lance")
            );

    public static final RegistryObject<EntityType<DragonConstructEntity>> DRAGON_CONSTRUCT =
            ENTITY_TYPES.register("dragon_construct", () ->
                    EntityType.Builder.<DragonConstructEntity>of(DragonConstructEntity::new, MobCategory.MISC)
                            .sized(0.1F, 0.1F)
                            .clientTrackingRange(16)
                            .updateInterval(1)
                            .fireImmune()
                            .noSave()
                            .build("dragon_construct")
            );

    public static final RegistryObject<EntityType<DragonWaveEntity>> DRAGON_WAVE =
            ENTITY_TYPES.register("dragon_wave", () ->
                    EntityType.Builder.<DragonWaveEntity>of(DragonWaveEntity::new, MobCategory.MISC)
                            .sized(0.1F, 0.1F)
                            .clientTrackingRange(16)
                            .updateInterval(1)
                            .fireImmune()
                            .noSave()
                            .build("dragon_wave")
            );

    public static final RegistryObject<EntityType<DragonUltimateEntity>> DRAGON_ULTIMATE =
            ENTITY_TYPES.register("dragon_ultimate", () ->
                    EntityType.Builder.<DragonUltimateEntity>of(DragonUltimateEntity::new, MobCategory.MISC)
                            .sized(0.1F, 0.1F)
                            .clientTrackingRange(24)
                            .updateInterval(1)
                            .fireImmune()
                            .noSave()
                            .build("dragon_ultimate")
            );

    private IronsMagicEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
    }
}
