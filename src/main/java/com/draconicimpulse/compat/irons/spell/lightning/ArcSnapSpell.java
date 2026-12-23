package com.draconicimpulse.compat.irons.spell.lightning;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.compat.irons.entity.DragonWaveEntity;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;
import com.draconicimpulse.compat.irons.spell.SpellEffects;
import com.draconicimpulse.compat.irons.spell.SpellVfx;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@AutoSpellConfig
public class ArcSnapSpell extends AbstractPrimitiveDragonSpell {
    public static final ResourceLocation SPELL_ID =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "arc_snap");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.COMMON)
            .setSchoolResource(PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(4)
            .setAllowCrafting(false)
            .build();

    public ArcSnapSpell() {
        this.baseManaCost = 25;
        this.manaCostPerLevel = 5;
        this.baseSpellPower = 7;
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
        return Optional.of(SoundEvents.LIGHTNING_BOLT_IMPACT);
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
                var cast = getDragonCastOrigin(dragon, player);
                float scale = cast.scale();
                Vec3 spawnPos = cast.spellSpawnPos();
                Vec3 dir = cast.aimDir();
                double range = 24.0D + 5.0D * scale + spellLevel * 2.5D;
                double beamRadius = 2.4D + 0.8D * scale;
                float baseDamage = getDamage(spellLevel, player) * LightningSpells.overchargeMultiplier(dragon.getUUID());

                List<LivingEntity> beamHits = findTargetsAlongDragonBeam(serverLevel, dragon, player, spawnPos, dir, range, beamRadius);
                beamHits.sort(Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().distanceToSqr(spawnPos)));

                serverLevel.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 2.0F, 1.35F);
                spawnMouthCastCircle(serverLevel, dragon, player, DragonElement.LIGHTNING, 0.90F, 10, true);
                SpellVfx.castFlash(serverLevel, spawnPos, DragonElement.LIGHTNING, scale);

                if (beamHits.isEmpty()) {
                    Vec3 rawEnd = spawnPos.add(dir.scale(range));
                    BlockHitResult blockHit = serverLevel.clip(new ClipContext(spawnPos, rawEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                    Vec3 missEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : rawEnd;
                    spawnLightningBolt(serverLevel, spawnPos, missEnd, 0.20F + 0.08F * scale, 9, 3);
                    LightningSpells.drawArc(serverLevel, spawnPos, missEnd, 0.65D, 7, false);
                } else {
                    DamageSource source = LightningSpells.lightningDamage(serverLevel, dragon, player);
                    Set<UUID> hitSet = new HashSet<>();
                    int maxChains = 3 + spellLevel;
                    double chainRadius = 7.5D + 2.0D * scale;

                    LivingEntity current = beamHits.get(0);
                    Vec3 arcFrom = spawnPos;
                    float currentDamage = baseDamage;

                    for (int hop = 0; hop < maxChains && current != null; hop++) {
                        Vec3 tc = current.getBoundingBox().getCenter();
                        float snapThickness = hop == 0 ? (0.22F + 0.08F * scale) : (0.14F + 0.05F * scale);
                        double arcRadius = hop == 0 ? (1.35D + 0.35D * scale) : (0.95D + 0.25D * scale);
                        spawnLightningBolt(serverLevel, arcFrom, tc, snapThickness, hop == 0 ? 10 : 8, hop == 0 ? 3 : 2);
                        if (hop == 0) {
                            spawnExpandingRing(serverLevel, tc, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) (2.2D + 0.55D * scale), 10, -1);
                            spawnSphereDome(serverLevel, tc, DragonWaveEntity.ELEMENT_LIGHTNING, 1.1F + 0.25F * scale, 8, false);
                        }
                        if (hitSet.add(current.getUUID())) {
                            current.hurt(source, currentDamage);
                            current.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 18, 2));
                        }
                        SpellEffects.dealSegmentDamage(
                                serverLevel, dragon.getUUID(), player.getUUID(), null,
                                arcFrom, tc, arcRadius, currentDamage * 0.85F, source, hitSet,
                                mid -> {
                                    mid.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 16, 1));
                                    Vec3 mc = mid.getBoundingBox().getCenter();
                                    sendDraconicParticles(serverLevel, ParticleHelper.ELECTRIC_SPARKS, mc.x, mc.y, mc.z, 6, 0.3D, 0.35D, 0.3D, 0.16D);
                                }
                        );
                        sendDraconicParticles(serverLevel, ParticleHelper.ELECTRICITY, tc.x, tc.y, tc.z, 8, 0.35D, 0.4D, 0.35D, 0.16D);
                        sendDraconicParticles(serverLevel, SpellVfx.VIOLET_SPARKS, tc.x, tc.y, tc.z, 6, 0.35D, 0.4D, 0.35D, 0.18D);

                        arcFrom = tc;
                        currentDamage *= 0.86F;

                        AABB search = new AABB(tc, tc).inflate(chainRadius);
                        LivingEntity next = null;
                        double bestDistSq = chainRadius * chainRadius;
                        for (LivingEntity candidate : serverLevel.getEntitiesOfClass(LivingEntity.class, search)) {
                            if (hitSet.contains(candidate.getUUID()) || !isValidDragonSpellTarget(dragon, player, candidate)) {
                                continue;
                            }
                            double dSq = candidate.getBoundingBox().getCenter().distanceToSqr(tc);
                            if (dSq < bestDistSq) {
                                bestDistSq = dSq;
                                next = candidate;
                            }
                        }
                        current = next;
                    }
                }
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
