package com.draconicimpulse.compat.irons.spell.ice;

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

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;

@AutoSpellConfig
public class AbsoluteZeroSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "absolute_zero");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.LEGENDARY)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(30)
            .setAllowCrafting(false)
            .build();

    public AbsoluteZeroSpell() {
        this.baseManaCost = 150;
        this.manaCostPerLevel = 20;
        this.baseSpellPower = 22;
        this.spellPowerPerLevel = 5;
        this.castTime = 20;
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
        return Optional.of(SoundEvents.BEACON_ACTIVATE);
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.WARDEN_SONIC_BOOM);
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
                float scale = getDragonScale(dragon);
                Vec3 chest = getDragonChestOrigin(dragon);
                spawnSphereDome(serverLevel, chest, DragonWaveEntity.ELEMENT_ICE, 2.8F * scale, 20, false);
                spawnGroundSeal(serverLevel, chest, DragonMagicCircleEntity.ELEMENT_ICE, 2.6F * scale, 20, dragon.getId());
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
                Vec3 chest = getDragonChestOrigin(dragon);
                if ((dragon.tickCount & 1) == 0) {
                    double gatherRadius = 2.6D * scale;
                    double angle = serverLevel.random.nextDouble() * Mth.TWO_PI;
                    double elev = (serverLevel.random.nextDouble() - 0.5D) * gatherRadius * 0.75D;
                    double px = chest.x + Math.cos(angle) * gatherRadius;
                    double py = chest.y + elev;
                    double pz = chest.z + Math.sin(angle) * gatherRadius;
                    sendDraconicParticles(serverLevel, ParticleTypes.SNOWFLAKE, px, py, pz, 2, 0.28D, 0.24D, 0.28D, 0.04D);
                    sendDraconicParticles(serverLevel, SpellVfx.PACKED_ICE_SHARDS, chest.x, chest.y, chest.z, 3, 0.65D * scale, 0.45D * scale, 0.65D * scale, 0.08D);
                }

                if ((dragon.tickCount & 3) == 0) {
                    double chillR = 10.0D + 3.0D * scale;
                    net.minecraft.world.phys.AABB chillBox = new net.minecraft.world.phys.AABB(chest, chest).inflate(chillR);
                    for (LivingEntity target : serverLevel.getEntitiesOfClass(LivingEntity.class, chillBox)) {
                        if (isValidDragonSpellTarget(dragon, player, target) && target.getBoundingBox().getCenter().distanceToSqr(chest) <= chillR * chillR) {
                            IceSpells.applyFreeze(target, 35, 90, 35, 1);
                        }
                    }
                }
            }
        }
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (entity instanceof Player player && level instanceof ServerLevel serverLevel) {
            TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
            if (dragon != null) {
                float scale = getDragonScale(dragon);
                Vec3 chest = getDragonChestOrigin(dragon);

                serverLevel.playSound(null, chest.x, chest.y, chest.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 3.6F, 0.45F);
                serverLevel.playSound(null, chest.x, chest.y, chest.z, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 3.0F, 0.55F);
                SpellVfx.iceImpact(serverLevel, chest, 4.0D * scale, scale, true);

                IceSpells.add(new IceSpells.AbsoluteZeroPulse(
                        serverLevel, dragon.getUUID(), player.getUUID(), chest, scale, getDamage(spellLevel, player), spellLevel
                ));
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
