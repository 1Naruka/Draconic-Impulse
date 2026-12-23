package com.draconicimpulse.compat.irons.spell.ice;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.compat.irons.entity.DragonVortexEntity;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

@AutoSpellConfig
public class BlizzardWingSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "blizzard_wing");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.EPIC)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(20)
            .setAllowCrafting(false)
            .build();

    public BlizzardWingSpell() {
        this.baseManaCost = 105;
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
        return DragonElement.ICE;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.ENDER_DRAGON_FLAP);
    }

    public float getTickDamage(int spellLevel, LivingEntity caster) {
        return getSpellPower(spellLevel, caster) * 0.75F;
    }

    public int getDurationTicks(int spellLevel, LivingEntity caster) {
        return 100 + spellLevel * 16;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(getTickDamage(spellLevel, caster), 1)),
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
                float blizzardR = (float) (7.0D + 2.4D * scale + 0.5D * spellLevel);
                float blizzardH = (float) (5.5D + 1.8D * scale);

                spawnVortex(
                        serverLevel, chest,
                        DragonVortexEntity.ELEMENT_ICE, DragonVortexEntity.STYLE_BLIZZARD_WING,
                        blizzardR * 0.72F, blizzardR * 0.96F, blizzardH * 1.15F,
                        duration, dragon.getId(), 0.0F
                );
                spawnExpandingRing(serverLevel, chest, DragonMagicCircleEntity.ELEMENT_ICE, blizzardR * 0.85F, 16, -1);

                Vec3[] wings = getDragonWingOrigins(dragon);
                for (Vec3 wingPos : wings) {
                    sendDraconicParticles(serverLevel, ParticleHelper.SNOWFLAKE, wingPos.x, wingPos.y, wingPos.z, (int) (10 + 4 * scale), 0.70D * scale, 0.42D * scale, 0.70D * scale, 0.14D);
                    sendDraconicParticles(serverLevel, SpellVfx.ICE_SPARKS, wingPos.x, wingPos.y, wingPos.z, (int) (8 + 3 * scale), 0.70D * scale, 0.42D * scale, 0.70D * scale, 0.14D);
                }

                IceSpells.add(new IceSpells.BlizzardWing(
                        serverLevel, dragon.getUUID(), player.getUUID(),
                        getTickDamage(spellLevel, player), spellLevel, duration
                ));
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
