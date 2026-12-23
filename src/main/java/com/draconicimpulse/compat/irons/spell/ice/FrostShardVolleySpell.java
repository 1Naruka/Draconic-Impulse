package com.draconicimpulse.compat.irons.spell.ice;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

@AutoSpellConfig
public class FrostShardVolleySpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "frost_shard_volley");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.COMMON)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(4)
            .setAllowCrafting(false)
            .build();

    public FrostShardVolleySpell() {
        this.baseManaCost = 25;
        this.manaCostPerLevel = 5;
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
        return DragonElement.ICE;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.GLASS_BREAK);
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
                var cast = getDragonCastOrigin(dragon, player);
                float scale = cast.scale();
                Vec3 spawnPos = cast.spellSpawnPos();
                Vec3 dir = cast.aimDir();

                Vec3 upRef = Math.abs(dir.y) > 0.92D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
                Vec3 right = dir.cross(upRef).normalize();
                Vec3 up = right.cross(dir).normalize();

                int shardCount = 5 + Math.min(4, spellLevel);
                double maxFanRad = Math.toRadians(22.0D);
                double speed = 2.15D + 0.18D * scale;
                float damage = getDamage(spellLevel, player);

                serverLevel.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, SoundEvents.SNOW_GOLEM_SHOOT, SoundSource.PLAYERS, 2.0F, 0.65F);
                spawnMouthCastCircle(serverLevel, dragon, player, DragonElement.ICE, 0.95F, 12, true);
                SpellVfx.castFlash(serverLevel, spawnPos, DragonElement.ICE, scale);

                for (int i = 0; i < shardCount; i++) {
                    double frac = shardCount == 1 ? 0.0D : ((double) i / (shardCount - 1)) * 2.0D - 1.0D;
                    double yawOffset = frac * maxFanRad;
                    double pitchOffset = ((i % 2 == 0) ? 0.035D : -0.035D) * (1.0D - Math.abs(frac) * 0.4D);

                    Vec3 shardDir = dir
                            .add(right.scale(Math.tan(yawOffset)))
                            .add(up.scale(pitchOffset))
                            .normalize();

                    IceSpells.add(new IceSpells.FrostShard(
                            serverLevel, dragon.getUUID(), player.getUUID(), spawnPos, shardDir.scale(speed),
                            scale, damage, spellLevel
                    ));
                }
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
