package com.draconicimpulse.compat.irons.spell.lightning;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.compat.irons.entity.DragonWaveEntity;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;
import com.draconicimpulse.compat.irons.spell.SpellVfx;
import com.draconicimpulse.entity.DragonMagicCircleEntity;

import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AutoSpellConfig;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.util.ParticleHelper;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

@AutoSpellConfig
public class OverchargeSurgeSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "overcharge_surge");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.EPIC)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(22)
            .setAllowCrafting(false)
            .build();

    public OverchargeSurgeSpell() {
        this.baseManaCost = 110;
        this.manaCostPerLevel = 15;
        this.baseSpellPower = 8;
        this.spellPowerPerLevel = 2;
        this.castTime = 0;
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
        return CastType.INSTANT;
    }

    @Override
    public int getRequiredTier() {
        return 4;
    }

    @Override
    public DragonElement getRequiredElement() {
        return DragonElement.LIGHTNING;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.BEACON_POWER_SELECT);
    }

    public int getDurationTicks(int spellLevel) {
        return 140 + spellLevel * 30;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(getDurationTicks(spellLevel), 1)),
                Component.translatable("ui.draconicimpulse.element", DragonElement.LIGHTNING.getDisplayName())
        );
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (entity instanceof Player player && level instanceof ServerLevel serverLevel) {
            TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
            if (dragon != null) {
                float scale = getDragonScale(dragon);
                Vec3 chest = getDragonChestOrigin(dragon);
                int duration = getDurationTicks(spellLevel);
                float damageMultiplier = 1.25F + 0.05F * spellLevel;
                float auraShock = getSpellPower(spellLevel, player) * 0.65F;

                int speedAmp = spellLevel >= 4 ? 2 : 1;
                int strengthAmp = spellLevel >= 4 ? 1 : 0;
                dragon.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, duration, speedAmp, false, false));
                dragon.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, duration, strengthAmp, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, duration, 1, false, false));

                serverLevel.playSound(null, chest.x, chest.y, chest.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 2.4F, 1.4F);
                serverLevel.playSound(null, chest.x, chest.y, chest.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 2.0F, 1.5F);

                spawnDragonCocoon(
                        serverLevel, chest, DragonWaveEntity.ELEMENT_LIGHTNING,
                        (float) (1.85D + 1.0D * scale), (float) (3.0D + 1.5D * scale), duration, dragon.getId()
                );
                spawnExpandingRing(serverLevel, chest, DragonMagicCircleEntity.ELEMENT_LIGHTNING,
                        (float) (4.2D + 1.6D * scale), 15, -1);

                double spread = 1.3D + 0.65D * scale;
                sendDraconicParticles(serverLevel, ParticleTypes.FLASH, chest.x, chest.y, chest.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                sendDraconicParticles(serverLevel, ParticleHelper.ELECTRICITY, chest.x, chest.y, chest.z, (int) (14 + 5 * scale), spread, spread * 0.7D, spread, 0.16D);
                sendDraconicParticles(serverLevel, SpellVfx.VIOLET_SPARKS, chest.x, chest.y, chest.z, (int) (12 + 4 * scale), spread, spread * 0.7D, spread, 0.22D);

                LightningSpells.add(new LightningSpells.OverchargeSurge(
                        serverLevel, dragon.getUUID(), player.getUUID(), duration, damageMultiplier, auraShock, spellLevel
                ));
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
