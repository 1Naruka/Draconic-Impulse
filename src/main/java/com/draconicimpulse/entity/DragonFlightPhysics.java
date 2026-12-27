package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.client.ShoulderSurfingCompat;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.network.C2SAerialSprintPacket;
import com.draconicimpulse.network.C2SBarrelRollPacket;
import com.draconicimpulse.network.C2SFlightOrientationPacket;
import com.draconicimpulse.network.ModNetworking;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class DragonFlightPhysics {
    public static final float MAX_BANK_ANGLE = 38.0F;
    private static final float BANK_SENSITIVITY = 3.8F;
    private static final float BANK_LERP_AIR = 0.18F;
    private static final float BANK_LERP_GROUND = 0.28F;

    public static final float ZERO_INPUT_EPSILON = 0.01F;
    public static final float FORWARD_INPUT_THRESHOLD = 0.05F;
    private static final float DIVE_PITCH_THRESHOLD = 14.0F;
    private static final float DIVE_MAX_PITCH = 70.0F;
    private static final float CLIMB_PITCH_THRESHOLD = -14.0F;
    private static final float CLIMB_MAX_PITCH = -70.0F;
    private static final float DIVE_GAIN_RATE = 0.048F;
    private static final float LEVEL_DECAY_FLAT = 0.0028F;
    private static final float LEVEL_DECAY_DRAG = 0.0040F;
    private static final float CLIMB_DECAY_BASE = 0.012F;
    private static final float CLIMB_DECAY_EXTRA = 0.026F;
    private static final float GROUND_DECAY_LERP = 0.24F;
    private static final float SPRINT_BASE_SPEED_BOOST = 0.52F;
    private static final float DIVE_EXTRA_SPEED_BOOST = 1.15F;
    private static final double SPRINT_BASE_THRUST = 0.16D;
    private static final double DIRECT_THRUST_MAX = 0.40D;
    private static final double DIVE_GRAVITY_ASSIST = 0.11D;
    private static final double MAX_FLIGHT_SPEED = 3.0D;
    private static final float CLIMB_PULLUP_BOOST = 0.58F;
    private static final float INTENSITY_LERP = 0.18F;

    private static final int ROLL_DURATION = 20;
    private static final int ROLL_COOLDOWN = 32;
    private static final int ROLL_IMPULSE_TICKS = 8;
    private static final byte ROLL_LEFT = 16;
    private static final byte ROLL_RIGHT = 32;

    private final Quaternionf flightQuat = new Quaternionf();
    private final Quaternionf prevFlightQuat = new Quaternionf();
    private final Quaternionf bodyQuat = new Quaternionf();
    private final Quaternionf prevBodyQuat = new Quaternionf();
    private final Quaternionf lastSentFlight = new Quaternionf(0.0F, 0.0F, 0.0F, 0.0F);
    private boolean freeFlightInitialized = false;
    private boolean freeFlightActive = false;
    private float freeFlightBlend = 0.0F;
    private float prevFreeFlightBlend = 0.0F;
    private float mouseYawAccum = 0.0F;
    private float mousePitchAccum = 0.0F;
    private float tickMousePitchRate = 0.0F;
    private int mouseIdleTicks = 20;

    private float bankAngle = 0.0F;
    private float prevBankAngle = 0.0F;
    private float lastYawDelta = 0.0F;

    private double realSpeed = 0.0D;
    private double realHorizSpeed = 0.0D;
    private double realDy = 0.0D;

    private boolean aerialSprint = false;
    private boolean lastSyncedAerialSprint = false;
    private float boostFactor = 0.0F;
    private float prevBoostFactor = 0.0F;
    private float diveMomentum = 0.0F;
    private boolean isDiving = false;
    private float speedIntensity = 0.0F;
    private float prevSpeedIntensity = 0.0F;

    private int rollTicks = 0;
    private int rollCooldown = 0;
    private int rollDir = 1;
    private int lastRollFlags;
    private float rollAngle = 0.0F;
    private float prevRollAngle = 0.0F;

    public HitResult computeAlignedRiderBreathAim(TamableAnimal self, Entity rider, double distance, float partialTicks) {
        if (rider instanceof Player && !IafCompat.dragon(self).iaf$isModelDead()) {
            double range = DragonBreathMath.getBreathRange(self);
            Vec3 start = DragonMath.computeFirstPersonCameraPos(self, partialTicks);
            Vec3 look = this.freeFlightActive
                    ? this.getFlightForward(partialTicks)
                    : rider.getViewVector(partialTicks);
            Vec3 maxEnd = start.add(look.x * range, look.y * range, look.z * range);
            BlockHitResult blockHit = self.level().clip(
                    new ClipContext(start, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, self)
            );
            Vec3 traceEnd = blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getLocation() : maxEnd;
            AABB search = new AABB(start, traceEnd).inflate(1.25D);
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                    self.level(), self, start, traceEnd, search,
                    e -> e instanceof LivingEntity le && le.isAlive()
                            && e != self && !self.hasPassenger(e) && e.getRootVehicle() != self
                            && !DragonFriendlyFire.isProtectedAlly(self, self.getOwner(), self.getOwnerUUID(), le),
                    0.55F
            );
            if (entityHit != null && start.distanceToSqr(entityHit.getLocation()) <= start.distanceToSqr(traceEnd)) {
                return entityHit;
            }
            return blockHit;
        }
        return null;
    }

    public boolean syncDragonPitchInFreeFlight(TamableAnimal self) {
        if (this.freeFlightActive) {
            Vector3f bodyFwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(this.bodyQuat);
            float derivedPitch = Mth.clamp(
                    (float) (-Math.asin(Mth.clamp(bodyFwd.y(), -1.0F, 1.0F)) * Mth.RAD_TO_DEG),
                    -60.0F,
                    40.0F
            );
            IafCompat.dragon(self).iaf$setDragonPitch(Mth.lerp(0.35F, IafCompat.dragon(self).iaf$getDragonPitch(), derivedPitch));
            return true;
        }
        return false;
    }

    public void updateRealVelocity(TamableAnimal self) {
        double dx = self.getX() - self.xo;
        double dy = self.getY() - self.yo;
        double dz = self.getZ() - self.zo;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        double speed = Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (speed > 10.0D) {
            this.realSpeed = 0.0D;
            this.realHorizSpeed = 0.0D;
            this.realDy = 0.0D;
        } else {
            this.realSpeed = speed;
            this.realHorizSpeed = horiz;
            this.realDy = dy;
        }
    }

    public void handoffFreeFlightToWater(TamableAnimal self, Player rider) {
        if (this.freeFlightActive || this.freeFlightBlend > 0.002F) {
            Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(this.flightQuat);
            double horiz = Math.sqrt(fwd.x() * fwd.x() + fwd.z() * fwd.z());
            float targetPitch = Mth.clamp(
                    (float) (-Math.asin(Mth.clamp(fwd.y(), -1.0F, 1.0F)) * Mth.RAD_TO_DEG),
                    -75.0F,
                    75.0F
            );
            if (horiz > 0.08D) {
                float targetYaw = (float) (Mth.atan2(-fwd.x(), fwd.z()) * Mth.RAD_TO_DEG);
                if (rider != null) {
                    float yawDiff = Mth.wrapDegrees(targetYaw - rider.getYRot());
                    rider.setYRot(rider.getYRot() + yawDiff);
                    rider.yRotO += yawDiff;
                }
                self.setYRot(self.yRotO + Mth.wrapDegrees(targetYaw - self.yRotO));
                self.yBodyRot = self.yBodyRotO + Mth.wrapDegrees(targetYaw - self.yBodyRotO);
                self.yHeadRot = self.yHeadRotO + Mth.wrapDegrees(targetYaw - self.yHeadRotO);
            }
            if (rider != null) {
                rider.setXRot(targetPitch);
                rider.xRotO = targetPitch;
            }
            IafCompat.dragon(self).iaf$setDragonPitch(Mth.clamp(targetPitch * 0.80F, -55.0F, 55.0F));
            this.freeFlightActive = false;
            this.freeFlightInitialized = false;
            this.freeFlightBlend = 0.0F;
            this.prevFreeFlightBlend = 0.0F;
            this.flightQuat.identity();
            this.prevFlightQuat.identity();
            this.bodyQuat.identity();
            this.prevBodyQuat.identity();
        }
        this.aerialSprint = false;
        this.isDiving = false;
        this.rollTicks = 0;
        this.rollAngle = 0.0F;
        this.prevRollAngle = 0.0F;
    }

    public void levelOutDownwardPitchForWaterSurface(TamableAnimal self, Player rider) {
        if (this.freeFlightActive && this.freeFlightInitialized) {
            Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(this.flightQuat);
            if (fwd.y() < -0.05F) {
                Quaternionf levelTarget = computeLevelTargetQuat(this.flightQuat, rider != null ? rider.getYRot() : self.yBodyRot);
                this.flightQuat.slerp(levelTarget, 0.40F).normalize();
                this.bodyQuat.slerp(levelTarget, 0.42F).normalize();
                if (rider != null) {
                    syncRiderAnglesFromQuat(rider, this.flightQuat);
                }
            }
        }
        if (IafCompat.dragon(self).iaf$getDragonPitch() > 4.0F) {
            IafCompat.dragon(self).iaf$setDragonPitch(Mth.lerp(0.35F, IafCompat.dragon(self).iaf$getDragonPitch(), 0.0F));
        }
    }

    private static void applyMouseDeltaToQuat(Quaternionf q, float deltaYawDeg, float deltaPitchDeg) {
        float pitchRad = deltaPitchDeg * Mth.DEG_TO_RAD;
        float yawRad = deltaYawDeg * Mth.DEG_TO_RAD;

        if (Math.abs(pitchRad) > 1.0E-6F) {
            q.rotateX(pitchRad);
        }

        if (Math.abs(yawRad) > 1.0E-6F) {
            Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(q);
            Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(q);

            float uprightWeight = DragonMath.smoothstep((up.y() - 0.25F) / 0.55F);
            float poleSafety = DragonMath.smoothstep((0.88F - Math.abs(fwd.y())) / 0.30F);
            float worldYawWeight = uprightWeight * poleSafety;

            if (worldYawWeight > 0.001F) {
                q.rotateLocalY(-yawRad * worldYawWeight);
            }
            float localYawWeight = 1.0F - worldYawWeight;
            if (localYawWeight > 0.001F) {
                q.rotateY(-yawRad * localYawWeight);
            }
        }

        q.normalize();
    }

    private static Quaternionf computeLevelTargetQuat(Quaternionf current, float fallbackYawDeg) {
        Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(current);
        Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(current);
        float fwdHoriz = Mth.sqrt(fwd.x() * fwd.x() + fwd.z() * fwd.z());
        float fwdWeight = DragonMath.smoothstep(0.18F, 0.50F, fwdHoriz);
        float upSign = fwd.y() >= 0.0F ? -1.0F : 1.0F;
        float upHoriz = Mth.sqrt(up.x() * up.x() + up.z() * up.z());

        float hx = 0.0F;
        float hz = 0.0F;
        if (fwdHoriz > 1.0E-4F) {
            hx += (fwd.x() / fwdHoriz) * fwdWeight;
            hz += (fwd.z() / fwdHoriz) * fwdWeight;
        }
        if (upHoriz > 1.0E-4F) {
            float upWeight = 1.0F - fwdWeight;
            hx += (up.x() * upSign / upHoriz) * upWeight;
            hz += (up.z() * upSign / upHoriz) * upWeight;
        }

        float targetYawDeg = (hx * hx + hz * hz > 0.04F)
                ? (float) (Mth.atan2(-hx, hz) * Mth.RAD_TO_DEG)
                : fallbackYawDeg;
        return new Quaternionf().rotationYXZ(-targetYawDeg * Mth.DEG_TO_RAD, 0.0F, 0.0F);
    }

    private static Quaternionf computeZeroRollTargetQuat(Quaternionf current) {
        Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(current);
        double hLen = Math.sqrt(fwd.x() * fwd.x() + fwd.z() * fwd.z());
        if (hLen < 0.25D) {
            return new Quaternionf(current);
        }
        float yawDeg = (float) (Mth.atan2(-fwd.x(), fwd.z()) * Mth.RAD_TO_DEG);
        float pitchDeg = (float) (-Math.asin(Mth.clamp(fwd.y(), -1.0F, 1.0F)) * Mth.RAD_TO_DEG);
        return new Quaternionf().rotationYXZ(-yawDeg * Mth.DEG_TO_RAD, pitchDeg * Mth.DEG_TO_RAD, 0.0F);
    }

    public void updateFreeFlightOrientation(TamableAnimal self, DragonRescueHandler rescueHandler, Quaternionf syncedFlight) {
        this.prevFlightQuat.set(this.flightQuat);
        this.prevBodyQuat.set(this.bodyQuat);
        this.prevFreeFlightBlend = this.freeFlightBlend;

        float tickMouseYawRate = this.mouseYawAccum;
        this.tickMousePitchRate = this.mousePitchAccum;
        this.mouseYawAccum = 0.0F;
        this.mousePitchAccum = 0.0F;
        if (Math.abs(tickMouseYawRate) > 0.05F
                || Math.abs(this.tickMousePitchRate) > 0.05F) {
            this.mouseIdleTicks = 0;
        } else {
            this.mouseIdleTicks = Math.min(this.mouseIdleTicks + 1, 200);
        }

        LivingEntity controller = self.getControllingPassenger();
        Player rider = (controller instanceof Player p) ? p : null;

        boolean isOrbiting = self instanceof DragonPlatformAccess p && p.draconicimpulse$isOrbitMode();
        boolean localPilot = rider != null && self.isControlledByLocalInstance();
        boolean canFreeFly = rider != null && self.level().isClientSide
                && !isOrbiting
                && (localPilot ? DraconicImpulseConfig.isFree360FlightEnabled() : syncedFlight.lengthSquared() > 0.0F)
                && (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering())
                && !self.onGround()
                && !self.isInWater()
                && !self.isInLava()
                && !IafCompat.dragon(self).iaf$isModelDead();

        if (!canFreeFly && this.lastSentFlight.lengthSquared() > 0.0F) {
            this.lastSentFlight.set(0.0F, 0.0F, 0.0F, 0.0F);
            if (localPilot) {
                ModNetworking.CHANNEL.sendToServer(new C2SFlightOrientationPacket(self.getId(), new Quaternionf(this.lastSentFlight)));
            }
        }

        if (canFreeFly) {
            if (!this.freeFlightInitialized) {
                this.resetFlightOrientation(rider.getYRot(), rider.getXRot());
            } else if (localPilot && ShoulderSurfingCompat.isActive()) {
                // Decoupled input can turn the rider without calling Entity.turn.
                this.setFlightAngles(rider.getYRot(), rider.getXRot());
            }
            this.freeFlightActive = true;
            this.freeFlightBlend = Mth.approach(this.freeFlightBlend, 1.0F, 0.20F);

            if (!localPilot) {
                this.flightQuat.set(syncedFlight);
                Quaternionf delta = new Quaternionf(this.prevFlightQuat).conjugate().mul(this.flightQuat);
                if (delta.w < 0.0F) {
                    delta.mul(-1.0F);
                }
                this.tickMousePitchRate = 2.0F * (float) Mth.atan2(delta.x, delta.w) * Mth.RAD_TO_DEG;
                if (delta.w < 0.999999F) {
                    this.mouseIdleTicks = 0;
                }
            }

            boolean holdingForward = rider.zza > FORWARD_INPUT_THRESHOLD;
            boolean pressingBack = rider.zza < -FORWARD_INPUT_THRESHOLD;

            Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(this.flightQuat);
            Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(this.flightQuat);

            if (localPilot && !holdingForward && !pressingBack) {
                boolean inverted = up.y() < 0.35F;
                if (inverted && this.mouseIdleTicks >= 2) {
                    Quaternionf levelTarget = computeLevelTargetQuat(this.flightQuat, rider.getYRot());
                    this.flightQuat.slerp(levelTarget, 0.11F).normalize();
                    syncRiderAnglesFromQuat(rider, this.flightQuat);
                } else if (!inverted && this.mouseIdleTicks >= 4
                        && Math.abs(fwd.y()) < 0.85F
                        && (Math.abs(up.x()) > 0.02F || Math.abs(up.z()) > 0.02F)) {
                    Quaternionf zeroRoll = computeZeroRollTargetQuat(this.flightQuat);
                    this.flightQuat.slerp(zeroRoll, 0.10F).normalize();
                }
            } else if (localPilot && holdingForward && up.y() > 0.45F && Math.abs(fwd.y()) < 0.72F) {
                Quaternionf zeroRoll = computeZeroRollTargetQuat(this.flightQuat);
                this.flightQuat.slerp(zeroRoll, 0.09F).normalize();
            }

            float agilityMult = ElementalFlight.getLightningAgilityMultiplier(self);
            float bodySlerpRate = (this.mouseIdleTicks <= 2 ? 0.36F : 0.28F) * agilityMult;
            if (rescueHandler.isRescueCatchActive()) {
                Quaternionf pullUpTarget = rescueHandler.computeRescuePullUpTargetQuat();
                this.bodyQuat.slerp(pullUpTarget, 0.30F).normalize();
                if (localPilot && this.mouseIdleTicks >= 1) {
                    this.flightQuat.slerp(pullUpTarget, 0.16F).normalize();
                    syncRiderAnglesFromQuat(rider, this.flightQuat);
                }
            } else {
                this.bodyQuat.slerp(this.flightQuat, bodySlerpRate).normalize();
            }

            if (!localPilot) {
                return;
            }
            if (Math.abs(this.lastSentFlight.dot(this.flightQuat)) < 0.999999F || self.tickCount % 10 == 0) {
                this.lastSentFlight.set(this.flightQuat);
                ModNetworking.CHANNEL.sendToServer(new C2SFlightOrientationPacket(self.getId(), new Quaternionf(this.flightQuat)));
            }

            float targetYaw = DragonMath.deriveContinuousYawDeg(this.bodyQuat, self.yBodyRot);
            self.yBodyRotO = Mth.wrapDegrees(self.yBodyRotO);
            self.yBodyRot = self.yBodyRotO + Mth.wrapDegrees(targetYaw - self.yBodyRotO);
            self.yRotO = Mth.wrapDegrees(self.yRotO);
            self.setYRot(self.yRotO + Mth.wrapDegrees(self.yBodyRot - self.yRotO));
        } else {
            if (rider == null || IafCompat.dragon(self).iaf$isModelDead()) {
                this.freeFlightActive = false;
                this.freeFlightInitialized = false;
                this.freeFlightBlend = 0.0F;
                this.prevFreeFlightBlend = 0.0F;
                this.flightQuat.identity();
                this.prevFlightQuat.identity();
                this.bodyQuat.identity();
                this.prevBodyQuat.identity();
            } else if (this.freeFlightBlend > 0.005F) {
                Quaternionf levelTarget = computeLevelTargetQuat(this.flightQuat, rider.getYRot());
                this.flightQuat.slerp(levelTarget, 0.34F).normalize();
                this.bodyQuat.slerp(levelTarget, 0.38F).normalize();
                if (localPilot) {
                    syncRiderAnglesFromQuat(rider, this.flightQuat);
                }

                this.freeFlightBlend = Mth.approach(this.freeFlightBlend, 0.0F, 0.20F);
                if (this.freeFlightBlend <= 0.005F) {
                    this.freeFlightBlend = 0.0F;
                    this.freeFlightActive = false;
                    this.freeFlightInitialized = false;
                }
            } else {
                this.freeFlightActive = false;
                this.freeFlightInitialized = false;
                this.freeFlightBlend = 0.0F;
            }
        }
    }

    private static void syncRiderAnglesFromQuat(Player rider, Quaternionf quat) {
        Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(quat);
        float targetYaw = DragonMath.deriveContinuousYawDeg(quat, rider.getYRot());
        float yawDiff = Mth.wrapDegrees(targetYaw - rider.getYRot());
        rider.setYRot(rider.getYRot() + yawDiff);
        rider.yRotO += yawDiff;
        float targetPitch = Mth.clamp(
                (float) (-Math.asin(Mth.clamp(fwd.y(), -1.0F, 1.0F)) * Mth.RAD_TO_DEG),
                -89.9F,
                89.9F
        );
        float pitchDiff = targetPitch - rider.getXRot();
        rider.setXRot(targetPitch);
        rider.xRotO = Mth.clamp(rider.xRotO + pitchDiff, -89.9F, 89.9F);
    }

    public void updateAerialSprint(TamableAnimal self) {
        this.prevBoostFactor = this.boostFactor;

        Player rider = DragonSeats.getPlayerRider(self);
        boolean isMountedAirborne = rider != null
                && (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering())
                && !self.onGround()
                && !self.isInWater()
                && !self.isInLava()
                && !IafCompat.dragon(self).iaf$isModelDead();

        if (!isMountedAirborne) {
            this.aerialSprint = false;
        } else if (this.aerialSprint) {
            if (self.level().isClientSide && rider.zza <= FORWARD_INPUT_THRESHOLD) {
                this.aerialSprint = false;
            }
        }

        if (self.level().isClientSide
                && self.isControlledByLocalInstance()
                && this.aerialSprint != this.lastSyncedAerialSprint) {
            this.lastSyncedAerialSprint = this.aerialSprint;
            ModNetworking.CHANNEL.sendToServer(new C2SAerialSprintPacket(self.getId(), this.aerialSprint));
        }

        float targetBoost = this.aerialSprint ? 1.0F : 0.0F;
        float rate = targetBoost > this.boostFactor ? 0.14F : 0.22F;
        this.boostFactor = DragonMath.approach(this.boostFactor, targetBoost, rate);
    }

    public float getEffectivePitchDegrees(Player rider) {
        if (this.freeFlightActive) {
            Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(this.flightQuat);
            return (float) (-Math.asin(Mth.clamp(fwd.y(), -1.0F, 1.0F)) * Mth.RAD_TO_DEG);
        }
        return rider.getXRot();
    }

    public void updateDiveMomentum(TamableAnimal self) {
        LivingEntity controller = self.getControllingPassenger();
        boolean isMountedAirborne = controller instanceof Player
                && (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering())
                && !self.onGround()
                && !self.isInWater()
                && !self.isInLava()
                && !IafCompat.dragon(self).iaf$isModelDead();

        if (!isMountedAirborne) {
            this.isDiving = false;
            this.diveMomentum = Mth.lerp(GROUND_DECAY_LERP, this.diveMomentum, 0.0F);
            if (this.diveMomentum < 0.005F) {
                this.diveMomentum = 0.0F;
            }
            return;
        }

        Player rider = (Player) controller;
        float pitch = this.getEffectivePitchDegrees(rider);
        boolean localControl = self.isControlledByLocalInstance();
        boolean holdingForward = rider.zza > FORWARD_INPUT_THRESHOLD;
        boolean brakingBackward = rider.zza < -FORWARD_INPUT_THRESHOLD;

        boolean descending = this.realDy < -0.04D || self.getDeltaMovement().y < -0.04D;
        boolean ascending = this.realDy > 0.08D || IafCompat.dragon(self).iaf$isGoingUp();

        // Dive requires explicit forward/sprint intent locally, or active horizontal+downward motion on remote/server
        boolean hasMoveIntent = localControl
                ? (holdingForward || this.aerialSprint)
                : (this.aerialSprint || (this.realHorizSpeed > 0.35D && this.realDy < -0.10D));

        boolean divingInput = hasMoveIntent
                && !brakingBackward
                && pitch > DIVE_PITCH_THRESHOLD
                && !IafCompat.dragon(self).iaf$isGoingUp()
                && (descending || this.realDy <= 0.04D || IafCompat.dragon(self).iaf$isGoingDown());

        this.isDiving = divingInput && !ascending;

        if (brakingBackward) {
            this.diveMomentum = Math.max(0.0F, this.diveMomentum * 0.56F - 0.032F);
            if (this.diveMomentum < 0.005F) {
                this.diveMomentum = 0.0F;
            }
            return;
        }

        if (this.isDiving) {
            float diveFactor = Mth.clamp(
                    (pitch - DIVE_PITCH_THRESHOLD) / (DIVE_MAX_PITCH - DIVE_PITCH_THRESHOLD),
                    0.0F,
                    1.0F
            );
            float speedGate = descending ? 1.0F : 0.45F;
            float descentBoost = Mth.clamp((float) (-this.realDy / 0.65D), 0.45F, 1.42F);
            float sprintScale = this.aerialSprint ? 1.0F : 0.72F;
            float maxDiveCap = this.aerialSprint ? 1.0F : 0.78F;
            float gain = DIVE_GAIN_RATE * (0.35F + 0.65F * diveFactor) * speedGate * descentBoost * sprintScale;
            if (this.diveMomentum < maxDiveCap) {
                this.diveMomentum = Math.min(maxDiveCap, this.diveMomentum + gain);
            } else {
                this.diveMomentum = Mth.lerp(0.08F, this.diveMomentum, maxDiveCap);
            }
        } else if (!hasMoveIntent) {
            this.diveMomentum = Math.max(0.0F, this.diveMomentum * 0.72F - 0.024F);
        } else if (ascending || pitch < CLIMB_PITCH_THRESHOLD) {
            float climbFactor = 0.0F;
            if (pitch < CLIMB_PITCH_THRESHOLD) {
                climbFactor = Mth.clamp(
                        (CLIMB_PITCH_THRESHOLD - pitch) / (CLIMB_PITCH_THRESHOLD - CLIMB_MAX_PITCH),
                        0.0F,
                        1.0F
                );
            }
            if (IafCompat.dragon(self).iaf$isGoingUp()) {
                climbFactor = Math.max(climbFactor, 0.35F);
            }
            float decay = (CLIMB_DECAY_BASE + CLIMB_DECAY_EXTRA * climbFactor)
                    * ElementalFlight.getClimbDecayMultiplier(self);
            this.diveMomentum = Math.max(0.0F, this.diveMomentum - decay);
        } else {
            float decay = (LEVEL_DECAY_FLAT + this.diveMomentum * LEVEL_DECAY_DRAG)
                    * ElementalFlight.getLevelGlideDecayMultiplier(self);
            this.diveMomentum = Math.max(0.0F, this.diveMomentum - decay);
        }

        if (self.horizontalCollision) {
            this.diveMomentum *= 0.80F;
        }
        if (this.diveMomentum < 0.002F) {
            this.diveMomentum = 0.0F;
        }
    }

    public void updateClientSpeedIntensity(TamableAnimal self) {
        this.prevSpeedIntensity = this.speedIntensity;

        Player rider = DragonSeats.getPlayerRider(self);
        boolean isMountedAirborne = rider != null
                && (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering())
                && !self.onGround()
                && !self.isInWater()
                && !self.isInLava()
                && !IafCompat.dragon(self).iaf$isModelDead();

        float targetIntensity = 0.0F;
        if (isMountedAirborne) {
            double speed = this.realSpeed;
            double horiz = this.realHorizSpeed;
            double dy = this.realDy;
            boolean inverted = this.getInversionFactor(1.0F) > 0.25F;

            boolean pureVerticalHoverClimb = dy > 0.05D && horiz < 0.50D && !inverted;
            boolean idleHover = self.isControlledByLocalInstance()
                    && Math.abs(rider.zza) < ZERO_INPUT_EPSILON
                    && Math.abs(rider.xxa) < ZERO_INPUT_EPSILON
                    && !this.aerialSprint
                    && horiz < 0.25D
                    && Math.abs(dy) < 0.25D;
            if (!pureVerticalHoverClimb && !idleHover) {
                float speedNorm = Mth.clamp((float) ((speed - 0.55D) / 1.35D), 0.0F, 1.0F);
                float sprintIntensity = this.boostFactor > 0.01F
                        ? this.boostFactor * (0.38F + 0.36F * speedNorm + 0.32F * this.diveMomentum)
                        : 0.0F;
                float diveOrCruiseIntensity = this.diveMomentum > 0.04F || speed > 0.72D
                        ? Math.max(this.diveMomentum * 0.88F, speedNorm * 0.76F)
                        : 0.0F;
                targetIntensity = Mth.clamp(Math.max(sprintIntensity, diveOrCruiseIntensity), 0.0F, 1.0F);
            }
        }

        float lerpRate = targetIntensity > this.speedIntensity ? 0.16F : INTENSITY_LERP;
        this.speedIntensity = Mth.lerp(lerpRate, this.speedIntensity, targetIntensity);
        if (targetIntensity == 0.0F && this.speedIntensity < 0.005F) {
            this.speedIntensity = 0.0F;
        }
    }

    public void updateBanking(TamableAnimal self, float hoverFactor) {
        this.prevBankAngle = this.bankAngle;

        float yawDelta = Mth.wrapDegrees(self.yBodyRot - self.yBodyRotO);
        if (this.freeFlightActive) {
            Quaternionf delta = new Quaternionf(this.prevBodyQuat).conjugate().mul(this.bodyQuat);
            Vector3f localForward = delta.transformPositiveZ(new Vector3f());
            yawDelta = (float) (Mth.atan2(-localForward.x(), localForward.z()) * Mth.RAD_TO_DEG);
        }
        // A vertical crossing or a position correction can flip the projected heading in one tick.
        this.lastYawDelta = Math.abs(yawDelta) > 45.0F ? 0.0F : yawDelta;

        LivingEntity controller = self.getControllingPassenger();
        boolean isOrbiting = self instanceof DragonPlatformAccess p
                && p.draconicimpulse$isOrbitMode()
                && !self.onGround()
                && !IafCompat.dragon(self).iaf$isModelDead();
        boolean isMountedFlying = controller instanceof Player
                && (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering())
                && !self.onGround()
                && !IafCompat.dragon(self).iaf$isModelDead();

        float targetBank = 0.0F;
        if (isOrbiting) {
            int orbitDir = ((DragonPlatformAccess) self).draconicimpulse$getOrbitDirection();
            targetBank = Mth.clamp(13.5F * orbitDir + this.lastYawDelta * 1.4F, -22.0F, 22.0F);
        } else if (isMountedFlying && Math.abs(this.lastYawDelta) >= 0.05F) {
            float hoverBankDamp = Mth.lerp(hoverFactor, 1.0F, 0.28F);
            float agilityMult = ElementalFlight.getLightningAgilityMultiplier(self);
            targetBank = Mth.clamp(
                    this.lastYawDelta * BANK_SENSITIVITY * hoverBankDamp * agilityMult,
                    -MAX_BANK_ANGLE,
                    MAX_BANK_ANGLE
            );
        }

        float lerpFactor = self.onGround() ? BANK_LERP_GROUND : BANK_LERP_AIR;
        float bankStep = Mth.clamp(targetBank - this.bankAngle, -MAX_BANK_ANGLE, MAX_BANK_ANGLE);
        this.bankAngle += bankStep * lerpFactor;

        if (targetBank == 0.0F && Math.abs(this.bankAngle) < 0.01F) {
            this.bankAngle = 0.0F;
        }
    }

    public float applyFlightMomentumSpeed(TamableAnimal self, float speed) {
        if ((IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering()) && !self.onGround()) {
            float stormMult = ElementalFlight.getLightningStormSpeedMultiplier(self);
            if ((this.boostFactor > 0.01F || this.diveMomentum > 0.04F)
                    && self.getControllingPassenger() instanceof Player rider
                    && rider.zza > FORWARD_INPUT_THRESHOLD) {
                float mult = 1.0F
                        + this.boostFactor * SPRINT_BASE_SPEED_BOOST
                        + this.diveMomentum * DIVE_EXTRA_SPEED_BOOST;
                return speed * mult * stormMult;
            }
            if (Math.abs(stormMult - 1.0F) > 0.005F) {
                return speed * stormMult;
            }
        }
        return speed;
    }

    public boolean isMountedStationaryHorizontalInput(TamableAnimal self, DragonRescueHandler rescueHandler) {
        Player rider = DragonSeats.getPlayerRider(self);
        return rider != null
                && self.isControlledByLocalInstance()
                && !IafCompat.dragon(self).iaf$isModelDead()
                && !self.isInWater()
                && !self.isInLava()
                && Math.abs(rider.zza) < ZERO_INPUT_EPSILON
                && Math.abs(rider.xxa) < ZERO_INPUT_EPSILON
                && this.rollTicks <= 0
                && !rescueHandler.isRescueCatchActive();
    }

    public Vec3 sanitizeMountedTravelVector(
            TamableAnimal self,
            Vec3 travelVector,
            DragonRescueHandler rescueHandler
    ) {
        if (!this.isMountedStationaryHorizontalInput(self, rescueHandler)) {
            return travelVector;
        }
        self.xxa = 0.0F;
        self.zza = 0.0F;
        boolean airborne = (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering()) && !self.onGround();
        if (airborne && !IafCompat.dragon(self).iaf$isGoingUp() && !IafCompat.dragon(self).iaf$isGoingDown()) {
            return Vec3.ZERO;
        }
        return new Vec3(0.0D, travelVector.y, 0.0D);
    }

    public void dampMountedGroundDriftBeforeTravel(TamableAnimal self, DragonRescueHandler rescueHandler) {
        if (!this.isMountedStationaryHorizontalInput(self, rescueHandler)) {
            return;
        }
        boolean airborne = (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering()) && !self.onGround();
        if (airborne) {
            return;
        }
        Vec3 vel = self.getDeltaMovement();
        Vec3 damped = dampMountedStationaryVelocity(self, vel, false);
        if (!damped.equals(vel)) {
            self.setDeltaMovement(damped);
        }
    }

    private static Vec3 dampMountedStationaryVelocity(TamableAnimal self, Vec3 vel, boolean airborne) {
        double vx = vel.x;
        double vy = vel.y;
        double vz = vel.z;

        float bodyYawRad = self.yBodyRot * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(bodyYawRad);
        double fwdZ = Mth.cos(bodyYawRad);
        double forwardDot = vx * fwdX + vz * fwdZ;

        if (forwardDot < 0.0D) {
            vx = 0.0D;
            vz = 0.0D;
        } else {
            boolean activeForwardDash = airborne && forwardDot > 0.72D;
            if (!activeForwardDash) {
                double horizDamp = airborne ? 0.50D : 0.25D;
                vx *= horizDamp;
                vz *= horizDamp;
                if (vx * vx + vz * vz < 0.0004D) {
                    vx = 0.0D;
                    vz = 0.0D;
                }
            }
        }

        if (airborne && !IafCompat.dragon(self).iaf$isGoingUp() && !IafCompat.dragon(self).iaf$isGoingDown()) {
            vy *= 0.42D;
            if (Math.abs(vy) < 0.012D) {
                vy = 0.0D;
            }
        }

        return new Vec3(vx, vy, vz);
    }

    public Vec3 applyPitchDiveAndPullUpToMoveRelative(TamableAnimal self, Vec3 movementInput) {
        Player rider = DragonSeats.getPlayerRider(self);
        if (rider == null || self.isInWater() || self.isInLava() || IafCompat.dragon(self).iaf$isModelDead()) {
            return movementInput;
        }

        if (self.isControlledByLocalInstance()
                && Math.abs(rider.zza) < ZERO_INPUT_EPSILON
                && Math.abs(rider.xxa) < ZERO_INPUT_EPSILON) {
            boolean airborne = (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering()) && !self.onGround();
            double cleanY = (airborne && (IafCompat.dragon(self).iaf$isGoingUp() || IafCompat.dragon(self).iaf$isGoingDown())) ? movementInput.y : 0.0D;
            return new Vec3(0.0D, cleanY, 0.0D);
        }

        if ((!IafCompat.dragon(self).iaf$isFlying() && !IafCompat.dragon(self).iaf$isHovering()) || self.onGround()) {
            return movementInput;
        }

        if (this.freeFlightActive && self.isControlledByLocalInstance()) {
            return Vec3.ZERO;
        }

        if (rider.zza <= FORWARD_INPUT_THRESHOLD) {
            return movementInput;
        }

        float pitch = rider.getXRot();
        if (pitch > DIVE_PITCH_THRESHOLD
                && !IafCompat.dragon(self).iaf$isGoingUp()
                && !IafCompat.dragon(self).iaf$isGoingDown()
                && movementInput.y > -0.15D) {
            double diveSin = Mth.sin(pitch * Mth.DEG_TO_RAD);
            double diveScale = Mth.lerp(this.boostFactor, 0.62D, 0.96D);
            double desiredY = -diveSin * diveScale;
            return new Vec3(movementInput.x, Math.min(movementInput.y, desiredY), movementInput.z);
        }

        if (this.diveMomentum > 0.05F
                && pitch < CLIMB_PITCH_THRESHOLD) {
            float climbFactor = Mth.clamp(
                    (CLIMB_PITCH_THRESHOLD - pitch) / (CLIMB_PITCH_THRESHOLD - CLIMB_MAX_PITCH),
                    0.0F,
                    1.0F
            );
            double pullUpExtraY = this.diveMomentum * climbFactor * CLIMB_PULLUP_BOOST;
            return new Vec3(movementInput.x, movementInput.y + pullUpExtraY, movementInput.z);
        }

        return movementInput;
    }

    public void applyDirectThrustAndManeuvers(TamableAnimal self, DragonRescueHandler rescueHandler) {
        Player rider = DragonSeats.getPlayerRider(self);
        if (rider == null
                || self.isInWater()
                || self.isInLava()
                || IafCompat.dragon(self).iaf$isModelDead()
                || !self.isControlledByLocalInstance()) {
            return;
        }

        boolean airborne = (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering()) && !self.onGround();
        if (!airborne) {
            if (Math.abs(rider.zza) < ZERO_INPUT_EPSILON
                    && Math.abs(rider.xxa) < ZERO_INPUT_EPSILON
                    && this.rollTicks <= 0
                    && !rescueHandler.isRescueCatchActive()) {
                Vec3 vel = self.getDeltaMovement();
                Vec3 damped = dampMountedStationaryVelocity(self, vel, false);
                if (!damped.equals(vel)) {
                    self.setDeltaMovement(damped);
                }
            }
            return;
        }

        Vec3 fwd;
        Vec3 left;
        if (this.freeFlightActive) {
            Vector3f fwdV = new Vector3f(0.0F, 0.0F, 1.0F).rotate(this.flightQuat);
            Vector3f leftV = new Vector3f(1.0F, 0.0F, 0.0F).rotate(this.flightQuat);
            fwd = new Vec3(fwdV.x(), fwdV.y(), fwdV.z()).normalize();
            left = new Vec3(leftV.x(), leftV.y(), leftV.z()).normalize();
        } else {
            fwd = rider.getLookAngle().normalize();
            float yawRad = rider.getYRot() * Mth.DEG_TO_RAD;
            left = new Vec3(Mth.cos(yawRad), 0.0D, Mth.sin(yawRad));
        }

        Vec3 vel = self.getDeltaMovement();
        float stormMult = ElementalFlight.getLightningStormSpeedMultiplier(self);

        if (this.freeFlightActive) {
            float baseSpeed = Math.max(self.getSpeed(), 0.08F) * stormMult;
            double fwdInput = Math.abs(rider.zza) < ZERO_INPUT_EPSILON ? 0.0D : rider.zza;
            double strafeInput = Math.abs(rider.xxa) < ZERO_INPUT_EPSILON ? 0.0D : rider.xxa * 0.40D;
            double vertInput = 0.0D;
            if (IafCompat.dragon(self).iaf$isGoingUp() && !IafCompat.dragon(self).iaf$isGoingDown()) {
                vertInput = 0.85D;
            } else if (IafCompat.dragon(self).iaf$isGoingDown() && !IafCompat.dragon(self).iaf$isGoingUp()) {
                vertInput = -0.85D;
            }

            Vec3 wishDir;
            if (fwdInput > FORWARD_INPUT_THRESHOLD) {
                wishDir = fwd.scale(fwdInput)
                        .add(left.scale(strafeInput))
                        .add(0.0D, vertInput * 0.55D, 0.0D);

                if (this.diveMomentum > 0.05F && fwd.y > 0.20D) {
                    float climbFactor = Mth.clamp((float) ((fwd.y - 0.20D) / 0.72D), 0.0F, 1.0F);
                    wishDir = wishDir.add(fwd.scale(this.diveMomentum * climbFactor * CLIMB_PULLUP_BOOST));
                }
            } else {
                double backScale = fwdInput < -FORWARD_INPUT_THRESHOLD ? fwdInput * 0.50D : 0.0D;
                wishDir = fwd.scale(backScale)
                        .add(left.scale(strafeInput))
                        .add(0.0D, vertInput, 0.0D);
            }

            double wishLenSqr = wishDir.lengthSqr();
            if (wishLenSqr > 1.0E-7D) {
                Vec3 scaled = wishLenSqr > 1.0D ? wishDir.normalize().scale(baseSpeed) : wishDir.scale(baseSpeed);
                vel = vel.add(scaled);
            }
        }

        if (this.rollTicks > 0) {
            int elapsed = ROLL_DURATION - this.rollTicks;
            if (elapsed <= ROLL_IMPULSE_TICKS) {
                double lateralStrength = 0.28D;
                double forwardStrength = 0.14D;
                Vec3 right = left.scale(-1.0D);
                vel = vel.add(right.scale(lateralStrength * this.rollDir))
                        .add(fwd.scale(forwardStrength));
            }
        }

        if ((this.boostFactor > 0.02F || this.diveMomentum > 0.04F || this.isDiving)
                && rider.zza > FORWARD_INPUT_THRESHOLD) {
            double thrust = 0.0D;
            if (this.boostFactor > 0.02F) {
                thrust += this.boostFactor * SPRINT_BASE_THRUST;
            }

            if (this.diveMomentum > 0.04F) {
                double normalizedMomentum = (this.diveMomentum - 0.04F) / 0.96F;
                thrust += normalizedMomentum * DIRECT_THRUST_MAX;
            }

            float effPitch = this.getEffectivePitchDegrees(rider);
            if (this.isDiving && effPitch > DIVE_PITCH_THRESHOLD) {
                float diveFactor = Mth.clamp(
                        (effPitch - DIVE_PITCH_THRESHOLD) / (DIVE_MAX_PITCH - DIVE_PITCH_THRESHOLD),
                        0.0F,
                        1.0F
                );
                double gravityWeight = 0.65D + 0.55D * this.boostFactor;
                thrust += diveFactor * DIVE_GRAVITY_ASSIST * gravityWeight;
            }

            if (thrust > 1.0E-4D) {
                vel = vel.add(fwd.scale(thrust * stormMult));
            }
        }

        vel = ElementalFlight.applyElementalFlightVelocity(
                self,
                vel,
                fwd,
                rider.zza > FORWARD_INPUT_THRESHOLD,
                this.isDiving
        );

        vel = rescueHandler.applyRescuePullUpVelocity(self, vel);

        if (Math.abs(rider.zza) < ZERO_INPUT_EPSILON
                && Math.abs(rider.xxa) < ZERO_INPUT_EPSILON
                && this.rollTicks <= 0
                && !rescueHandler.isRescueCatchActive()) {
            vel = dampMountedStationaryVelocity(self, vel, true);
        } else if (Math.abs(rider.zza) <= FORWARD_INPUT_THRESHOLD
                && !IafCompat.dragon(self).iaf$isGoingUp()
                && !IafCompat.dragon(self).iaf$isGoingDown()
                && this.rollTicks <= 0
                && !rescueHandler.isRescueCatchActive()) {
            double dampedY = vel.y * 0.42D;
            if (Math.abs(dampedY) < 0.012D) {
                dampedY = 0.0D;
            }
            vel = new Vec3(vel.x, dampedY, vel.z);
        }

        double maxFlightSpeed = MAX_FLIGHT_SPEED * stormMult;
        double speed = vel.length();
        if (speed > maxFlightSpeed) {
            vel = vel.scale(maxFlightSpeed / speed);
        }
        self.setDeltaMovement(vel);
    }

    public void stabilizeMountedHoverAfterTravel(TamableAnimal self, DragonRescueHandler rescueHandler) {
        Player rider = DragonSeats.getPlayerRider(self);
        if (rider == null
                || !self.isControlledByLocalInstance()
                || self.isInWater()
                || self.isInLava()
                || IafCompat.dragon(self).iaf$isModelDead()
                || this.rollTicks > 0
                || rescueHandler.isRescueCatchActive()) {
            return;
        }
        boolean airborne = (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering()) && !self.onGround();
        if (Math.abs(rider.zza) < ZERO_INPUT_EPSILON && Math.abs(rider.xxa) < ZERO_INPUT_EPSILON) {
            Vec3 vel = self.getDeltaMovement();
            Vec3 damped = dampMountedStationaryVelocity(self, vel, airborne);
            if (!damped.equals(vel)) {
                self.setDeltaMovement(damped);
            }
            return;
        }
        if (airborne
                && Math.abs(rider.zza) <= FORWARD_INPUT_THRESHOLD
                && !IafCompat.dragon(self).iaf$isGoingUp()
                && !IafCompat.dragon(self).iaf$isGoingDown()) {
            Vec3 vel = self.getDeltaMovement();
            double dampedY = vel.y * 0.50D;
            if (Math.abs(dampedY) < 0.010D) {
                dampedY = 0.0D;
            }
            if (dampedY != vel.y) {
                self.setDeltaMovement(vel.x, dampedY, vel.z);
            }
        }
    }

    public byte getRollFlags() {
        return this.rollTicks > 0 ? (this.rollDir < 0 ? ROLL_LEFT : ROLL_RIGHT) : 0;
    }

    public void updateBarrelRoll(TamableAnimal self, byte airState) {
        this.prevRollAngle = this.rollAngle;
        if (this.rollCooldown > 0) {
            this.rollCooldown--;
        }

        boolean invalidState = (self.onGround() && !IafCompat.dragon(self).iaf$isFlying() && !IafCompat.dragon(self).iaf$isHovering())
                || self.isInWater()
                || self.isInLava()
                || IafCompat.dragon(self).iaf$isModelDead()
                || DragonSeats.getPlayerRider(self) == null;
        if (invalidState) {
            this.lastRollFlags = 0;
            this.rollTicks = 0;
            this.rollAngle = 0.0F;
            this.prevRollAngle = 0.0F;
            return;
        }

        if (self.level().isClientSide) {
            int flags = airState & (ROLL_LEFT | ROLL_RIGHT);
            if (flags != 0 && flags != this.lastRollFlags && !self.isControlledByLocalInstance()) {
                this.rollDir = flags == ROLL_LEFT ? -1 : 1;
                this.rollTicks = ROLL_DURATION;
                this.prevRollAngle = 0.0F;
            }
            this.lastRollFlags = flags;
        }

        if (this.rollTicks > 0) {
            this.rollTicks--;
            int elapsed = ROLL_DURATION - this.rollTicks;
            float eased = DragonMath.smoothstep(elapsed / (float) ROLL_DURATION);
            this.rollAngle = this.rollDir * 360.0F * eased;
        } else {
            this.rollAngle = 0.0F;
            this.prevRollAngle = 0.0F;
        }
    }

    public boolean tryStartBarrelRoll(TamableAnimal self, int direction) {
        if (this.rollTicks > 0 || this.rollCooldown > 0) {
            return false;
        }
        boolean airborne = !self.onGround()
                && !self.isInWater()
                && !self.isInLava()
                && !IafCompat.dragon(self).iaf$isModelDead()
                && (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering() || IafCompat.dragon(self).iaf$getFlyProgress() > 0.5F || IafCompat.dragon(self).iaf$getHoverProgress() > 0.5F);
        if (DragonSeats.getPlayerRider(self) == null || !airborne) {
            return false;
        }

        this.rollDir = direction < 0 ? -1 : 1;
        this.rollTicks = ROLL_DURATION;
        this.rollCooldown = ROLL_COOLDOWN;
        this.rollAngle = 0.0F;
        this.prevRollAngle = 0.0F;

        if (self.level().isClientSide && self.isControlledByLocalInstance()) {
            IafCompat.dragon(self).iaf$setFlying(true);
            IafCompat.dragon(self).iaf$setHovering(false);
            ModNetworking.CHANNEL.sendToServer(new C2SBarrelRollPacket(self.getId(), this.rollDir));
            self.level().playLocalSound(self.getX(), self.getY(), self.getZ(),
                    SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 1.30F, 1.55F, false);
        }
        return true;
    }

    public boolean isBarrelRolling() {
        return this.rollTicks > 0 || Math.abs(this.rollAngle) > 0.001F;
    }

    public float getInterpolatedRollAngle(float partialTicks) {
        if (!this.isBarrelRolling()) {
            return 0.0F;
        }
        return Mth.rotLerp(partialTicks, this.prevRollAngle, this.rollAngle);
    }

    public float getCameraRollImpact(float partialTicks) {
        if (!this.isBarrelRolling()) {
            return 0.0F;
        }
        float interpolatedAngle = this.getInterpolatedRollAngle(partialTicks);
        float progress = Mth.clamp(Math.abs(interpolatedAngle) / 360.0F, 0.0F, 1.0F);
        return this.rollDir * Mth.sin(progress * Mth.PI) * 24.0F;
    }

    public boolean isFreeFlightActive() {
        return this.freeFlightActive;
    }

    public boolean isFreeFlightOrientationActive() {
        return this.freeFlightActive || this.freeFlightBlend > 0.0F || this.prevFreeFlightBlend > 0.0F;
    }

    public float getInterpolatedFreeFlightBlend(float partialTick) {
        return DragonMath.smoothstep(Mth.lerp(partialTick, this.prevFreeFlightBlend, this.freeFlightBlend));
    }

    public void applyMouseTurn(TamableAnimal self, float deltaYawDeg, float deltaPitchDeg) {
        if (!this.freeFlightInitialized) {
            Player rider = DragonSeats.getPlayerRider(self);
            float initYaw = rider != null ? rider.getYRot() : self.yBodyRot;
            float initPitch = rider != null ? rider.getXRot() : IafCompat.dragon(self).iaf$getDragonPitch();
            this.resetFlightOrientation(initYaw, initPitch);
        }
        this.freeFlightActive = true;

        applyMouseDeltaToQuat(this.flightQuat, deltaYawDeg, deltaPitchDeg);
        applyMouseDeltaToQuat(this.prevFlightQuat, deltaYawDeg, deltaPitchDeg);

        this.mouseYawAccum += deltaYawDeg;
        this.mousePitchAccum += deltaPitchDeg;
        this.mouseIdleTicks = 0;
    }

    public void getInterpolatedFlightOrientation(float partialTick, Quaternionf out) {
        this.prevFlightQuat.slerp(this.flightQuat, partialTick, out).normalize();
    }

    public void getInterpolatedBodyOrientation(float partialTick, Quaternionf out) {
        this.prevBodyQuat.slerp(this.bodyQuat, partialTick, out).normalize();
    }

    public void getRawFlightOrientation(Quaternionf out) {
        out.set(this.flightQuat).normalize();
    }

    public Quaternionf getBodyQuatRef() {
        return this.bodyQuat;
    }

    public Quaternionf getFlightQuatRef() {
        return this.flightQuat;
    }

    public Vec3 getFlightForward(float partialTick) {
        Quaternionf q = new Quaternionf();
        this.getInterpolatedFlightOrientation(partialTick, q);
        Vector3f v = new Vector3f(0.0F, 0.0F, 1.0F).rotate(q);
        return new Vec3(v.x(), v.y(), v.z());
    }

    public Vec3 getFlightUp(float partialTick) {
        Quaternionf q = new Quaternionf();
        this.getInterpolatedFlightOrientation(partialTick, q);
        Vector3f v = new Vector3f(0.0F, 1.0F, 0.0F).rotate(q);
        return new Vec3(v.x(), v.y(), v.z());
    }

    public Vec3 getFlightLeft(float partialTick) {
        Quaternionf q = new Quaternionf();
        this.getInterpolatedFlightOrientation(partialTick, q);
        Vector3f v = new Vector3f(1.0F, 0.0F, 0.0F).rotate(q);
        return new Vec3(v.x(), v.y(), v.z());
    }

    public float getInversionFactor(float partialTick) {
        if (!this.isFreeFlightOrientationActive()) {
            return 0.0F;
        }
        Quaternionf body = new Quaternionf();
        this.getInterpolatedBodyOrientation(partialTick, body);
        Vector3f up = body.transformPositiveY(new Vector3f());
        return Mth.clamp((1.0F - up.y()) * 0.5F, 0.0F, 1.0F) * this.getInterpolatedFreeFlightBlend(partialTick);
    }

    private void setFlightAngles(float yawDeg, float pitchDeg) {
        float clampedPitch = Mth.clamp(pitchDeg, -89.0F, 89.0F);
        this.flightQuat.rotationYXZ(-yawDeg * Mth.DEG_TO_RAD, clampedPitch * Mth.DEG_TO_RAD, 0.0F);
    }

    public void resetFlightOrientation(float yawDeg, float pitchDeg) {
        this.setFlightAngles(yawDeg, pitchDeg);
        this.prevFlightQuat.set(this.flightQuat);
        this.bodyQuat.set(this.flightQuat);
        this.prevBodyQuat.set(this.flightQuat);
        this.freeFlightInitialized = true;
    }

    public void clearResidualFlightStates() {
        this.aerialSprint = false;
        this.boostFactor = 0.0F;
        this.prevBoostFactor = 0.0F;
        this.diveMomentum = 0.0F;
        this.isDiving = false;
        this.speedIntensity = 0.0F;
        this.prevSpeedIntensity = 0.0F;
        this.freeFlightActive = false;
        this.freeFlightInitialized = false;
        this.freeFlightBlend = 0.0F;
        this.prevFreeFlightBlend = 0.0F;
        this.flightQuat.identity();
        this.prevFlightQuat.identity();
        this.bodyQuat.identity();
        this.prevBodyQuat.identity();
        this.rollTicks = 0;
        this.rollAngle = 0.0F;
        this.prevRollAngle = 0.0F;
    }

    public float getBankAngle() {
        return this.bankAngle;
    }

    public float getPrevBankAngle() {
        return this.prevBankAngle;
    }

    public float getInterpolatedBankAngle(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevBankAngle, this.bankAngle);
    }

    public float getLastYawDelta() {
        return this.lastYawDelta;
    }

    public float getTickMousePitchRate() {
        return this.tickMousePitchRate;
    }

    public int getRollTicks() {
        return this.rollTicks;
    }

    public float getDiveMomentum() {
        return this.diveMomentum;
    }

    public float getSpeedIntensity() {
        return this.speedIntensity;
    }

    public float getPrevSpeedIntensity() {
        return this.prevSpeedIntensity;
    }

    public float getInterpolatedSpeedIntensity(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevSpeedIntensity, this.speedIntensity);
    }

    public boolean isDiving() {
        return this.isDiving;
    }

    public boolean isAerialSprinting() {
        return this.aerialSprint;
    }

    public void setAerialSprinting(boolean active) {
        this.aerialSprint = active;
    }

    public float getBoostFactor() {
        return this.boostFactor;
    }

    public float getInterpolatedBoostFactor(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevBoostFactor, this.boostFactor);
    }

    public double getRealSpeed() {
        return this.realSpeed;
    }

    public double getRealHorizSpeed() {
        return this.realHorizSpeed;
    }

    public double getRealVerticalSpeed() {
        return this.realDy;
    }
}
