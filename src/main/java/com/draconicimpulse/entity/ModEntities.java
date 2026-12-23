package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulse;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, DraconicImpulse.MODID);

    public static final RegistryObject<EntityType<DragonMagicCircleEntity>> DRAGON_MAGIC_CIRCLE =
            ENTITY_TYPES.register("dragon_magic_circle", () ->
                    EntityType.Builder.<DragonMagicCircleEntity>of(DragonMagicCircleEntity::new, MobCategory.MISC)
                            .sized(0.1F, 0.1F)
                            .clientTrackingRange(12)
                            .updateInterval(2)
                            .fireImmune()
                            .noSave()
                            .build("dragon_magic_circle")
            );

    public static final RegistryObject<EntityType<DragonMagicBeamEntity>> DRAGON_MAGIC_BEAM =
            ENTITY_TYPES.register("dragon_magic_beam", () ->
                    EntityType.Builder.<DragonMagicBeamEntity>of(DragonMagicBeamEntity::new, MobCategory.MISC)
                            .sized(0.1F, 0.1F)
                            .clientTrackingRange(16)
                            .updateInterval(1)
                            .fireImmune()
                            .noSave()
                            .build("dragon_magic_beam")
            );

    private ModEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
    }
}
