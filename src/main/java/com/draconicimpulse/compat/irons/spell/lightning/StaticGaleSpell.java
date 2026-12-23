package com.draconicimpulse.compat.irons.spell.lightning;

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
public class StaticGaleSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "static_gale");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.COMMON)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(6)
            .setAllowCrafting(false)
            .build();

    public StaticGaleSpell() {
        this.baseManaCost = 30;
        this.manaCostPerLevel = 6;
        this.baseSpellPower = 6;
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
        return 1;
    }

    @Override
    public DragonElement getRequiredElement() {
        return DragonElement.LIGHTNING;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.ENDER_DRAGON_FLAP);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(getDamage(spellLevel, caster), 1)),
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
                Vec3 chest = getDragonChestOrigin(dragon);
                Vec3[] wings = getDragonWingOrigins(dragon);
                double radius = 8.0D + 2.6D * scale + spellLevel * 0.7D;
                float damage = getDamage(spellLevel, player);

                serverLevel.playSound(null, chest.x, chest.y, chest.z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 2.2F, 1.3F);
                serverLevel.playSound(null, chest.x, chest.y, chest.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.8F, 1.45F);

                Vec3 dir = player.getLookAngle().normalize();
                Vec3 upRef = Math.abs(dir.y) > 0.92D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
                Vec3 right = dir.cross(upRef).normalize();
                spawnGustArc(serverLevel, chest, dir, DragonWaveEntity.ELEMENT_LIGHTNING,
                        1.8F * scale, (float) (radius * 0.85D), (float) (radius * 0.92D), 15);
                spawnGustArc(serverLevel, chest, dir.scale(0.35D).add(right.scale(0.94D)).normalize(), DragonWaveEntity.ELEMENT_LIGHTNING,
                        1.5F * scale, (float) (radius * 0.72D), (float) (radius * 0.82D), 14);
                spawnGustArc(serverLevel, chest, dir.scale(0.35D).subtract(right.scale(0.94D)).normalize(), DragonWaveEntity.ELEMENT_LIGHTNING,
                        1.5F * scale, (float) (radius * 0.72D), (float) (radius * 0.82D), 14);
                spawnExpandingRing(serverLevel, chest, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) radius, 16, -1);
                spawnLightningBolt(serverLevel, wings[0], wings[1], 0.14F + 0.05F * scale, 10, 2);

                for (Vec3 wing : wings) {
                    SpellVfx.castFlash(serverLevel, wing, DragonElement.LIGHTNING, scale * 1.15F);
                }

                LightningSpells.add(new LightningSpells.StaticGaleWave(
                        serverLevel, dragon.getUUID(), player.getUUID(), scale, radius, damage, spellLevel
                ));
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
