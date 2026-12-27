package com.draconicimpulse.compat.irons.spell;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.entity.DragonMagicCircleEntity;

import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AutoSpellConfig;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.Utils;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;

@AutoSpellConfig
public class DraconicBreathSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "draconic_breath");
    public static final ResourceLocation ICON_FIRE =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/gui/spell_icons/draconic_breath.png");
    public static final ResourceLocation ICON_ICE =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/gui/spell_icons/draconic_breath_ice.png");
    public static final ResourceLocation ICON_LIGHTNING =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/gui/spell_icons/draconic_breath_lightning.png");

    private static final Map<UUID, Integer> ACTIVE_BREATH_CIRCLES = new HashMap<>();

    public static ResourceLocation getIconForElement(@Nullable DragonElement element) {
        if (element == DragonElement.ICE) {
            return ICON_ICE;
        }
        if (element == DragonElement.LIGHTNING) {
            return ICON_LIGHTNING;
        }
        return ICON_FIRE;
    }

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.COMMON)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(2)
            .setAllowCrafting(false)
            .build();

    public DraconicBreathSpell() {
        this.baseManaCost = 6;
        this.manaCostPerLevel = 2;
        this.baseSpellPower = 1;
        this.spellPowerPerLevel = 1;
        this.castTime = 200;
    }

    @Override
    public ResourceLocation getSpellResource() {
        return SPELL_ID;
    }

    @Override
    public DefaultConfig getDefaultConfig() {
        return defaultConfig;
    }

    @Override
    public CastType getCastType() {
        return CastType.CONTINUOUS;
    }

    @Override
    public int getRequiredTier() {
        return 1;
    }

    @Nullable
    @Override
    public DragonElement getRequiredElement() {
        return null;
    }

    @Override
    public Optional<SoundEvent> getCastStartSound() {
        return Optional.empty();
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.empty();
    }

    @Override
    public MutableComponent getDisplayName(@Nullable Player player) {
        TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
        if (dragon != null) {
            DragonElement element = DragonElement.fromDragon(dragon);
            return Component.translatable("spell.draconicimpulse.draconic_breath." + element.getId());
        }
        return super.getDisplayName(player);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        if (caster instanceof Player player) {
            TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
            if (dragon != null) {
                DragonElement element = DragonElement.fromDragon(dragon);
                return List.of(
                        Component.translatable("ui.draconicimpulse.element", element.getDisplayName()),
                        Component.translatable("ui.draconicimpulse.continuous_breath")
                );
            }
        }
        return List.of(Component.translatable("ui.draconicimpulse.continuous_breath"));
    }

    @Override
    public void onServerPreCast(Level level, int spellLevel, LivingEntity entity, @Nullable MagicData playerMagicData) {
        if (entity instanceof Player player) {
            TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
            if (dragon != null) {
                IafCompat.dragon(dragon).iaf$setBreathingFire(true);
                IafCompat.dragon(dragon).iaf$setFireStopTicks(10);
                if (level instanceof ServerLevel serverLevel) {
                    ensureBreathCircle(serverLevel, dragon, player);
                }
            }
        }
    }

    @Override
    public void onServerCastTick(Level level, int spellLevel, LivingEntity entity, @Nullable MagicData playerMagicData) {
        if (!(entity instanceof Player player)) {
            return;
        }
        TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
        if (dragon == null) {
            if (entity instanceof ServerPlayer serverPlayer) {
                Utils.serverSideCancelCast(serverPlayer);
            }
            return;
        }
        IafCompat.dragon(dragon).iaf$setBreathingFire(true);
        IafCompat.dragon(dragon).iaf$riderShootFire(player);
        IafCompat.dragon(dragon).iaf$setFireStopTicks(10);
        if (level instanceof ServerLevel serverLevel) {
            ensureBreathCircle(serverLevel, dragon, player);
            DragonElement element = DragonElement.fromDragon(dragon);
            if (element != DragonElement.ICE && (dragon.tickCount & 3) == 0) {
                var cast = getDragonCastOrigin(dragon, player);
                SpellVfx.castFlash(serverLevel, cast.spellSpawnPos(), element, cast.scale() * 0.75F);
            }
        }
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (entity instanceof Player player) {
            TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
            if (dragon != null) {
                IafCompat.dragon(dragon).iaf$setBreathingFire(true);
                IafCompat.dragon(dragon).iaf$setFireStopTicks(10);
            }
        }
    }

    @Override
    public void onServerCastComplete(Level level, int spellLevel, LivingEntity entity, MagicData playerMagicData, boolean cancelled) {
        stopDragonBreath(entity);
        super.onServerCastComplete(level, spellLevel, entity, playerMagicData, cancelled);
    }

    private static void ensureBreathCircle(ServerLevel level, TamableAnimal dragon, Player owner) {
        Integer existingId = ACTIVE_BREATH_CIRCLES.get(dragon.getUUID());
        if (existingId != null) {
            Entity existing = level.getEntity(existingId);
            if (existing instanceof DragonMagicCircleEntity circle && circle.isAlive() && !circle.isRemoved()) {
                circle.extendToAtLeastRemaining(12);
                return;
            }
        }
        DragonElement element = DragonElement.fromDragon(dragon);
        DragonMagicCircleEntity spawned = spawnMouthCastCircle(level, dragon, owner, element, 1.15F, 18, true);
        ACTIVE_BREATH_CIRCLES.put(dragon.getUUID(), spawned.getId());
    }

    public static void stopDragonBreath(@Nullable LivingEntity caster) {
        if (caster != null && IafCompat.asDragonObj(caster.getVehicle()) instanceof TamableAnimal dragon) {
            IafCompat.dragon(dragon).iaf$setBreathingFire(false);
            IafCompat.dragon(dragon).iaf$setFireStopTicks(0);
            Integer circleId = ACTIVE_BREATH_CIRCLES.remove(dragon.getUUID());
            if (circleId != null && dragon.level() instanceof ServerLevel serverLevel) {
                Entity entity = serverLevel.getEntity(circleId);
                if (entity instanceof DragonMagicCircleEntity circle && circle.isAlive()) {
                    circle.beginFadeOut(7);
                }
            }
        }
    }
}
