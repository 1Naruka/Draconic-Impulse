package com.draconicimpulse.compat.irons;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.entity.DragonVortexEntity;
import com.draconicimpulse.compat.irons.entity.DragonWaveEntity;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;
import com.draconicimpulse.compat.irons.spell.SpellEffects;
import com.draconicimpulse.compat.irons.spell.fire.FireSpells;
import com.draconicimpulse.compat.irons.spell.ice.IceSpells;
import com.draconicimpulse.compat.irons.spell.lightning.LightningSpells;
import com.draconicimpulse.entity.DragonFriendlyFire;
import com.draconicimpulse.entity.DragonMagicBeamEntity;
import com.draconicimpulse.entity.DragonMagicCircleEntity;
import com.draconicimpulse.entity.DragonSacrificeAccess;
import com.draconicimpulse.entity.DragonSpellOrigin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class WildDragonSpellHandler {
    private static final Map<UUID, Long> NEXT_CAST_TIME = new HashMap<>();

    private WildDragonSpellHandler() {
    }

    @SubscribeEvent
    public static void onDragonTick(LivingEvent.LivingTickEvent event) {
        if (!(IafCompat.asDragonObj(event.getEntity()) instanceof TamableAnimal dragon)) {
            return;
        }
        if (!(dragon.level() instanceof ServerLevel level)) {
            return;
        }
        boolean wildEnabled = DraconicImpulseConfig.isWildDragonSpellsEnabled();
        boolean tamedEnabled = DraconicImpulseConfig.isTamedDragonsCastSpellsEnabled();
        if (!wildEnabled && !tamedEnabled) {
            if (!NEXT_CAST_TIME.isEmpty()) {
                NEXT_CAST_TIME.clear();
            }
            return;
        }
        if (((dragon.tickCount + dragon.getId()) % 10) != 0) {
            return;
        }
        boolean tamed = dragon.isTame();
        if ((tamed && !tamedEnabled) || (!tamed && !wildEnabled)) {
            return;
        }
        IafDragon iaf = IafCompat.dragon(dragon);
        if (!dragon.isAlive() || iaf.iaf$isModelDead() || iaf.iaf$isSleeping()) {
            return;
        }
        if (dragon instanceof DragonSacrificeAccess sac && sac.draconicimpulse$isSacrificing()) {
            return;
        }
        if (tamed && (dragon.getControllingPassenger() != null || dragon.isVehicle()
                || dragon.isOrderedToSit() || dragon.isInSittingPose() || iaf.iaf$getCommand() == 1)) {
            return;
        }

        LivingEntity target = dragon.getTarget();
        if (target == null || !target.isAlive() || target.isRemoved() || target.isSpectator()) {
            return;
        }
        if (target instanceof Player player && player.isCreative()) {
            return;
        }
        if (tamed && DragonFriendlyFire.isAlly(dragon, dragon.getOwner(), dragon.getOwnerUUID(), target)) {
            return;
        }

        double distSq = dragon.distanceToSqr(target);
        if (distSq < 16.0D || distSq > 2304.0D || !dragon.hasLineOfSight(target)) {
            return;
        }

        long now = level.getGameTime();
        Long nextAllowed = NEXT_CAST_TIME.get(dragon.getUUID());
        if (nextAllowed != null && now < nextAllowed) {
            return;
        }

        DragonElement element = DragonElement.fromDragon(dragon);
        DragonMagicTier tier = DragonMagicTier.fromDragon(dragon);
        int spellLevel = tier.getSpellLevel();
        float dmgMult = tamed
                ? DraconicImpulseConfig.getDragonSkillDamageMultiplier()
                : DraconicImpulseConfig.getWildDragonSpellDamageMultiplier()
                        * DraconicImpulseConfig.getDragonSkillDamageMultiplier();
        UUID ownerId = tamed ? dragon.getOwnerUUID() : null;
        boolean allowGriefing = tamed
                ? DraconicImpulseConfig.isTamedDragonSpellGriefingEnabled()
                : DraconicImpulseConfig.isWildDragonSpellGriefingEnabled();
        SoundSource soundSource = tamed ? SoundSource.NEUTRAL : SoundSource.HOSTILE;

        if (castAutonomousSpell(level, dragon, ownerId, target, element, tier.getTier(), spellLevel, dmgMult, allowGriefing, soundSource)) {
            long cooldownTicks = Math.max(4, DraconicImpulseConfig.getWildDragonSpellCooldownSeconds()) * 20L;
            NEXT_CAST_TIME.put(dragon.getUUID(), now + cooldownTicks + level.random.nextInt(41));
        }
    }

    @SubscribeEvent
    public static void onDragonDeath(LivingDeathEvent event) {
        if (IafCompat.asDragonObj(event.getEntity()) instanceof TamableAnimal dragon) {
            NEXT_CAST_TIME.remove(dragon.getUUID());
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) {
            NEXT_CAST_TIME.clear();
        }
    }

    private static boolean castAutonomousSpell(
            ServerLevel level,
            TamableAnimal dragon,
            @Nullable UUID ownerId,
            LivingEntity target,
            DragonElement element,
            int tier,
            int spellLevel,
            float dmgMult,
            boolean allowGriefing,
            SoundSource soundSource
    ) {
        Vec3 targetCenter = target.getBoundingBox().getCenter();
        DragonSpellOrigin.CastOrigin cast = DragonSpellOrigin.fromAutonomous(dragon, targetCenter);
        float scale = cast.scale();
        Vec3 spawnPos = cast.spellSpawnPos();
        Vec3 dir = cast.aimDir();
        Vec3 targetGround = target.position();
        RandomSource rand = level.random;

        return switch (element) {
            case FIRE -> castAutonomousFire(level, dragon, ownerId, target, cast, targetCenter, targetGround, scale, tier, spellLevel, dmgMult, allowGriefing, soundSource, rand);
            case ICE -> castAutonomousIce(level, dragon, ownerId, cast, spawnPos, dir, targetGround, scale, tier, spellLevel, dmgMult, allowGriefing, soundSource, rand);
            case LIGHTNING -> castAutonomousLightning(level, dragon, ownerId, target, cast, spawnPos, dir, targetGround, scale, tier, spellLevel, dmgMult, allowGriefing, soundSource, rand);
        };
    }

    private static void spawnWildMouthCircle(ServerLevel level, DragonSpellOrigin.CastOrigin cast, DragonElement element) {
        AbstractPrimitiveDragonSpell.spawnDirectedVerticalCircle(
                level, cast.circlePos(), cast.aimDir(),
                AbstractPrimitiveDragonSpell.toCircleElement(element),
                Math.max(1.0F, 1.25F * cast.scale()), 16
        );
    }

    private static boolean castAutonomousFire(
            ServerLevel level,
            TamableAnimal dragon,
            @Nullable UUID ownerId,
            LivingEntity target,
            DragonSpellOrigin.CastOrigin cast,
            Vec3 targetCenter,
            Vec3 targetGround,
            float scale,
            int tier,
            int spellLevel,
            float dmgMult,
            boolean allowGriefing,
            SoundSource soundSource,
            RandomSource rand
    ) {
        Vec3 spawnPos = cast.spellSpawnPos();
        Vec3 dir = cast.aimDir();
        List<String> pool = new ArrayList<>();
        pool.add("flame_cyclone");
        pool.add("magma_lob");
        if (tier >= 2) pool.add("scorching_barrage");
        if (tier >= 3) {
            pool.add("searing_lance");
            pool.add("flame_vortex");
        }
        if (tier >= 4) {
            pool.add("ember_brand");
            pool.add("volcanic_rain");
        }
        if (tier >= 5) {
            pool.add("thermal_implosion");
            pool.add("cataclysmic_pillar");
        }

        String chosen = pool.get(rand.nextInt(pool.size()));
        UUID dragonId = dragon.getUUID();
        float basePower = (7.0F + spellLevel * 2.5F) * dmgMult;

        if (!"scorching_barrage".equals(chosen)) {
            spawnWildMouthCircle(level, cast, DragonElement.FIRE);
        }

        switch (chosen) {
            case "flame_cyclone" -> {
                Vec3 ahead = spawnPos.add(dir.scale(0.65D * scale));
                double groundY = SpellEffects.findSurfaceY(level, ahead.x, ahead.y, ahead.z, 3, 5);
                boolean hugGround = Math.abs(groundY - ahead.y) <= 4.5D && dir.y < 0.28D;
                Vec3 startPos = hugGround ? new Vec3(ahead.x, groundY, ahead.z) : ahead;
                Vec3 travelDir = hugGround
                        ? (new Vec3(dir.x, 0.0D, dir.z).lengthSqr() > 1.0E-4D ? new Vec3(dir.x, 0.0D, dir.z).normalize() : dir)
                        : dir;
                level.playSound(null, startPos.x, startPos.y, startPos.z, SoundEvents.BLAZE_SHOOT, soundSource, 1.8F, 0.72F);
                FireSpells.add(new FireSpells.FlameCyclone(
                        level, dragonId, ownerId, startPos, travelDir, scale, basePower * 0.42F, spellLevel, hugGround
                ).withGriefing(allowGriefing));
            }
            case "ember_brand" -> {
                double markRadius = 4.6D + 1.3D * scale + 0.3D * spellLevel;
                AbstractPrimitiveDragonSpell.spawnGroundSeal(level, targetGround, DragonMagicCircleEntity.ELEMENT_FIRE, (float) markRadius, 22, -1);
                AbstractPrimitiveDragonSpell.spawnExpandingRing(level, targetGround.add(0.0D, 0.14D, 0.0D), DragonMagicCircleEntity.ELEMENT_FIRE, (float) markRadius, 14, -1);
                level.playSound(null, targetGround.x, targetGround.y + 0.6D, targetGround.z, SoundEvents.FIRECHARGE_USE, soundSource, 2.2F, 0.68F);
                FireSpells.brandArea(level, dragonId, ownerId, targetGround, markRadius, scale, basePower * 1.15F, spellLevel, allowGriefing);
            }
            case "magma_lob" -> {
                level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, SoundEvents.FIRECHARGE_USE, soundSource, 2.2F, 0.6F);
                Vec3 vel = dir.scale(1.45D + 0.12D * scale).add(0.0D, 0.28D, 0.0D);
                FireSpells.add(new FireSpells.MagmaBoulder(
                        level, dragonId, ownerId, spawnPos, vel, scale, basePower * 1.15F, spellLevel
                ).withGriefing(allowGriefing));
            }
            case "scorching_barrage" -> {
                FireSpells.add(new FireSpells.ScorchingBarrage(
                        level, dragonId, ownerId, 2, basePower * 0.62F, spellLevel, target.getUUID(), targetCenter
                ).withGriefing(allowGriefing));
            }
            case "searing_lance" -> {
                level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, SoundEvents.BLAZE_SHOOT, soundSource, 2.2F, 0.6F);
                AbstractPrimitiveDragonSpell.spawnDirectedBeam(
                        level, spawnPos, dir, (float) (30.0D + 6.0D * scale),
                        DragonMagicBeamEntity.ELEMENT_FIRE, DragonMagicBeamEntity.STYLE_RAPID,
                        0.42F + 0.16F * scale, 12, dragon
                );
                FireSpells.add(new FireSpells.SearingLance(
                        level, dragonId, ownerId, spawnPos, dir, scale, basePower * 1.2F, basePower * 0.9F, spellLevel
                ).withGriefing(allowGriefing));
            }
            case "flame_vortex" -> {
                int dur = 90 + spellLevel * 12;
                float baseR = 2.6F + 0.85F * scale;
                float topR = 4.6F + 1.35F * scale;
                float h = 11.0F + 2.8F * scale;
                AbstractPrimitiveDragonSpell.spawnGroundSeal(level, targetGround, DragonMagicCircleEntity.ELEMENT_FIRE, baseR * 1.15F, dur, -1);
                AbstractPrimitiveDragonSpell.spawnVortex(level, targetGround, DragonVortexEntity.ELEMENT_FIRE,
                        DragonVortexEntity.STYLE_FLAME_VORTEX, baseR, topR, h, dur, -1, 0.0F);
                FireSpells.add(new FireSpells.FlameVortex(
                        level, dragonId, ownerId, targetGround, scale, basePower * 0.34F, spellLevel, dur
                ).withGriefing(allowGriefing));
            }
            case "volcanic_rain" -> {
                int dur = 80 + spellLevel * 10;
                AbstractPrimitiveDragonSpell.spawnGroundSeal(level, targetGround, DragonMagicCircleEntity.ELEMENT_FIRE,
                        (float) (8.0D + 2.2D * scale), dur, -1);
                FireSpells.add(new FireSpells.VolcanicRain(
                        level, dragonId, ownerId, targetGround, scale, basePower * 0.95F, spellLevel, dur
                ).withGriefing(allowGriefing));
            }
            case "thermal_implosion" -> {
                FireSpells.add(new FireSpells.ThermalImplosion(
                        level, dragonId, ownerId, targetGround.add(0.0D, 1.15D, 0.0D),
                        scale, tier, basePower * 1.15F, spellLevel
                ).withGriefing(allowGriefing));
            }
            case "cataclysmic_pillar" -> {
                FireSpells.add(new FireSpells.CataclysmicPillar(
                        level, dragonId, ownerId, targetGround, scale, basePower * 0.55F, spellLevel
                ).withGriefing(allowGriefing));
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static boolean castAutonomousIce(
            ServerLevel level,
            TamableAnimal dragon,
            @Nullable UUID ownerId,
            DragonSpellOrigin.CastOrigin cast,
            Vec3 spawnPos,
            Vec3 dir,
            Vec3 targetGround,
            float scale,
            int tier,
            int spellLevel,
            float dmgMult,
            boolean allowGriefing,
            SoundSource soundSource,
            RandomSource rand
    ) {
        spawnWildMouthCircle(level, cast, DragonElement.ICE);
        List<String> pool = new ArrayList<>();
        pool.add("frost_shard_volley");
        pool.add("frost_prison");
        if (tier >= 2) pool.add("glacial_spike");
        if (tier >= 3) {
            pool.add("cryo_lance");
            pool.add("hailstorm_curtain");
        }
        if (tier >= 4) {
            pool.add("glacier_crush");
            pool.add("blizzard_wing");
        }
        if (tier >= 5) pool.add("primordial_avalanche");

        String chosen = pool.get(rand.nextInt(pool.size()));
        UUID dragonId = dragon.getUUID();
        float basePower = (7.0F + spellLevel * 2.5F) * dmgMult;

        switch (chosen) {
            case "frost_shard_volley" -> {
                level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, SoundEvents.GLASS_BREAK, soundSource, 1.8F, 1.25F);
                Vec3 upRef = Math.abs(dir.y) > 0.92D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
                Vec3 right = dir.cross(upRef).normalize();
                for (int i = -2; i <= 2; i++) {
                    Vec3 shardDir = dir.add(right.scale(i * 0.075D)).normalize();
                    IceSpells.add(new IceSpells.FrostShard(
                            level, dragonId, ownerId, spawnPos, shardDir.scale(2.0D + 0.12D * scale), scale, basePower * 0.55F, spellLevel
                    ).withGriefing(allowGriefing));
                }
            }
            case "frost_prison" -> {
                IceSpells.add(new IceSpells.FrostPrison(
                        level, dragonId, ownerId, targetGround, scale, basePower * 1.05F, spellLevel
                ).withGriefing(allowGriefing));
            }
            case "glacial_spike" -> {
                Vec3 horiz = new Vec3(dir.x, 0.0D, dir.z);
                if (horiz.lengthSqr() < 1.0E-4D) {
                    horiz = new Vec3(1.0D, 0.0D, 0.0D);
                } else {
                    horiz = horiz.normalize();
                }
                IceSpells.add(new IceSpells.GlacialSpikeLine(
                        level, dragonId, ownerId, dragon.position().add(horiz.scale(2.5D * scale)), horiz, scale, basePower * 1.1F, spellLevel, 7 + spellLevel
                ).withGriefing(allowGriefing));
            }
            case "cryo_lance" -> {
                level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, SoundEvents.GLASS_BREAK, soundSource, 2.2F, 0.65F);
                AbstractPrimitiveDragonSpell.spawnDirectedBeam(
                        level, spawnPos, dir, (float) (32.0D + 6.0D * scale),
                        DragonMagicBeamEntity.ELEMENT_ICE, DragonMagicBeamEntity.STYLE_RAPID,
                        0.42F + 0.16F * scale, 12, dragon
                );
                IceSpells.add(new IceSpells.CryoLance(
                        level, dragonId, ownerId, spawnPos, dir, scale, basePower * 1.15F, basePower * 0.85F, spellLevel
                ).withGriefing(allowGriefing));
            }
            case "hailstorm_curtain" -> {
                int dur = 80 + spellLevel * 10;
                AbstractPrimitiveDragonSpell.spawnGroundSeal(level, targetGround, DragonMagicCircleEntity.ELEMENT_ICE,
                        (float) (8.0D + 2.2D * scale), dur, -1);
                IceSpells.add(new IceSpells.HailstormCurtain(
                        level, dragonId, ownerId, targetGround, scale, basePower * 0.72F, spellLevel, dur
                ).withGriefing(allowGriefing));
            }
            case "glacier_crush" -> {
                IceSpells.add(new IceSpells.GlacierCrush(
                        level, dragonId, ownerId, targetGround, scale, basePower * 1.45F, spellLevel
                ).withGriefing(allowGriefing));
            }
            case "blizzard_wing" -> {
                int dur = 90 + spellLevel * 10;
                Vec3 chest = AbstractPrimitiveDragonSpell.getDragonChestOrigin(dragon);
                float r = 6.5F + 2.2F * scale;
                AbstractPrimitiveDragonSpell.spawnVortex(level, chest.subtract(0.0D, 2.2D * scale, 0.0D),
                        DragonVortexEntity.ELEMENT_ICE, DragonVortexEntity.STYLE_BLIZZARD_WING,
                        r * 0.72F, r, 5.5F + 1.6F * scale, dur, dragon.getId(), -2.2F * scale);
                IceSpells.add(new IceSpells.BlizzardWing(
                        level, dragonId, ownerId, basePower * 0.36F, spellLevel, dur
                ).withGriefing(allowGriefing));
            }
            case "primordial_avalanche" -> {
                Vec3 horiz = new Vec3(dir.x, 0.0D, dir.z);
                if (horiz.lengthSqr() < 1.0E-4D) {
                    horiz = new Vec3(1.0D, 0.0D, 0.0D);
                } else {
                    horiz = horiz.normalize();
                }
                IceSpells.add(new IceSpells.PrimordialAvalanche(
                        level, dragonId, ownerId, targetGround, horiz, scale, basePower * 1.35F, spellLevel
                ).withGriefing(allowGriefing));
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static boolean castAutonomousLightning(
            ServerLevel level,
            TamableAnimal dragon,
            @Nullable UUID ownerId,
            LivingEntity target,
            DragonSpellOrigin.CastOrigin cast,
            Vec3 spawnPos,
            Vec3 dir,
            Vec3 targetGround,
            float scale,
            int tier,
            int spellLevel,
            float dmgMult,
            boolean allowGriefing,
            SoundSource soundSource,
            RandomSource rand
    ) {
        spawnWildMouthCircle(level, cast, DragonElement.LIGHTNING);
        List<String> pool = new ArrayList<>();
        pool.add("arc_snap");
        pool.add("static_gale");
        if (tier >= 2) pool.add("thunder_spear");
        if (tier >= 3) {
            pool.add("skyfall_bolts");
            pool.add("fulminating_orb");
        }
        if (tier >= 4) pool.add("tempest_cage");
        if (tier >= 5) pool.add("judgment_storm");

        String chosen = pool.get(rand.nextInt(pool.size()));
        UUID dragonId = dragon.getUUID();
        float basePower = (7.0F + spellLevel * 2.5F) * dmgMult;
        Player owner = SpellEffects.resolveOwner(level, ownerId);

        switch (chosen) {
            case "arc_snap" -> {
                Vec3 tc = target.getBoundingBox().getCenter();
                level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, SoundEvents.LIGHTNING_BOLT_IMPACT, soundSource, 2.0F, 1.35F);
                AbstractPrimitiveDragonSpell.spawnLightningBolt(level, spawnPos, tc, 0.20F + 0.07F * scale, 10, 3);
                AbstractPrimitiveDragonSpell.spawnExpandingRing(level, tc, DragonMagicCircleEntity.ELEMENT_LIGHTNING, 2.2F + 0.5F * scale, 10, -1);
                AbstractPrimitiveDragonSpell.spawnSphereDome(level, tc, DragonWaveEntity.ELEMENT_LIGHTNING, 1.1F + 0.25F * scale, 8, false);
                SpellEffects.dealSegmentDamage(
                        level, DragonElement.LIGHTNING, dragonId, ownerId, null, spawnPos, tc, 1.35D + 0.35D * scale, basePower,
                        LightningSpells.lightningDamage(level, dragon, owner), new HashSet<>(), null
                );
            }
            case "static_gale" -> {
                Vec3 chest = AbstractPrimitiveDragonSpell.getDragonChestOrigin(dragon);
                double radius = 7.5D + 2.2D * scale;
                level.playSound(null, chest.x, chest.y, chest.z, SoundEvents.LIGHTNING_BOLT_IMPACT, soundSource, 1.8F, 1.4F);
                AbstractPrimitiveDragonSpell.spawnGustArc(level, chest, dir, DragonWaveEntity.ELEMENT_LIGHTNING,
                        1.7F * scale, (float) (radius * 0.82D), (float) (radius * 0.90D), 15);
                AbstractPrimitiveDragonSpell.spawnExpandingRing(level, chest, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) radius, 16, -1);
                LightningSpells.add(new LightningSpells.StaticGaleWave(
                        level, dragonId, ownerId, scale, radius, basePower, spellLevel
                ).withGriefing(allowGriefing));
            }
            case "thunder_spear" -> {
                level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, SoundEvents.TRIDENT_THUNDER, soundSource, 2.0F, 1.15F);
                LightningSpells.add(new LightningSpells.ThunderSpear(
                        level, dragonId, ownerId, spawnPos, dir, scale, basePower * 1.2F, basePower * 0.85F, spellLevel
                ).withGriefing(allowGriefing));
            }
            case "skyfall_bolts" -> {
                AbstractPrimitiveDragonSpell.spawnGroundSeal(level, targetGround, DragonMagicCircleEntity.ELEMENT_LIGHTNING,
                        (float) (7.5D + 2.0D * scale), 65, -1);
                LightningSpells.add(new LightningSpells.SkyfallBolts(
                        level, dragonId, ownerId, targetGround, scale, basePower * 0.95F, 5 + spellLevel
                ).withGriefing(allowGriefing));
            }
            case "fulminating_orb" -> {
                LightningSpells.add(new LightningSpells.FulminatingOrb(
                        level, dragonId, ownerId, spawnPos.add(dir.scale(0.55D * scale)), dir, scale, basePower * 0.45F, basePower * 1.15F, 65 + spellLevel * 8
                ).withGriefing(allowGriefing));
            }
            case "tempest_cage" -> {
                int dur = 90 + spellLevel * 12;
                float cageR = (float) (5.8D + 1.5D * scale);
                AbstractPrimitiveDragonSpell.spawnGroundSeal(level, targetGround, DragonMagicCircleEntity.ELEMENT_LIGHTNING, cageR * 1.05F, dur, -1);
                AbstractPrimitiveDragonSpell.spawnTempestCage(level, targetGround, cageR, 8.0F + 2.0F * scale, 6, dur);
                LightningSpells.add(new LightningSpells.TempestCage(
                        level, dragonId, ownerId, targetGround, scale, basePower * 0.40F, dur, spellLevel
                ).withGriefing(allowGriefing));
            }
            case "judgment_storm" -> {
                int dur = 90 + spellLevel * 12;
                float r = (float) (9.5D + 2.4D * scale);
                double pillarH = 16.0D + 4.0D * scale;
                AbstractPrimitiveDragonSpell.spawnGroundSeal(level, targetGround, DragonMagicCircleEntity.ELEMENT_LIGHTNING, r, dur, -1);
                AbstractPrimitiveDragonSpell.spawnHelixPillar(level, targetGround, DragonWaveEntity.ELEMENT_LIGHTNING,
                        r * 0.68F, (float) pillarH, 0.0F, -90.0F, dur, -1);
                SpellEffects.dealSegmentDamage(
                        level, DragonElement.LIGHTNING, dragonId, ownerId, null,
                        targetGround.add(0.0D, pillarH, 0.0D), targetGround, 2.2D + 0.7D * scale, basePower,
                        LightningSpells.lightningDamage(level, dragon, owner), new HashSet<>(), null
                );
                LightningSpells.add(new LightningSpells.JudgmentStorm(
                        level, dragonId, ownerId, targetGround, scale, basePower * 1.15F, dur
                ).withGriefing(allowGriefing));
            }
            default -> {
                return false;
            }
        }
        return true;
    }
}
