package com.draconicimpulse.compat.irons.spell.fire;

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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@AutoSpellConfig
public class DraconicSupernovaSpell extends AbstractUltimateDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "draconic_supernova");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.LEGENDARY)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(1)
            .setCooldownSeconds(60)
            .setAllowCrafting(false)
            .build();

    public DraconicSupernovaSpell() {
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
        return DragonElement.FIRE;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.BEACON_ACTIVATE);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (entity instanceof Player player && level instanceof ServerLevel serverLevel) {
            TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
            if (dragon != null) {
                Set<UUID> protectedIds = collectProtectedIds(dragon, player);
                Vec3 groundCenter = resolveGroundCenter(serverLevel, dragon);
                float scale = getDragonScale(dragon);
                float yawRad = dragon.yBodyRot * Mth.DEG_TO_RAD;
                Vec3 forwardHoriz = new Vec3(-Mth.sin(yawRad), 0.0D, Mth.cos(yawRad));
                Vec3 mouth = getDragonMouthOrigin(dragon, player);
                Vec3 starPos = mouth.add(forwardHoriz.scale(3.4D * scale)).add(0.0D, 1.5D * scale, 0.0D);
                if (starPos.y < groundCenter.y + 5.5D) {
                    starPos = new Vec3(starPos.x, groundCenter.y + 5.5D, starPos.z);
                }

                float skyHeight = Math.max(60.0F, (float) (starPos.y - groundCenter.y) + 38.0F);
                Vec3 focalOffset = starPos.subtract(groundCenter);

                startDragonSacrifice(dragon, player);

                serverLevel.playSound(null, starPos.x, starPos.y, starPos.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 7.0F, 0.38F);
                serverLevel.playSound(null, starPos.x, starPos.y, starPos.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 6.5F, 0.48F);

                DragonUltimateEntity visual = DragonUltimateEntity.create(
                        serverLevel, groundCenter, DragonUltimateEntity.ELEMENT_FIRE,
                        (float) ULTIMATE_RADIUS, 215, skyHeight, focalOffset
                );
                serverLevel.addFreshEntity(visual);

                UltimateSpellManager.start(new UltimateSpellManager.SupernovaSequence(
                        serverLevel, dragon.getUUID(), player.getUUID(), protectedIds,
                        groundCenter, starPos, ULTIMATE_RADIUS, getUltimateDamage()
                ));
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
