package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID)
public final class ElementalFlight {
    private static final float LIGHTNING_RAIN_SPEED_MULT = 1.20F;
    private static final float LIGHTNING_THUNDER_SPEED_MULT = 1.25F;
    private static final float LIGHTNING_UNDERGROUND_AGILITY_MULT = 0.86F;
    private static final float ELEMENTAL_DEBUFF_DAMAGE_DIVISOR = 1.5F;
    private static final float ICE_COLD_BIOME_TEMP = 0.15F;
    private static final float FIRE_HOT_BIOME_TEMP = 1.50F;

    private ElementalFlight() {
    }

    public static boolean isIceNetherDebuffActive(TamableAnimal dragon) {
        return IafCompat.dragon(dragon).iaf$getDragonKind() == DragonKind.ICE && dragon.level().dimension() == Level.NETHER;
    }

    public static boolean isLightningUndergroundDebuffActive(TamableAnimal dragon) {
        return IafCompat.dragon(dragon).iaf$getDragonKind() == DragonKind.LIGHTNING
                && !dragon.level().canSeeSky(dragon.blockPosition().above());
    }

    public static float getElementalDamagePenaltyDivisor(TamableAnimal dragon) {
        if (isIceNetherDebuffActive(dragon) || isLightningUndergroundDebuffActive(dragon)) {
            return ELEMENTAL_DEBUFF_DAMAGE_DIVISOR;
        }
        return 1.0F;
    }

    public static float getLightningAgilityMultiplier(TamableAnimal dragon) {
        return isLightningUndergroundDebuffActive(dragon) ? LIGHTNING_UNDERGROUND_AGILITY_MULT : 1.0F;
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        TamableAnimal dragon = resolveAttackingDragon(event.getSource());
        if (dragon == null) {
            return;
        }
        float divisor = getElementalDamagePenaltyDivisor(dragon);
        if (divisor > 1.0F) {
            event.setAmount(event.getAmount() / divisor);
        }
    }

    private static TamableAnimal resolveAttackingDragon(DamageSource source) {
        if (source == null) {
            return null;
        }
        Entity direct = source.getDirectEntity();
        if (IafCompat.asDragonObj(direct) instanceof TamableAnimal dragon) {
            return dragon;
        }
        Entity cause = source.getEntity();
        if (IafCompat.asDragonObj(cause) instanceof TamableAnimal dragon) {
            return dragon;
        }
        if (direct instanceof Projectile projectile && IafCompat.asDragonObj(projectile.getOwner()) instanceof TamableAnimal dragon) {
            return dragon;
        }
        return null;
    }

    public static float getLightningStormSpeedMultiplier(TamableAnimal dragon) {
        if (IafCompat.dragon(dragon).iaf$getDragonKind() != DragonKind.LIGHTNING) {
            return 1.0F;
        }
        if (isLightningUndergroundDebuffActive(dragon)) {
            return LIGHTNING_UNDERGROUND_AGILITY_MULT;
        }
        if (!DraconicImpulseConfig.isElementalFlightAdvantagesEnabled()) {
            return 1.0F;
        }
        Level level = dragon.level();
        if (level.isThundering()) {
            return LIGHTNING_THUNDER_SPEED_MULT;
        }
        BlockPos pos = dragon.blockPosition();
        if (level.isRainingAt(pos) || level.isRainingAt(pos.above(2))) {
            return LIGHTNING_RAIN_SPEED_MULT;
        }
        return 1.0F;
    }

    public static boolean isIceColdGlideActive(TamableAnimal dragon) {
        if (!DraconicImpulseConfig.isElementalFlightAdvantagesEnabled()
                || IafCompat.dragon(dragon).iaf$getDragonKind() != DragonKind.ICE) {
            return false;
        }
        BlockPos pos = dragon.blockPosition();
        Biome biome = dragon.level().getBiome(pos).value();
        return biome.getBaseTemperature() <= ICE_COLD_BIOME_TEMP || biome.coldEnoughToSnow(pos);
    }

    public static boolean isFireThermalLiftActive(TamableAnimal dragon) {
        if (!DraconicImpulseConfig.isElementalFlightAdvantagesEnabled()
                || IafCompat.dragon(dragon).iaf$getDragonKind() != DragonKind.FIRE) {
            return false;
        }
        Level level = dragon.level();
        if (level.dimension() == Level.NETHER) {
            return true;
        }
        Biome biome = level.getBiome(dragon.blockPosition()).value();
        return biome.getBaseTemperature() >= FIRE_HOT_BIOME_TEMP;
    }

    public static float getLevelGlideDecayMultiplier(TamableAnimal dragon) {
        return isIceColdGlideActive(dragon) ? 0.35F : 1.0F;
    }

    public static float getClimbDecayMultiplier(TamableAnimal dragon) {
        return isFireThermalLiftActive(dragon) ? 0.68F : 1.0F;
    }

    public static Vec3 applyElementalFlightVelocity(
            TamableAnimal dragon,
            Vec3 vel,
            Vec3 fwd,
            boolean holdingForward,
            boolean isDiving
    ) {
        if (dragon.onGround()) {
            return vel;
        }

        if (isLightningUndergroundDebuffActive(dragon)) {
            vel = new Vec3(vel.x * 0.94D, vel.y * 0.95D, vel.z * 0.94D);
        }

        if (!DraconicImpulseConfig.isElementalFlightAdvantagesEnabled()) {
            return vel;
        }

        if (isIceColdGlideActive(dragon) && holdingForward && !isDiving && !IafCompat.dragon(dragon).iaf$isGoingDown()) {
            double vx = vel.x;
            double vy = vel.y;
            double vz = vel.z;

            if (vy < 0.0D && vy > -0.35D) {
                vy *= 0.68D;
            }

            double horizSqr = vx * vx + vz * vz;
            if (horizSqr > 0.04D && horizSqr < 3.6D) {
                vx *= 1.035D;
                vz *= 1.035D;
            }
            vel = new Vec3(vx, vy, vz);
        }

        if (isFireThermalLiftActive(dragon)) {
            double vy = vel.y;
            boolean climbing = IafCompat.dragon(dragon).iaf$isGoingUp() || (holdingForward && fwd.y > 0.14D);

            if (climbing && !IafCompat.dragon(dragon).iaf$isGoingDown()) {
                double climbBonus = IafCompat.dragon(dragon).iaf$isGoingUp() ? 0.055D : (0.042D * Mth.clamp((float) fwd.y, 0.15F, 1.0F));
                vy += climbBonus;
            } else if (!isDiving && !IafCompat.dragon(dragon).iaf$isGoingDown()) {
                if (vy < 0.0D) {
                    vy = Math.min(0.0D, vy + 0.028D);
                } else {
                    vy += 0.010D;
                }
            }
            vel = new Vec3(vel.x, vy, vel.z);
        }

        return vel;
    }

    public static void tickClientLightningWingSparks(TamableAnimal dragon) {
        Level level = dragon.level();
        if (!level.isClientSide
                || IafCompat.dragon(dragon).iaf$isModelDead()
                || dragon.onGround()
                || (!IafCompat.dragon(dragon).iaf$isFlying() && !IafCompat.dragon(dragon).iaf$isHovering())) {
            return;
        }

        float stormMult = getLightningStormSpeedMultiplier(dragon);
        if (stormMult <= 1.01F) {
            return;
        }

        boolean thundering = stormMult >= LIGHTNING_THUNDER_SPEED_MULT;
        RandomSource rand = level.random;
        int sparkCount = thundering ? 3 : 2;
        if (!thundering && (dragon.tickCount & 1) != 0) {
            return;
        }

        float scale = Mth.clamp(IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F, 0.45F, 2.8F);
        Vec3 spine = DragonMath.computeSpinePivotPos(dragon, 1.0F);
        Quaternionf bodyQuat = DragonMath.computeDragonBodyQuaternion(dragon, 1.0F, 1.0F, 1.0F);
        Vector3f leftV = new Vector3f(1.0F, 0.0F, 0.0F).rotate(bodyQuat);
        Vector3f upV = new Vector3f(0.0F, 1.0F, 0.0F).rotate(bodyQuat);
        Vector3f fwdV = new Vector3f(0.0F, 0.0F, 1.0F).rotate(bodyQuat);

        Vec3 dragonVel = dragon.getDeltaMovement();
        for (int i = 0; i < sparkCount; i++) {
            float side = (i % 2 == 0) ? 1.0F : -1.0F;
            double span = (0.85D + rand.nextDouble() * 1.95D) * scale * side;
            double wingFwd = (-0.35D + rand.nextDouble() * 0.70D) * scale;
            double wingUp = (0.10D + rand.nextDouble() * 0.55D) * scale;

            double px = spine.x + leftV.x() * span + fwdV.x() * wingFwd + upV.x() * wingUp;
            double py = spine.y + leftV.y() * span + fwdV.y() * wingFwd + upV.y() * wingUp;
            double pz = spine.z + leftV.z() * span + fwdV.z() * wingFwd + upV.z() * wingUp;

            double vx = dragonVel.x * 0.25D + (rand.nextDouble() - 0.5D) * 0.14D;
            double vy = dragonVel.y * 0.25D + (rand.nextDouble() - 0.5D) * 0.14D;
            double vz = dragonVel.z * 0.25D + (rand.nextDouble() - 0.5D) * 0.14D;

            level.addParticle(ParticleTypes.ELECTRIC_SPARK, px, py, pz, vx, vy, vz);
        }
    }

    public static void tickServerElementalComfort(TamableAnimal dragon) {
        if (dragon.level().isClientSide
                || IafCompat.dragon(dragon).iaf$getDragonKind() != DragonKind.FIRE
                || IafCompat.dragon(dragon).iaf$isModelDead()
                || !dragon.isAlive()
                || dragon.getHealth() >= dragon.getMaxHealth()) {
            return;
        }
        if (((dragon.tickCount + dragon.getId()) % 60) != 0) {
            return;
        }
        if (dragon.isInLava() || isNearLava(dragon)) {
            dragon.heal(1.0F);
        }
    }

    private static boolean isNearLava(TamableAnimal dragon) {
        Level level = dragon.level();
        BlockPos origin = dragon.blockPosition();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        for (int dx = -4; dx <= 4; dx += 2) {
            for (int dz = -4; dz <= 4; dz += 2) {
                for (int dy = -2; dy <= 1; dy++) {
                    cursor.set(ox + dx, oy + dy, oz + dz);
                    if (level.getFluidState(cursor).is(FluidTags.LAVA)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
