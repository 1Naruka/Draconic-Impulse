package com.draconicimpulse.compat.irons.spell.ice;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;
import com.draconicimpulse.compat.irons.spell.SpellEffects;
import com.draconicimpulse.compat.irons.spell.SpellVfx;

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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

@AutoSpellConfig
public class GlacialSpikeSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "glacial_spike");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.UNCOMMON)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(9)
            .setAllowCrafting(false)
            .build();

    public GlacialSpikeSpell() {
        this.baseManaCost = 45;
        this.manaCostPerLevel = 8;
        this.baseSpellPower = 10;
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
        return Optional.of(SoundEvents.AMETHYST_CLUSTER_BREAK);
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

                Vec3 ahead = dragon.position().add(horizDir.scale(2.2D + 1.2D * scale));
                double groundY = SpellEffects.findSurfaceY(serverLevel, ahead.x, ahead.y, ahead.z, 6, 36);
                Vec3 startPos = new Vec3(ahead.x, groundY, ahead.z);
                int totalPillars = 7 + spellLevel;

                var cast = getDragonCastOrigin(dragon, player);
                spawnMouthCastCircle(serverLevel, dragon, player, DragonElement.ICE, 0.95F, 12, true);
                SpellVfx.castFlash(serverLevel, cast.spellSpawnPos(), DragonElement.ICE, scale);

                IceSpells.add(new IceSpells.GlacialSpikeLine(
                        serverLevel, dragon.getUUID(), player.getUUID(), startPos, horizDir,
                        scale, getDamage(spellLevel, player), spellLevel, totalPillars
                ));
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
