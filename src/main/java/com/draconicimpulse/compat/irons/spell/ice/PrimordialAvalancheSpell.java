package com.draconicimpulse.compat.irons.spell.ice;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;
import com.draconicimpulse.compat.irons.spell.SpellVfx;
import com.draconicimpulse.entity.DragonMagicCircleEntity;
import com.draconicimpulse.particle.ModParticles;

import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AutoSpellConfig;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.util.ParticleHelper;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;

@AutoSpellConfig
public class PrimordialAvalancheSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "primordial_avalanche");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.LEGENDARY)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(32)
            .setAllowCrafting(false)
            .build();

    public PrimordialAvalancheSpell() {
        this.baseManaCost = 160;
        this.manaCostPerLevel = 20;
        this.baseSpellPower = 18;
        this.spellPowerPerLevel = 4;
        this.castTime = 16;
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
        return CastType.LONG;
    }

    @Override
    public int getRequiredTier() {
        return 5;
    }

    @Override
    public DragonElement getRequiredElement() {
        return DragonElement.ICE;
    }

    @Override
    public Optional<SoundEvent> getCastStartSound() {
        return Optional.of(SoundEvents.RAVAGER_ROAR);
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.GLASS_BREAK);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(getDamage(spellLevel, caster), 1)),
                Component.translatable("ui.draconicimpulse.element", DragonElement.ICE.getDisplayName())
        );
    }

    public float getDamage(int spellLevel, LivingEntity caster) {
        return getSpellPower(spellLevel, caster);
    }

    @Override
    public void onServerPreCast(Level level, int spellLevel, LivingEntity entity, @Nullable MagicData playerMagicData) {
        if (entity instanceof Player player && level instanceof ServerLevel serverLevel) {
            TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
            if (dragon != null) {
                spawnMouthCastCircle(serverLevel, dragon, player, DragonElement.ICE, 1.45F, 22, true);
            }
        }
        super.onServerPreCast(level, spellLevel, entity, playerMagicData);
    }

    @Override
    public void onServerCastTick(Level level, int spellLevel, LivingEntity entity, @Nullable MagicData playerMagicData) {
        if (entity instanceof Player player && level instanceof ServerLevel serverLevel) {
            TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
            if (dragon != null) {
                float scale = getDragonScale(dragon);
                Vec3 mouth = getDragonMouthOrigin(dragon, player);
                sendDraconicParticles(serverLevel, ParticleHelper.SNOWFLAKE, mouth.x, mouth.y, mouth.z, 3, 0.55D * scale, 0.40D * scale, 0.55D * scale, 0.06D);
                sendDraconicParticles(serverLevel, SpellVfx.ICE_SPARKS, mouth.x, mouth.y, mouth.z, 3, 0.50D * scale, 0.35D * scale, 0.50D * scale, 0.08D);
                sendDraconicParticles(serverLevel, ModParticles.DRAGON_ICE_MIST.get(), mouth.x, mouth.y, mouth.z, 2, 0.50D * scale, 0.30D * scale, 0.50D * scale, 0.03D);
            }
        }
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (entity instanceof Player player && level instanceof ServerLevel serverLevel) {
            TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
            if (dragon != null) {
                float scale = getDragonScale(dragon);
                Vec3 look = player.getLookAngle();
                Vec3 horizDir = new Vec3(look.x, 0.0D, look.z);
                if (horizDir.lengthSqr() < 1.0E-4D) {
                    float yawRad = (float) Math.toRadians(player.getYRot());
                    horizDir = new Vec3(-Math.sin(yawRad), 0.0D, Math.cos(yawRad));
                } else {
                    horizDir = horizDir.normalize();
                }

                double maxRange = 46.0D + 8.0D * scale;
                Vec3 targetZone = findAimedGroundTarget(serverLevel, player, maxRange, true);
                float sealRadius = (float) (6.5D + 1.9D * scale + 0.45D * spellLevel);

                spawnGroundSeal(serverLevel, targetZone, DragonMagicCircleEntity.ELEMENT_ICE, sealRadius, 46, -1);
                spawnExpandingRing(serverLevel, targetZone.add(0.0D, 0.14D, 0.0D), DragonMagicCircleEntity.ELEMENT_ICE, sealRadius * 1.08F, 16, -1);
                serverLevel.playSound(null, targetZone.x, targetZone.y + 2.0D, targetZone.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 2.8F, 0.52F);
                serverLevel.playSound(null, targetZone.x, targetZone.y + 1.0D, targetZone.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 2.6F, 0.55F);

                IceSpells.add(new IceSpells.PrimordialAvalanche(
                        serverLevel, dragon.getUUID(), player.getUUID(), targetZone, horizDir,
                        scale, getDamage(spellLevel, player), spellLevel
                ));
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
