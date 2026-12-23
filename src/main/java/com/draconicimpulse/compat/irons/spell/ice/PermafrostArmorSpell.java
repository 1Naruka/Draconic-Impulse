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
import io.redspace.ironsspellbooks.util.ParticleHelper;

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
public class PermafrostArmorSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "permafrost_armor");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.UNCOMMON)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(16)
            .setAllowCrafting(false)
            .build();

    public PermafrostArmorSpell() {
        this.baseManaCost = 55;
        this.manaCostPerLevel = 8;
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
        return 2;
    }

    @Override
    public DragonElement getRequiredElement() {
        return DragonElement.ICE;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.AMETHYST_BLOCK_CHIME);
    }

    public int getDurationTicks(int spellLevel, LivingEntity caster) {
        return 140 + spellLevel * 30;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(getDurationTicks(spellLevel, caster), 1)),
                Component.translatable("ui.draconicimpulse.element", DragonElement.ICE.getDisplayName())
        );
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (entity instanceof Player player && level instanceof ServerLevel serverLevel) {
            TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
            if (dragon != null) {
                float scale = getDragonScale(dragon);
                Vec3 chest = getDragonChestOrigin(dragon);
                int duration = getDurationTicks(spellLevel, player);
                int absorptionAmp = Math.min(3, 1 + (spellLevel / 2));
                int resistanceAmp = spellLevel >= 4 ? 1 : 0;

                dragon.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, duration, absorptionAmp, false, false));
                dragon.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, duration, resistanceAmp, false, false));

                player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, duration, absorptionAmp, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, duration, resistanceAmp, false, false));

                serverLevel.playSound(null, chest.x, chest.y, chest.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.8F, 1.35F);

                spawnDragonCocoon(
                        serverLevel, chest, DragonWaveEntity.ELEMENT_ICE,
                        (float) (1.75D + 0.95D * scale), (float) (2.9D + 1.45D * scale), duration, dragon.getId()
                );
                spawnExpandingRing(serverLevel, chest, DragonMagicCircleEntity.ELEMENT_ICE,
                        (float) (3.0D + 1.3D * scale), 14, -1);

                double spread = 1.15D + 0.60D * scale;
                sendDraconicParticles(serverLevel, ParticleHelper.SNOWFLAKE, chest.x, chest.y, chest.z, (int) (10 + 4 * scale), spread, spread * 0.60D, spread, 0.08D);
                sendDraconicParticles(serverLevel, SpellVfx.ICE_SPARKS, chest.x, chest.y, chest.z, (int) (10 + 4 * scale), spread, spread * 0.60D, spread, 0.10D);

                IceSpells.add(new IceSpells.PermafrostArmor(
                        serverLevel, dragon.getUUID(), player.getUUID(), duration
                ));
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
