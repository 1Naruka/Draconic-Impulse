package com.draconicimpulse.compat.irons.spell.fire;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.compat.irons.entity.DragonVortexEntity;
import com.draconicimpulse.compat.irons.entity.DragonWaveEntity;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

@AutoSpellConfig
public class ThermalUpdraftSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "thermal_updraft");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.UNCOMMON)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(10)
            .setAllowCrafting(false)
            .build();

    public ThermalUpdraftSpell() {
        this.baseManaCost = 45;
        this.manaCostPerLevel = 8;
        this.baseSpellPower = 9;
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
        return DragonElement.FIRE;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.ENDER_DRAGON_FLAP);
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
                Vec3 center = getDragonChestOrigin(dragon);
                Vec3[] wings = getDragonWingOrigins(dragon);

                Vec3 vel = dragon.getDeltaMovement();
                double launchY = Math.max(vel.y, 0.0D) + 1.15D + 0.14D * scale + 0.06D * spellLevel;
                dragon.setDeltaMovement(vel.x * 1.15D, Math.min(launchY, 2.2D), vel.z * 1.15D);
                dragon.hurtMarked = true;
                dragon.fallDistance = 0.0F;
                if (!IafCompat.dragon(dragon).iaf$isFlying()) {
                    IafCompat.dragon(dragon).iaf$setFlying(true);
                }

                serverLevel.playSound(null, center.x, center.y, center.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 2.4F, 0.65F);

                for (Vec3 wingPos : wings) {
                    sendDraconicParticles(serverLevel, ParticleHelper.FIRE, wingPos.x, wingPos.y, wingPos.z, (int) (10 + 4 * scale), 0.65D * scale, 0.35D * scale, 0.65D * scale, 0.14D);
                    sendDraconicParticles(serverLevel, ParticleHelper.FIERY_SPARKS, wingPos.x, wingPos.y, wingPos.z, (int) (8 + 3 * scale), 0.65D * scale, 0.35D * scale, 0.65D * scale, 0.18D);
                }

                double radius = 4.6D + 1.6D * scale;
                double depth = 12.0D + 3.0D * scale;
                Vec3 columnBase = center.subtract(0.0D, depth * 0.58D, 0.0D);
                spawnVortex(
                        serverLevel, columnBase,
                        DragonVortexEntity.ELEMENT_FIRE, DragonVortexEntity.STYLE_THERMAL_UPDRAFT,
                        (float) (radius * 0.85D), (float) (radius * 0.62D), (float) (depth * 0.78D),
                        34, -1, 0.0F
                );
                spawnExpandingRing(serverLevel, center.subtract(0.0D, 0.6D * scale, 0.0D),
                        DragonMagicCircleEntity.ELEMENT_FIRE, (float) (radius * 1.15D), 16, -1);
                spawnMultiRingPillar(serverLevel, columnBase, DragonMagicCircleEntity.ELEMENT_FIRE,
                        (float) (radius * 0.72D), (float) (depth * 0.72D), 26, -1);
                spawnDragonCocoon(serverLevel, center, DragonWaveEntity.ELEMENT_FIRE,
                        1.75F * scale, 3.8F * scale, 22, dragon.getId());

                for (int layer = 0; layer < 4; layer++) {
                    double y = center.y - (depth * layer) / 4.0D;
                    double r = radius * (0.45D + 0.50D * (layer / 4.0D));
                    int pts = 8;
                    for (int p = 0; p < pts; p++) {
                        double angle = (Mth.TWO_PI * p) / pts + layer * 0.45D;
                        double px = center.x + Math.cos(angle) * r;
                        double pz = center.z + Math.sin(angle) * r;
                        sendDraconicParticles(serverLevel, (p & 1) == 0 ? ParticleHelper.FIRE : ParticleHelper.EMBERS, px, y, pz, 2, 0.22D, 0.30D, 0.22D, 0.10D);
                    }
                }

                AABB belowBox = new AABB(
                        center.x - radius, center.y - depth, center.z - radius,
                        center.x + radius, center.y + 1.5D, center.z + radius
                );
                float damage = getDamage(spellLevel, player);
                for (LivingEntity target : serverLevel.getEntitiesOfClass(LivingEntity.class, belowBox)) {
                    if (!isValidDragonSpellTarget(dragon, player, target)) {
                        continue;
                    }
                    Vec3 tc = target.getBoundingBox().getCenter();
                    double dx = tc.x - center.x;
                    double dz = tc.z - center.z;
                    if (dx * dx + dz * dz > radius * radius) {
                        continue;
                    }
                    target.hurt(getDamageSource(dragon, player), damage);
                    target.setSecondsOnFire(5 + spellLevel);
                    Vec3 horiz = new Vec3(dx, 0.0D, dz);
                    if (horiz.lengthSqr() < 1.0E-4D) {
                        horiz = new Vec3(1.0D, 0.0D, 0.0D);
                    } else {
                        horiz = horiz.normalize();
                    }
                    double push = 1.05D + 0.2D * scale;
                    target.push(horiz.x * push, -0.35D, horiz.z * push);
                    target.hurtMarked = true;
                }
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
