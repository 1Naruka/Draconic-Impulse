package com.draconicimpulse.compat.irons.spell.fire;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;
import com.draconicimpulse.compat.irons.spell.SpellVfx;
import com.draconicimpulse.entity.DragonMagicBeamEntity;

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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

@AutoSpellConfig
public class SearingLanceSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "searing_lance");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.RARE)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(14)
            .setAllowCrafting(false)
            .build();

    public SearingLanceSpell() {
        this.baseManaCost = 75;
        this.manaCostPerLevel = 12;
        this.baseSpellPower = 13;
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
        return DragonElement.FIRE;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.TRIDENT_THUNDER);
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
                var cast = getDragonCastOrigin(dragon, player);
                float scale = cast.scale();
                Vec3 spawnPos = cast.spellSpawnPos();
                Vec3 dir = cast.aimDir();
                float pierceDmg = getDamage(spellLevel, player);
                float endBlastDmg = pierceDmg * 1.15F;

                spawnMouthCastCircle(serverLevel, dragon, player, DragonElement.FIRE, 1.05F, 12, true);
                float beamMaxRange = (float) (46.0D + 8.0D * scale + spellLevel * 3.0D);
                spawnDirectedBeam(serverLevel, spawnPos, dir, beamMaxRange,
                        DragonMagicBeamEntity.ELEMENT_FIRE, DragonMagicBeamEntity.STYLE_RAPID,
                        0.22F + 0.10F * scale, 11, player);
                sendDraconicParticles(serverLevel, ParticleTypes.FLASH, spawnPos.x, spawnPos.y, spawnPos.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                SpellVfx.castFlash(serverLevel, spawnPos, DragonElement.FIRE, scale);

                FireSpells.add(new FireSpells.SearingLance(
                        serverLevel, dragon.getUUID(), player.getUUID(), spawnPos, dir, scale, pierceDmg, endBlastDmg, spellLevel
                ));
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
