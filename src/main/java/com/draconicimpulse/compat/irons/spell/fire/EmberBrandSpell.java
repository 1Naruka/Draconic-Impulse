package com.draconicimpulse.compat.irons.spell.fire;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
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

@AutoSpellConfig
public class EmberBrandSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "ember_brand");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.EPIC)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(18)
            .setAllowCrafting(false)
            .build();

    public EmberBrandSpell() {
        this.baseManaCost = 95;
        this.manaCostPerLevel = 14;
        this.baseSpellPower = 18;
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
        return 4;
    }

    @Override
    public DragonElement getRequiredElement() {
        return DragonElement.FIRE;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.BLAZE_SHOOT);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(getDamage(spellLevel, caster), 1)),
                Component.translatable("ui.draconicimpulse.element", DragonElement.FIRE.getDisplayName())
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
                double maxRange = 44.0D + 8.0D * scale;
                Vec3 center = findAimedGroundTarget(serverLevel, player, maxRange, true);
                double markRadius = 4.8D + 1.4D * scale + 0.35D * spellLevel;

                spawnMouthCastCircle(serverLevel, dragon, player, DragonElement.FIRE, 1.05F, 12, true);
                SpellVfx.castFlash(serverLevel, getDragonMouthOrigin(dragon, player), DragonElement.FIRE, scale);
                spawnGroundSeal(serverLevel, center, DragonMagicCircleEntity.ELEMENT_FIRE, (float) markRadius, 22, -1);
                spawnExpandingRing(serverLevel, center.add(0.0D, 0.14D, 0.0D), DragonMagicCircleEntity.ELEMENT_FIRE, (float) markRadius, 14, -1);
                serverLevel.playSound(null, center.x, center.y + 0.6D, center.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 2.2F, 0.68F);

                FireSpells.brandArea(
                        serverLevel, dragon.getUUID(), player.getUUID(), center, markRadius,
                        scale, getDamage(spellLevel, player), spellLevel
                );
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
