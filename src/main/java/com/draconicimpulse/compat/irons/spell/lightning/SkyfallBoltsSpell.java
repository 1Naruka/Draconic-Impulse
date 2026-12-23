package com.draconicimpulse.compat.irons.spell.lightning;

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
public class SkyfallBoltsSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "skyfall_bolts");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.RARE)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(13)
            .setAllowCrafting(false)
            .build();

    public SkyfallBoltsSpell() {
        this.baseManaCost = 75;
        this.manaCostPerLevel = 10;
        this.baseSpellPower = 11;
        this.spellPowerPerLevel = 3;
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
        return 3;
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
                Vec3 target = findAimedGroundTarget(serverLevel, player, 48.0D + 8.0D * scale, true);
                Vec3 look = player.getLookAngle();
                Vec3 horizDir = new Vec3(look.x, 0.0D, look.z);
                horizDir = horizDir.lengthSqr() > 1.0E-4D ? horizDir.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
                int totalSteps = 4 + spellLevel;
                float damage = getDamage(spellLevel, player);

                serverLevel.playSound(null, target.x, target.y + 8.0D, target.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 2.8F, 0.9F);
                spawnMouthCastCircle(serverLevel, dragon, player, DragonElement.LIGHTNING, 0.95F, 12, true);
                SpellVfx.castFlash(serverLevel, getDragonMouthOrigin(dragon, player), DragonElement.LIGHTNING, scale);
                spawnGroundSeal(serverLevel, target, DragonMagicCircleEntity.ELEMENT_LIGHTNING,
                        (float) (3.4D + 1.0D * scale), 18, -1);

                LightningSpells.add(new LightningSpells.SkyfallBolts(
                        serverLevel, dragon.getUUID(), player.getUUID(), target, horizDir, scale, damage, totalSteps
                ));
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
