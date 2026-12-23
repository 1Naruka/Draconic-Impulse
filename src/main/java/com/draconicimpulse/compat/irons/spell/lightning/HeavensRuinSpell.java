package com.draconicimpulse.compat.irons.spell.lightning;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.compat.irons.entity.DragonUltimateEntity;
import com.draconicimpulse.compat.irons.spell.AbstractUltimateDragonSpell;
import com.draconicimpulse.compat.irons.spell.UltimateSpellManager;

import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AutoSpellConfig;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;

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

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@AutoSpellConfig
public class HeavensRuinSpell extends AbstractUltimateDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "heavens_ruin");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.LEGENDARY)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(1)
            .setCooldownSeconds(60)
            .setAllowCrafting(false)
            .build();

    public HeavensRuinSpell() {
        this.baseManaCost = 25000;
        this.manaCostPerLevel = 0;
        this.baseSpellPower = 1230;
        this.spellPowerPerLevel = 0;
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
    public DragonElement getRequiredElement() {
        return DragonElement.LIGHTNING;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.LIGHTNING_BOLT_THUNDER);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (entity instanceof Player player && level instanceof ServerLevel serverLevel) {
            TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
            if (dragon != null) {
                Set<UUID> protectedIds = collectProtectedIds(dragon, player);
                Vec3 groundCenter = resolveGroundCenter(serverLevel, dragon);
                float skyHeight = Math.max(74.0F, (float) Math.max(0.0D, dragon.getY() - groundCenter.y) + 52.0F);

                startDragonSacrifice(dragon, player);

                serverLevel.playSound(null, groundCenter.x, groundCenter.y + 10.0D, groundCenter.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 7.0F, 0.40F);
                serverLevel.playSound(null, groundCenter.x, groundCenter.y + 10.0D, groundCenter.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 7.5F, 0.48F);

                DragonUltimateEntity visual = DragonUltimateEntity.create(
                        serverLevel, groundCenter, DragonUltimateEntity.ELEMENT_LIGHTNING,
                        (float) ULTIMATE_RADIUS, 220, skyHeight, Vec3.ZERO
                );
                serverLevel.addFreshEntity(visual);

                UltimateSpellManager.start(new UltimateSpellManager.HeavensRuinSequence(
                        serverLevel, dragon.getUUID(), player.getUUID(), protectedIds,
                        groundCenter, skyHeight, ULTIMATE_RADIUS, getUltimateDamage()
                ));
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
