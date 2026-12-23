package com.draconicimpulse.compat.irons.spell.fire;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.DragonMagicTier;
import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;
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
public class ThermalImplosionSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "thermal_implosion");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.LEGENDARY)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(22)
            .setAllowCrafting(false)
            .build();

    public ThermalImplosionSpell() {
        this.baseManaCost = 120;
        this.manaCostPerLevel = 18;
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
        return 5;
    }

    @Override
    public DragonElement getRequiredElement() {
        return DragonElement.FIRE;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.FIRECHARGE_USE);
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
                int tier = DragonMagicTier.fromDragon(dragon).getTier();
                float stageMult = 0.85F + tier * 0.12F;
                double maxRange = 36.0D + 6.0D * scale;
                Vec3 focus = resolveFocus(serverLevel, dragon, player, maxRange);

                spawnMouthCastCircle(serverLevel, dragon, player, DragonElement.FIRE, 1.15F, 14, true);
                SpellVfx.castFlash(serverLevel, getDragonMouthOrigin(dragon, player), DragonElement.FIRE, scale);

                FireSpells.add(new FireSpells.ThermalImplosion(
                        serverLevel, dragon.getUUID(), player.getUUID(),
                        focus, scale, tier, getDamage(spellLevel, player) * stageMult, spellLevel
                ));
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }

    private static Vec3 resolveFocus(ServerLevel level, TamableAnimal dragon, Player player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        List<LivingEntity> aimed = findTargetsAlongDragonBeam(level, dragon, player, eye, look, range, 1.35D);
        LivingEntity closest = null;
        double bestDistSq = Double.MAX_VALUE;
        for (LivingEntity target : aimed) {
            double dSq = target.distanceToSqr(eye);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                closest = target;
            }
        }
        if (closest != null) {
            return closest.getBoundingBox().getCenter();
        }
        return findAimedGroundTarget(level, player, range, true).add(0.0D, 1.15D, 0.0D);
    }
}
