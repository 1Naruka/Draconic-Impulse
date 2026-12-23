package com.draconicimpulse.compat.irons.spell.lightning;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.compat.irons.entity.DragonWaveEntity;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;
import com.draconicimpulse.compat.irons.spell.SpellEffects;
import com.draconicimpulse.compat.irons.spell.SpellVfx;
import com.draconicimpulse.entity.DragonMagicBeamEntity;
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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@AutoSpellConfig
public class JudgmentStormSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "judgment_storm");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.LEGENDARY)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(30)
            .setAllowCrafting(false)
            .build();

    public JudgmentStormSpell() {
        this.baseManaCost = 160;
        this.manaCostPerLevel = 22;
        this.baseSpellPower = 16;
        this.spellPowerPerLevel = 4;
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
        return 5;
    }

    @Override
    public DragonElement getRequiredElement() {
        return DragonElement.LIGHTNING;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.LIGHTNING_BOLT_THUNDER);
    }

    public int getDurationTicks(int spellLevel) {
        return 110 + spellLevel * 20;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(getDamage(spellLevel, caster), 1)),
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(getDurationTicks(spellLevel), 1)),
                Component.translatable("ui.draconicimpulse.element", DragonElement.LIGHTNING.getDisplayName())
        );
    }

    public float getDamage(int spellLevel, LivingEntity caster) {
        return getSpellPower(spellLevel, caster);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (entity instanceof Player player && level instanceof ServerLevel serverLevel) {
            TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
            if (dragon != null) {
                float scale = getDragonScale(dragon);
                Vec3 center = findAimedGroundTarget(serverLevel, player, 56.0D + 10.0D * scale, true);
                int duration = getDurationTicks(spellLevel);
                float boltDamage = getDamage(spellLevel, player);

                serverLevel.playSound(null, center.x, center.y + 12.0D, center.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 3.0F, 0.7F);
                serverLevel.playSound(null, center.x, center.y + 12.0D, center.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 3.6F, 0.7F);

                spawnMouthCastCircle(serverLevel, dragon, player, DragonElement.LIGHTNING, 1.10F, 14, true);
                SpellVfx.castFlash(serverLevel, getDragonMouthOrigin(dragon, player), DragonElement.LIGHTNING, scale);
                SpellVfx.lightningImpact(serverLevel, center, 5.2D + 1.6D * scale, scale, true);
                float stormR = (float) (11.0D + 3.2D * scale);
                double cloudHeight = 18.0D + 3.5D * scale;
                Vec3 skyCenter = center.add(0.0D, cloudHeight, 0.0D);
                spawnGroundSeal(serverLevel, center, DragonMagicCircleEntity.ELEMENT_LIGHTNING, stormR * 0.80F, 36, -1);
                spawnVerticalPillarBeam(serverLevel, skyCenter, (float) cloudHeight, true,
                        DragonMagicBeamEntity.ELEMENT_LIGHTNING, 0.82F + 0.36F * scale, 36);
                spawnHelixPillar(serverLevel, skyCenter, DragonWaveEntity.ELEMENT_LIGHTNING,
                        1.85F + 0.72F * scale, (float) cloudHeight, 0.0F, 90.0F, 36, -1);
                spawnSphereDome(serverLevel, center, DragonWaveEntity.ELEMENT_LIGHTNING, (float) (5.5D + 1.8D * scale), 20, true);

                DamageSource pillarSource = LightningSpells.lightningDamage(serverLevel, dragon, player);
                float pillarDmg = boltDamage * 1.15F * LightningSpells.overchargeMultiplier(dragon.getUUID());
                Set<UUID> pillarHits = new HashSet<>();
                SpellEffects.dealSegmentDamage(
                        serverLevel, dragon.getUUID(), player.getUUID(), null,
                        skyCenter, center, 2.5D + 0.85D * scale, pillarDmg, pillarSource, pillarHits,
                        target -> {
                            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 55, 2));
                            SpellEffects.pushAway(target, center, 1.05D, 0.70D);
                        }
                );
                LightningSpells.dealAoE(
                        serverLevel, dragon.getUUID(), player.getUUID(), center,
                        5.2D + 1.6D * scale, boltDamage * 0.90F, 45, 0.95D, pillarHits
                );

                LightningSpells.add(new LightningSpells.JudgmentStorm(
                        serverLevel, dragon.getUUID(), player.getUUID(), center, scale, boltDamage, duration
                ));
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
