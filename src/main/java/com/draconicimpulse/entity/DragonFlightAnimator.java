package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.DraconicImpulseConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

public final class DragonFlightAnimator {
    private static final int TOUCHDOWN_DURATION = 16;
    private static final int GROUND_OFF_GRACE_TICKS = 5;

    private float wingFold = 0.0F;
    private float prevWingFold = 0.0F;
    private float glideFactor = 0.0F;
    private float prevGlideFactor = 0.0F;

    private float hoverFactor = 0.0F;
    private float prevHoverFactor = 0.0F;
    private float flareFactor = 0.0F;
    private float prevFlareFactor = 0.0F;
    private float climbFactor = 0.0F;
    private float prevClimbFactor = 0.0F;
    private float landingFactor = 0.0F;
    private float prevLandingFactor = 0.0F;
    private float breathFactor = 0.0F;
    private float prevBreathFactor = 0.0F;
    private float lookYaw = 0.0F;
    private float prevLookYaw = 0.0F;
    private float lookPitch = 0.0F;
    private float prevLookPitch = 0.0F;
    private float neckTurn = 0.0F;
    private float prevNeckTurn = 0.0F;
    private float tailTurn = 0.0F;
    private float prevTailTurn = 0.0F;
    private float tailTurnVel = 0.0F;
    private static final int TAIL_SEGMENTS = 6;
    private final float[] tailSegYaw = new float[TAIL_SEGMENTS];
    private final float[] prevTailSegYaw = new float[TAIL_SEGMENTS];
    private final float[] tailSegPitch = new float[TAIL_SEGMENTS];
    private final float[] prevTailSegPitch = new float[TAIL_SEGMENTS];
    private final float[] tailSegRoll = new float[TAIL_SEGMENTS];
    private final float[] prevTailSegRoll = new float[TAIL_SEGMENTS];
    private float lastTailBodyYaw = 0.0F;
    private boolean tailBodyYawInit = false;
    private float wingPhase = 0.0F;
    private float prevWingPhase = 0.0F;
    private float tailWindPhase = 0.0F;
    private float prevTailWindPhase = 0.0F;
    private float flapAmplitude = 1.0F;
    private float prevFlapAmplitude = 1.0F;
    private float pitchRate = 0.0F;
    private float prevPitchRate = 0.0F;
    private float lastRiderPitch = 0.0F;
    private boolean riderPitchInitialized = false;
    private int recentDiveTicks = 0;

    private int airborneTicks = 0;
    private double peakDescentSpeed = 0.0D;
    private double peakImpactSpeed = 0.0D;
    private float peakRecentDiveMomentum = 0.0F;
    private int touchdownTicks = 0;
    private float touchdownProgress = 0.0F;
    private float prevTouchdownProgress = 0.0F;
    private float touchdownStrength = 0.0F;
    private float activeHeavyLandingFactor = 0.0F;
    private boolean touchdownShockwaveActive = false;
    private int heavyLandingSeq = 0;
    private int heavyLandingCooldown = 0;
    private float lastHeavyLandingStrength = 0.0F;
    private double lastHeavyLandingX = 0.0D;
    private double lastHeavyLandingY = 0.0D;
    private double lastHeavyLandingZ = 0.0D;
    private float walkWeight = 0.0F;
    private float prevWalkWeight = 0.0F;
    private float walkPhase = 0.0F;
    private float prevWalkPhase = 0.0F;
    private float groundBodyBlend = 0.0F;
    private float prevGroundBodyBlend = 0.0F;
    private float airBlend = 0.0F;
    private float prevAirBlend = 0.0F;
    private boolean groundedWithGrace = false;
    private int walkHoldTicks = 0;
    private int offGroundGroundTicks = 0;
    private int groundedStableTicks = 0;
    private double smoothedWalkSpeed = 0.0D;
    private double stepDistAccum = 0.0D;
    private int stepSoundCooldown = 0;
    private double lastStepX = 0.0D;
    private double lastStepY = 0.0D;
    private double lastStepZ = 0.0D;
    private boolean stepPosInit = false;
    private final LandingShockwave landingImpact = new LandingShockwave();

    private float modelHeadYawDeg = 0.0F;
    private float modelHeadPitchDeg = 0.0F;
    private float modelHeadRollDeg = 0.0F;
    private long modelHeadSampleTime = -1L;
    private float smoothHeadYaw = 0.0F;
    private float prevSmoothHeadYaw = 0.0F;
    private float smoothHeadPitch = 0.0F;
    private float prevSmoothHeadPitch = 0.0F;
    private float smoothHeadRoll = 0.0F;
    private float prevSmoothHeadRoll = 0.0F;

    public void clearResidualAirborneAnimStates() {
        this.wingFold = 0.0F;
        this.prevWingFold = 0.0F;
        this.glideFactor = 0.0F;
        this.prevGlideFactor = 0.0F;
        this.hoverFactor = 0.0F;
        this.prevHoverFactor = 0.0F;
        this.flareFactor = 0.0F;
        this.prevFlareFactor = 0.0F;
        this.climbFactor = 0.0F;
        this.prevClimbFactor = 0.0F;
        this.landingFactor = 0.0F;
        this.prevLandingFactor = 0.0F;
        this.recentDiveTicks = 0;
        for (int i = 0; i < TAIL_SEGMENTS; i++) {
            this.tailSegYaw[i] = 0.0F;
            this.prevTailSegYaw[i] = 0.0F;
            this.tailSegPitch[i] = 0.0F;
            this.prevTailSegPitch[i] = 0.0F;
            this.tailSegRoll[i] = 0.0F;
            this.prevTailSegRoll[i] = 0.0F;
        }
        this.tailBodyYawInit = false;
    }

    public void updateTouchdownAndGroundWalk(
            TamableAnimal self,
            DragonFlightPhysics physics,
            DragonHoverRecallHandler hoverRecall,
            DragonRescueHandler rescueHandler
    ) {
        this.prevTouchdownProgress = this.touchdownProgress;
        this.prevWalkWeight = this.walkWeight;
        this.prevWalkPhase = this.walkPhase;
        this.prevGroundBodyBlend = this.groundBodyBlend;
        if (this.heavyLandingCooldown > 0) {
            this.heavyLandingCooldown--;
        }

        boolean syncedAirborne = self.level().isClientSide
                ? isSyncedAirborne(self)
                : (hoverRecall.isHoverPlatformMode() || hoverRecall.isOrbitMode());
        boolean stableGround = self.onGround()
                && !syncedAirborne
                && !self.isInWater()
                && !self.isInLava()
                && !IafCompat.dragon(self).iaf$isModelDead()
                && !IafCompat.dragon(self).iaf$isGoingUp()
                && !hoverRecall.isWhistleRecallActive()
                && !rescueHandler.isAnyRescueActive();
        if (stableGround) {
            this.groundedStableTicks = Math.min(this.groundedStableTicks + 1, 20);
        } else {
            this.groundedStableTicks = 0;
        }

        boolean currentlyAirborne = !self.isInWater()
                && !self.isInLava()
                && !IafCompat.dragon(self).iaf$isModelDead()
                && (syncedAirborne
                || (!self.onGround()
                && (IafCompat.dragon(self).iaf$isFlying()
                || IafCompat.dragon(self).iaf$isHovering()
                || IafCompat.dragon(self).iaf$getFlyProgress() > 0.5F
                || IafCompat.dragon(self).iaf$getHoverProgress() > 0.5F
                || this.airborneTicks > 0)));

        if (currentlyAirborne) {
            this.airborneTicks = Math.min(this.airborneTicks + 1, 200);
            double descent = Math.max(0.0D, Math.max(-physics.getRealVerticalSpeed(), -self.getDeltaMovement().y));
            this.peakDescentSpeed = Math.max(this.peakDescentSpeed * 0.94D, descent);
            this.peakImpactSpeed = Math.max(this.peakImpactSpeed * 0.94D, physics.getRealSpeed());
            this.peakRecentDiveMomentum = Math.max(
                    this.peakRecentDiveMomentum * 0.94F,
                    physics.getDiveMomentum()
            );
            this.landingImpact.updateAirborneDescent(self, physics);
        } else if (self.onGround() && !self.isInWater() && !self.isInLava() && !IafCompat.dragon(self).iaf$isModelDead()) {
            if (this.airborneTicks >= 5 && !self.isOrderedToSit() && !IafCompat.dragon(self).iaf$isSleeping()) {
                this.touchdownTicks = TOUCHDOWN_DURATION;
                this.touchdownProgress = 0.0F;
                this.prevTouchdownProgress = 0.0F;

                double descentScore = (this.peakDescentSpeed - 0.24D) / 0.62D;
                double fastLandingScore = (this.peakImpactSpeed - 0.72D) / 1.10D;
                float heavyFactor = Mth.clamp(
                        (float) Math.max(descentScore, fastLandingScore * 0.78D)
                                + this.peakRecentDiveMomentum * 0.45F,
                        0.0F,
                        1.0F
                );
                float sizeWeight = Mth.clamp((IafCompat.dragon(self).iaf$getRenderSize() / 3.0F - 0.7F) * 0.14F, 0.0F, 0.22F);
                if (this.peakDescentSpeed >= 0.22D) {
                    heavyFactor = Mth.clamp(heavyFactor + sizeWeight, 0.0F, 1.0F);
                }

                double dropHeight = this.landingImpact.getCurrentDropHeight(self);
                boolean validDrop = dropHeight >= LandingShockwave.MIN_DROP_HEIGHT;

                this.activeHeavyLandingFactor = validDrop ? heavyFactor : 0.0F;
                this.touchdownShockwaveActive = validDrop;
                this.touchdownStrength = Mth.clamp(
                        0.68F + (float) (this.peakDescentSpeed * 0.75D) + heavyFactor * 0.25F,
                        0.68F,
                        1.0F
                );

                if (self.level().isClientSide) {
                    if (validDrop && DraconicImpulseConfig.isHeavyLandingShockwaveEnabled()) {
                        float effectiveHeavy = Math.max(heavyFactor, Mth.clamp((float) ((dropHeight - 3.5D) / 14.0D), 0.12F, 1.0F));
                        this.activeHeavyLandingFactor = effectiveHeavy;
                        spawnTouchdownDustAndSound(self, this.touchdownStrength, effectiveHeavy);
                        if (this.heavyLandingCooldown <= 0) {
                            this.heavyLandingSeq++;
                            this.heavyLandingCooldown = 20;
                            this.lastHeavyLandingStrength = effectiveHeavy;
                            this.lastHeavyLandingX = self.getX();
                            this.lastHeavyLandingY = self.getY();
                            this.lastHeavyLandingZ = self.getZ();
                        }
                    }
                } else if (validDrop) {
                    float effectiveHeavy = Math.max(heavyFactor, Mth.clamp((float) ((dropHeight - 3.5D) / 14.0D), 0.12F, 1.0F));
                    if (DraconicImpulseConfig.isLandingKnockbackEnabled()) {
                        applyServerLandingKnockback(self, effectiveHeavy);
                    }
                    this.landingImpact.applyServerLandingImpactDamage(self, effectiveHeavy);
                }
            }
            this.airborneTicks = 0;
            this.peakDescentSpeed = 0.0D;
            this.peakImpactSpeed = 0.0D;
            this.peakRecentDiveMomentum = 0.0F;
            this.landingImpact.reset();
        } else {
            this.airborneTicks = 0;
            this.peakDescentSpeed = 0.0D;
            this.peakImpactSpeed = 0.0D;
            this.peakRecentDiveMomentum = 0.0F;
            this.landingImpact.reset();
        }

        if (this.groundedStableTicks >= 2) {
            boolean hasResidualFlight = IafCompat.dragon(self).iaf$isFlying()
                    || IafCompat.dragon(self).iaf$isHovering()
                    || IafCompat.dragon(self).iaf$getFlyProgress() > 0.0F
                    || IafCompat.dragon(self).iaf$getHoverProgress() > 0.0F
                    || physics.isAerialSprinting()
                    || physics.getBoostFactor() > 0.0F
                    || physics.getDiveMomentum() > 0.0F
                    || physics.isDiving()
                    || physics.isFreeFlightOrientationActive()
                    || this.wingFold > 0.0F
                    || this.glideFactor > 0.0F;
            if (hasResidualFlight) {
                IafCompat.dragon(self).iaf$setFlying(false);
                IafCompat.dragon(self).iaf$setHovering(false);
                IafCompat.dragon(self).iaf$setFlyTicks(0);
                IafCompat.dragon(self).iaf$setHoverTicks(0);
                if (this.groundedStableTicks >= 3) {
                    IafCompat.dragon(self).iaf$setFlyProgress(0.0F);
                    IafCompat.dragon(self).iaf$setHoverProgress(0.0F);
                } else {
                    IafCompat.dragon(self).iaf$setFlyProgress(Math.min(IafCompat.dragon(self).iaf$getFlyProgress(), 2.0F));
                    IafCompat.dragon(self).iaf$setHoverProgress(Math.min(IafCompat.dragon(self).iaf$getHoverProgress(), 2.0F));
                }
                IafCompat.dragon(self).iaf$setPrevAnimProgress(2, Math.min(IafCompat.dragon(self).iaf$getPrevAnimProgress(2, IafCompat.dragon(self).iaf$getHoverProgress()), IafCompat.dragon(self).iaf$getHoverProgress()));
                IafCompat.dragon(self).iaf$setPrevAnimProgress(3, Math.min(IafCompat.dragon(self).iaf$getPrevAnimProgress(3, IafCompat.dragon(self).iaf$getFlyProgress()), IafCompat.dragon(self).iaf$getFlyProgress()));
                float curPitch = IafCompat.dragon(self).iaf$getDragonPitch();
                if (Math.abs(curPitch) > 0.01F) {
                    float nextPitch = Mth.lerp(0.60F, curPitch, 0.0F);
                    IafCompat.dragon(self).iaf$setDragonPitch(Math.abs(nextPitch) < 0.25F ? 0.0F : nextPitch);
                }
                physics.clearResidualFlightStates();
                this.clearResidualAirborneAnimStates();
            }
        }

        boolean flightInactive = !syncedAirborne
                && !IafCompat.dragon(self).iaf$isFlying()
                && !IafCompat.dragon(self).iaf$isHovering()
                && IafCompat.dragon(self).iaf$getFlyProgress() < 3.5F
                && IafCompat.dragon(self).iaf$getHoverProgress() < 3.5F;
        boolean groundEligibleBase = flightInactive
                && !self.isInWater()
                && !self.isInLava()
                && !self.isOrderedToSit()
                && !IafCompat.dragon(self).iaf$isSleeping()
                && IafCompat.dragon(self).iaf$getSleepProgress() < 0.5F
                && !IafCompat.dragon(self).iaf$isModelDead();

        if (self.onGround()) {
            this.offGroundGroundTicks = 0;
        } else if (groundEligibleBase) {
            this.offGroundGroundTicks = Math.min(this.offGroundGroundTicks + 1, 20);
        } else {
            this.offGroundGroundTicks = 20;
        }

        if (this.touchdownTicks > 0) {
            if (this.offGroundGroundTicks > 4 || IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering() || IafCompat.dragon(self).iaf$isModelDead()) {
                this.touchdownTicks = 0;
                this.touchdownProgress = 0.0F;
                this.prevTouchdownProgress = 0.0F;
                this.activeHeavyLandingFactor = 0.0F;
                this.touchdownShockwaveActive = false;
            } else {
                this.touchdownTicks--;
                int elapsed = TOUCHDOWN_DURATION - this.touchdownTicks;
                this.touchdownProgress = Mth.clamp(elapsed / (float) TOUCHDOWN_DURATION, 0.0F, 1.0F);
                if (this.touchdownShockwaveActive && self.level().isClientSide && DraconicImpulseConfig.isHeavyLandingShockwaveEnabled()) {
                    float heavy = this.activeHeavyLandingFactor;
                    if (elapsed == 1 || elapsed == 2) {
                        double ringRadiusMult = 1.0D + elapsed * (0.45D + 0.55D * heavy);
                        spawnExpandingDebrisWave(self, this.touchdownStrength * 0.65F, heavy, ringRadiusMult);
                    } else if (heavy > 0.20F && (elapsed == 4 || elapsed == 6)) {
                        double ringRadiusMult = 1.2D + elapsed * (0.48D + 0.45D * heavy);
                        spawnExpandingDebrisWave(self, heavy * (elapsed == 4 ? 0.72F : 0.45F), heavy, ringRadiusMult);
                    }
                }
            }
        } else {
            this.touchdownProgress = 0.0F;
            this.prevTouchdownProgress = 0.0F;
            this.activeHeavyLandingFactor = 0.0F;
            this.touchdownShockwaveActive = false;
        }

        this.groundedWithGrace = groundEligibleBase
                && (self.onGround() || this.offGroundGroundTicks <= GROUND_OFF_GRACE_TICKS || this.touchdownTicks > 0);

        if (!self.level().isClientSide) {
            tickServerGroundFootsteps(self, physics, groundEligibleBase);
            return;
        }

        boolean isMajorBodyAnimation = IafCompat.dragon(self).iaf$isMajorBodyAnim();

        float targetGroundBody = (this.groundedWithGrace && !isMajorBodyAnimation) ? 1.0F : 0.0F;
        float groundBodyRate = targetGroundBody > this.groundBodyBlend ? 0.34F : 0.24F;
        this.groundBodyBlend = DragonFlightPhysics.approach(this.groundBodyBlend, targetGroundBody, groundBodyRate);

        boolean uncontrolledPassengers = DragonSeats.hasUncontrolledPassengers(self);
        boolean onSolidGround = this.groundedWithGrace && !uncontrolledPassengers && !isMajorBodyAnimation;

        float targetWalk = 0.0F;
        float walkStepRate = 0.0F;
        if (onSolidGround) {
            double dispHoriz = physics.getRealHorizSpeed();
            double velHoriz = self.getDeltaMovement().horizontalDistance();
            double effectiveHoriz = Math.max(dispHoriz, velHoriz * 0.85D);

            Player rider = DragonSeats.getPlayerRider(self);
            boolean riderDriving = rider != null && (Math.abs(rider.zza) > 0.04F || Math.abs(rider.xxa) > 0.04F);
            if (riderDriving) {
                effectiveHoriz = Math.max(effectiveHoriz, 0.075D);
            }

            double speedAlpha = effectiveHoriz > this.smoothedWalkSpeed ? 0.55D : 0.24D;
            this.smoothedWalkSpeed = Mth.lerp(speedAlpha, this.smoothedWalkSpeed, effectiveHoriz);

            boolean activelyWalking = effectiveHoriz > 0.008D || riderDriving;
            if (activelyWalking) {
                this.walkHoldTicks = 7;
            } else if (this.walkHoldTicks > 0) {
                this.walkHoldTicks--;
            }

            if (this.walkHoldTicks > 0 || this.smoothedWalkSpeed > 0.008D) {
                double drivenSpeed = Math.max(this.smoothedWalkSpeed, this.walkHoldTicks > 0 ? 0.065D : 0.0D);
                targetWalk = Mth.clamp((float) ((drivenSpeed - 0.006D) / 0.095D), 0.0F, 1.0F);
                if (this.walkHoldTicks > 0) {
                    targetWalk = Math.max(targetWalk, 0.72F);
                }
                float sizeScale = Mth.clamp(IafCompat.dragon(self).iaf$getRenderSize() / 3.0F, 0.45F, 2.6F);
                walkStepRate = Mth.clamp((float) (drivenSpeed * (1.72D / Math.sqrt(sizeScale))), 0.13F, 0.48F);
            }
        } else {
            this.walkHoldTicks = 0;
            this.smoothedWalkSpeed = 0.0D;
        }

        float blendRate = targetWalk > this.walkWeight ? 0.26F : 0.14F;
        this.walkWeight = DragonFlightPhysics.approach(this.walkWeight, targetWalk, blendRate);
        this.walkPhase += walkStepRate * (0.35F + 0.65F * this.walkWeight)
                * DraconicImpulseConfig.getWalkAnimationSpeedMultiplier();
        if (this.walkPhase > 628.3185F) {
            this.walkPhase -= 628.3185F;
            this.prevWalkPhase -= 628.3185F;
        }
    }

    private void tickServerGroundFootsteps(TamableAnimal self, DragonFlightPhysics physics, boolean groundEligible) {
        double x = self.getX();
        double y = self.getY();
        double z = self.getZ();
        double stepHoriz = 0.0D;
        double stepDy = 0.0D;
        if (this.stepPosInit) {
            double rawHoriz = Math.hypot(x - this.lastStepX, z - this.lastStepZ);
            stepDy = Math.abs(y - this.lastStepY);
            if (rawHoriz <= 5.0D) {
                stepHoriz = rawHoriz;
            }
        } else {
            this.stepPosInit = true;
        }
        this.lastStepX = x;
        this.lastStepY = y;
        this.lastStepZ = z;

        if (this.stepSoundCooldown > 0) {
            this.stepSoundCooldown--;
        }
        Level level = self.level();
        BlockPos below = BlockPos.containing(x, y - 0.25D, z);
        BlockState state = level.getBlockState(below);
        if (state.isAir()) {
            BlockPos lower = below.below();
            BlockState lowerState = level.getBlockState(lower);
            if (!lowerState.isAir()) {
                below = lower;
                state = lowerState;
            }
        }
        double groundDist = self.onGround() ? 0.0D : DragonPlatform.findSolidGroundDistance(self, 2);
        boolean nearGround = self.onGround()
                || this.offGroundGroundTicks <= GROUND_OFF_GRACE_TICKS
                || (groundDist >= 0.0D && groundDist <= 1.25D)
                || (self.getControllingPassenger() instanceof Player && stepDy < 0.65D && !state.isAir());
        if (!groundEligible || !nearGround) {
            this.stepDistAccum = 0.0D;
            return;
        }
        double horiz = Math.max(physics.getRealHorizSpeed(), stepHoriz);
        if (horiz < 0.025D) {
            return;
        }

        int stage = Mth.clamp(IafCompat.dragon(self).iaf$getDragonStage(), 1, 5);
        float renderSize = Math.max(0.5F, IafCompat.dragon(self).iaf$getRenderSize());
        double strideLen = Mth.clamp(0.95D + renderSize * 0.30D, 1.05D, 3.10D);
        int minCooldown = Mth.clamp(5 + stage * 2, 6, 15);

        this.stepDistAccum += Math.min(horiz, 0.80D);
        if (this.stepDistAccum < strideLen || this.stepSoundCooldown > 0) {
            return;
        }
        this.stepDistAccum = 0.0D;
        this.stepSoundCooldown = minCooldown;

        float sizeNorm = Mth.clamp((stage - 1) / 4.0F * 0.65F + Mth.clamp((renderSize - 0.8F) / 5.5F, 0.0F, 1.0F) * 0.35F, 0.0F, 1.0F);
        float jitter = (self.getRandom().nextFloat() - 0.5F) * 0.08F;
        double soundY = y + Mth.clamp(renderSize * 0.12D, 0.35D, 2.20D);

        if (stage <= 2) {
            float vol = 0.45F + sizeNorm * 0.40F;
            float pitch = Mth.clamp(0.96F - sizeNorm * 0.24F + jitter, 0.68F, 1.05F);
            level.playSound(null, x, soundY, z, SoundEvents.RAVAGER_STEP, SoundSource.NEUTRAL, vol, pitch);
        } else if (stage == 3) {
            level.playSound(null, x, soundY, z, SoundEvents.RAVAGER_STEP, SoundSource.NEUTRAL, 0.95F, 0.68F + jitter);
            level.playSound(null, x, soundY, z, SoundEvents.WARDEN_STEP, SoundSource.NEUTRAL, 0.62F, 0.62F + jitter);
        } else {
            float heavyNorm = Mth.clamp((sizeNorm - 0.60F) / 0.40F, 0.0F, 1.0F);
            float wardenVol = 1.10F + heavyNorm * 0.55F;
            float wardenPitch = Mth.clamp(0.56F - heavyNorm * 0.16F + jitter, 0.36F, 0.64F);
            float ravagerVol = 0.95F + heavyNorm * 0.45F;
            float ravagerPitch = Mth.clamp(0.52F - heavyNorm * 0.12F + jitter, 0.36F, 0.58F);
            level.playSound(null, x, soundY, z, SoundEvents.WARDEN_STEP, SoundSource.NEUTRAL, wardenVol, wardenPitch);
            level.playSound(null, x, soundY, z, SoundEvents.RAVAGER_STEP, SoundSource.NEUTRAL, ravagerVol, ravagerPitch);
        }

        if (!state.isAir()) {
            SoundType st = state.getSoundType(level, below, self);
            float blockVol = Mth.clamp(0.32F + sizeNorm * 0.45F, 0.32F, 0.80F);
            float blockPitch = Mth.clamp(st.getPitch() * (0.88F - sizeNorm * 0.28F) + jitter * 0.5F, 0.42F, 0.95F);
            level.playSound(null, x, soundY, z, st.getStepSound(), SoundSource.NEUTRAL, blockVol, blockPitch);
        }
    }

    private static void applyServerLandingKnockback(TamableAnimal self, float heavyFactor) {
        float scale = Mth.clamp(IafCompat.dragon(self).iaf$getRenderSize() / 3.0F, 0.55F, 2.8F);
        double radius = Mth.clamp(scale * (2.9D + 2.6D * heavyFactor), 3.0D, 9.0D);
        AABB box = self.getBoundingBox().inflate(radius, 2.4D, radius);

        List<LivingEntity> nearby = self.level().getEntitiesOfClass(LivingEntity.class, box, target -> {
            if (target == self || !target.isAlive() || self.hasPassenger(target)) {
                return false;
            }
            if (target == self.getOwner()) {
                return false;
            }
            if (target instanceof Player p && (p.isCreative() || p.isSpectator())) {
                return false;
            }
            if (target instanceof TamableAnimal pet
                    && pet.getOwnerUUID() != null
                    && self.getOwnerUUID() != null
                    && pet.getOwnerUUID().equals(self.getOwnerUUID())) {
                return false;
            }
            if (DragonFriendlyFire.isProtectedAlly(self, self.getOwner(), self.getOwnerUUID(), target)) {
                return false;
            }
            return true;
        });

        for (LivingEntity target : nearby) {
            double dx = target.getX() - self.getX();
            double dz = target.getZ() - self.getZ();
            double distSqr = dx * dx + dz * dz;
            if (distSqr > radius * radius) {
                continue;
            }
            double dist = Math.sqrt(Math.max(distSqr, 1.0E-4D));
            double falloff = 1.0D - (dist / radius);
            double horizPush = (0.32D + 0.58D * heavyFactor) * falloff * Mth.clamp(scale * 0.72F, 0.65F, 1.45F);
            double vertPush = (0.14D + 0.24D * heavyFactor) * falloff;

            target.push((dx / dist) * horizPush, vertPush, (dz / dist) * horizPush);
            target.hurtMarked = true;
        }
    }

    private static void spawnTouchdownDustAndSound(TamableAnimal self, float strength, float heavyFactor) {
        Level level = self.level();
        float scale = Mth.clamp(IafCompat.dragon(self).iaf$getRenderSize() / 3.0F, 0.45F, 2.5F);
        float pitch = Mth.clamp(0.84F - scale * 0.16F - heavyFactor * 0.14F, 0.42F, 0.92F);
        float vol = Mth.clamp((0.58F + 0.35F * scale) * strength, 0.45F, 1.45F);

        level.playLocalSound(self.getX(), self.getY(), self.getZ(),
                SoundEvents.GENERIC_BIG_FALL, SoundSource.NEUTRAL, vol, pitch, false);
        level.playLocalSound(self.getX(), self.getY(), self.getZ(),
                SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, vol * 0.55F, 0.68F, false);

        if (heavyFactor > 0.12F) {
            float boomVol = Mth.clamp(0.45F + 0.65F * heavyFactor * Mth.clamp(scale * 0.75F, 0.65F, 1.35F), 0.35F, 1.25F);
            float boomPitch = Mth.clamp(0.56F - heavyFactor * 0.14F - scale * 0.04F, 0.36F, 0.62F);
            level.playLocalSound(self.getX(), self.getY(), self.getZ(),
                    SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, boomVol, boomPitch, false);
            level.playLocalSound(self.getX(), self.getY(), self.getZ(),
                    SoundEvents.IRON_GOLEM_HURT, SoundSource.NEUTRAL, boomVol * 0.65F, 0.46F, false);
        }

        spawnExpandingDebrisWave(self, strength, heavyFactor, 1.0D);
    }

    private static void spawnExpandingDebrisWave(
            TamableAnimal self,
            float strength,
            float heavyFactor,
            double ringRadiusMult
    ) {
        Level level = self.level();
        BlockPos centerBelow = BlockPos.containing(self.getX(), self.getY() - 0.25D, self.getZ());
        BlockState fallbackState = level.getBlockState(centerBelow);
        if (fallbackState.isAir()) {
            fallbackState = level.getBlockState(centerBelow.below());
        }
        if (fallbackState.isAir() || !fallbackState.getFluidState().isEmpty()) {
            return;
        }

        float scale = Mth.clamp(IafCompat.dragon(self).iaf$getRenderSize() / 3.0F, 0.45F, 2.6F);
        RandomSource rand = level.random;
        double baseY = self.getY() + 0.08D;

        int debrisCount = (int) ((12 + 22 * heavyFactor) * scale * Mth.clamp(strength, 0.35F, 1.2F));
        for (int i = 0; i < debrisCount; i++) {
            float angle = (i / (float) Math.max(1, debrisCount)) * Mth.TWO_PI + (rand.nextFloat() - 0.5F) * 0.35F;
            double radius = (0.60D + rand.nextDouble() * 0.85D) * scale * ringRadiusMult;
            double cosA = Mth.cos(angle);
            double sinA = Mth.sin(angle);
            double px = self.getX() + cosA * radius;
            double pz = self.getZ() + sinA * radius;

            BlockPos samplePos = BlockPos.containing(px, self.getY() - 0.25D, pz);
            BlockState sampleState = level.getBlockState(samplePos);
            if (sampleState.isAir() || !sampleState.getFluidState().isEmpty()) {
                sampleState = level.getBlockState(samplePos.below());
                if (sampleState.isAir() || !sampleState.getFluidState().isEmpty()) {
                    sampleState = fallbackState;
                }
            }

            BlockParticleOption debris = new BlockParticleOption(ParticleTypes.BLOCK, sampleState);
            double outVel = (0.14D + rand.nextDouble() * 0.28D + heavyFactor * 0.24D) * strength * (0.72D + 0.28D * scale);
            double vy = (0.15D + rand.nextDouble() * 0.28D + heavyFactor * 0.22D) * strength;
            level.addParticle(debris, px, baseY, pz, cosA * outVel, vy, sinA * outVel);
        }

        int smokeCount = (int) ((8 + 14 * heavyFactor) * scale * Mth.clamp(strength, 0.35F, 1.1F));
        for (int i = 0; i < smokeCount; i++) {
            float angle = (i / (float) Math.max(1, smokeCount)) * Mth.TWO_PI + rand.nextFloat() * 0.35F;
            double radius = (0.75D + rand.nextDouble() * 0.70D) * scale * ringRadiusMult;
            double cosA = Mth.cos(angle);
            double sinA = Mth.sin(angle);
            double px = self.getX() + cosA * radius;
            double pz = self.getZ() + sinA * radius;

            double outVel = (0.09D + rand.nextDouble() * 0.14D + heavyFactor * 0.18D) * strength;
            double vy = 0.03D + rand.nextDouble() * (0.055D + 0.065D * heavyFactor) * strength;
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, px, baseY + 0.08D, pz, cosA * outVel, vy, sinA * outVel);

            if (heavyFactor > 0.25F && (i & 1) == 0) {
                level.addParticle(ParticleTypes.POOF, px, baseY + 0.12D, pz, cosA * outVel * 1.45D, vy * 1.35D, sinA * outVel * 1.45D);
            }
        }
    }

    public void updateFlightAnimationState(
            TamableAnimal self,
            DragonFlightPhysics physics,
            DragonRescueHandler rescueHandler
    ) {
        this.prevGlideFactor = this.glideFactor;
        this.prevWingFold = this.wingFold;
        this.prevHoverFactor = this.hoverFactor;
        this.prevFlareFactor = this.flareFactor;
        this.prevClimbFactor = this.climbFactor;
        this.prevLandingFactor = this.landingFactor;
        this.prevBreathFactor = this.breathFactor;
        this.prevLookYaw = this.lookYaw;
        this.prevLookPitch = this.lookPitch;
        this.prevNeckTurn = this.neckTurn;
        this.prevTailTurn = this.tailTurn;
        this.prevWingPhase = this.wingPhase;
        this.prevTailWindPhase = this.tailWindPhase;
        this.prevFlapAmplitude = this.flapAmplitude;
        this.prevPitchRate = this.pitchRate;
        this.prevAirBlend = this.airBlend;
        System.arraycopy(this.tailSegYaw, 0, this.prevTailSegYaw, 0, TAIL_SEGMENTS);
        System.arraycopy(this.tailSegPitch, 0, this.prevTailSegPitch, 0, TAIL_SEGMENTS);
        System.arraycopy(this.tailSegRoll, 0, this.prevTailSegRoll, 0, TAIL_SEGMENTS);

        LivingEntity controller = self.getControllingPassenger();
        boolean syncedAirborne = isSyncedAirborne(self);
        boolean isAirborne = !self.isInWater()
                && !self.isInLava()
                && !IafCompat.dragon(self).iaf$isModelDead()
                && (syncedAirborne
                || (!self.onGround() && (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering()
                || IafCompat.dragon(self).iaf$getFlyProgress() > 1.0F || IafCompat.dragon(self).iaf$getHoverProgress() > 1.0F)));

        float targetAirBlend = isAirborne ? 1.0F : 0.0F;
        if (isAirborne && this.airBlend < 0.35F) {
            this.airBlend = 0.35F;
        }
        this.airBlend = DragonFlightPhysics.approach(this.airBlend, targetAirBlend, isAirborne ? 0.24F : 0.28F);

        float targetBreath = 0.0F;
        if (!IafCompat.dragon(self).iaf$isModelDead()
                && (IafCompat.dragon(self).iaf$isBreathingFire()
                || IafCompat.dragon(self).iaf$getFireBreathProgress() > 0.1F
                || IafCompat.dragon(self).iaf$getBurnProgress() > 0
                || IafCompat.dragon(self).iaf$isFirechargeAnim())) {
            targetBreath = 1.0F;
        }
        this.breathFactor = DragonFlightPhysics.approach(
                this.breathFactor,
                targetBreath,
                targetBreath > this.breathFactor ? 0.38F : 0.20F
        );

        float targetGlide = 0.0F;
        float targetFold = 0.0F;
        float targetHover = 0.0F;
        float targetFlare = 0.0F;
        float targetClimb = 0.0F;
        float targetLanding = 0.0F;
        float targetLookYaw = 0.0F;
        float targetLookPitch = 0.0F;
        float targetNeckTurn = 0.0F;
        float targetTailTurn = 0.0F;
        float targetFlapAmp = 1.0F;
        float wingPhaseRate = 0.26F;
        float rawPitchRate = 0.0F;

        boolean orbitActive = self instanceof DragonPlatformAccess p && p.draconicimpulse$isOrbitMode();
        if (orbitActive && !IafCompat.dragon(self).iaf$isModelDead()) {
            int orbitDir = ((DragonPlatformAccess) self).draconicimpulse$getOrbitDirection();
            targetLookYaw = orbitDir * 12.0F;
            targetLookPitch = 0.0F;
        } else if (controller instanceof Player rider && !IafCompat.dragon(self).iaf$isModelDead()) {
            float maxYaw = targetBreath > 0.1F ? 65.0F : 52.0F;
            float minPitch = targetBreath > 0.1F ? -58.0F : -42.0F;
            float maxPitch = targetBreath > 0.1F ? 60.0F : 45.0F;

            if (physics.isFreeFlightActive()) {
                Quaternionf localDelta = new Quaternionf(physics.getBodyQuatRef())
                        .conjugate()
                        .mul(physics.getFlightQuatRef());
                Vector3f localAim = new Vector3f(0.0F, 0.0F, 1.0F).rotate(localDelta);
                float relYaw = (float) (Mth.atan2(-localAim.x(), localAim.z()) * Mth.RAD_TO_DEG);
                float relPitch = (float) (-Math.asin(Mth.clamp(localAim.y(), -1.0F, 1.0F)) * Mth.RAD_TO_DEG);
                targetLookYaw = Mth.clamp(relYaw * 1.45F, -maxYaw, maxYaw);
                targetLookPitch = Mth.clamp(relPitch * 1.35F, minPitch, maxPitch);
            } else {
                targetLookYaw = Mth.clamp(Mth.wrapDegrees(rider.getYHeadRot() - self.yBodyRot), -maxYaw, maxYaw);
                targetLookPitch = Mth.clamp(rider.getXRot() - IafCompat.dragon(self).iaf$getDragonPitch(), minPitch, maxPitch);
            }
        }

        if (isAirborne && controller instanceof Player rider) {
            double speed = physics.getRealSpeed();
            double horiz = physics.getRealHorizSpeed();
            double dy = physics.getRealVerticalSpeed();
            double velY = self.getDeltaMovement().y;
            float pitch = physics.getEffectivePitchDegrees(rider);

            if (physics.isFreeFlightActive()) {
                rawPitchRate = Mth.clamp(physics.getTickMousePitchRate(), -18.0F, 18.0F);
            } else if (!this.riderPitchInitialized) {
                this.lastRiderPitch = pitch;
                this.riderPitchInitialized = true;
            } else {
                rawPitchRate = Mth.clamp(pitch - this.lastRiderPitch, -18.0F, 18.0F);
                this.lastRiderPitch = pitch;
            }

            boolean localRider = rider.isLocalPlayer();
            boolean holdingForward = localRider
                    ? rider.zza > DragonFlightPhysics.FORWARD_INPUT_THRESHOLD
                    : horiz > 0.22D;
            boolean pressingBack = localRider && rider.zza < -DragonFlightPhysics.FORWARD_INPUT_THRESHOLD;
            float inversion = physics.getInversionFactor(1.0F);
            boolean upright = inversion < 0.35F;

            if (physics.isDiving() || this.wingFold > 0.35F) {
                this.recentDiveTicks = 20;
            } else if (this.recentDiveTicks > 0) {
                this.recentDiveTicks--;
            }

            if (upright && physics.getRollTicks() <= 0
                    && dy <= 0.08D && horiz < 0.90D && pitch < 28.0F) {
                double groundDist = findSolidGroundDistance(self, 5);
                if (groundDist >= 0.0D && groundDist <= 5.2D) {
                    float prox = Mth.clamp((float) (1.0D - groundDist / 5.2D), 0.0F, 1.0F);
                    float descentBias = (dy < -0.015D || IafCompat.dragon(self).iaf$isGoingDown() || !holdingForward) ? 1.0F : 0.65F;
                    targetLanding = prox * descentBias;
                }
            }

            double effectiveAscent = Math.max(dy, velY);
            boolean noseUpClimbing = holdingForward && pitch < -10.0F && (effectiveAscent > 0.025D || upright);
            boolean activelyClimbing = IafCompat.dragon(self).iaf$isGoingUp()
                    || (effectiveAscent > 0.055D && upright)
                    || (noseUpClimbing && upright);
            if (activelyClimbing) {
                float pitchClimb = Mth.clamp((-pitch - 8.0F) / 38.0F, 0.0F, 1.0F);
                float dyClimb = Mth.clamp((float) (effectiveAscent / 0.34D), 0.0F, 1.0F);
                float spaceClimb = IafCompat.dragon(self).iaf$isGoingUp() ? 0.92F : 0.0F;
                targetClimb = Mth.clamp(Math.max(spaceClimb, Math.max(pitchClimb, dyClimb)), 0.0F, 1.0F);
            }

            boolean sharpDivePullOut = this.recentDiveTicks > 0
                    && rawPitchRate < -3.2F
                    && speed > 0.85D
                    && !IafCompat.dragon(self).iaf$isGoingUp()
                    && targetClimb < 0.35F;
            boolean airBraking = (!holdingForward && speed > 0.58D && !activelyClimbing)
                    || (pressingBack && speed > 0.32D);

            if (sharpDivePullOut) {
                float rateStrength = Mth.clamp((-rawPitchRate - 2.2F) / 6.5F, 0.0F, 1.0F);
                targetFlare = Math.max(targetFlare, rateStrength * 0.78F);
            }
            if (airBraking) {
                float brakeSpeed = Mth.clamp((float) ((speed - 0.32D) / 0.95D), 0.0F, 1.0F);
                float backBoost = pressingBack ? 1.0F : 0.82F;
                targetFlare = Math.max(targetFlare, brakeSpeed * backBoost);
            }
            if (targetClimb > 0.15F) {
                targetFlare *= Mth.clamp(1.0F - targetClimb * 0.90F, 0.0F, 1.0F);
            }

            boolean pullingUp = activelyClimbing || IafCompat.dragon(self).iaf$isGoingUp() || pitch < -8.0F || targetFlare > 0.45F || targetLanding > 0.40F;
            if (!pullingUp && holdingForward) {
                if (physics.isDiving() || (pitch > 12.0F && dy < -0.04D)) {
                    float pitchFactor = Mth.clamp((pitch - 12.0F) / 38.0F, 0.0F, 1.0F);
                    float descentFactor = Mth.clamp((float) ((-dy - 0.04D) / 0.50D), 0.0F, 1.0F);
                    float sprintFoldCap = Mth.lerp(physics.getBoostFactor(), 0.58F, 1.0F);
                    targetFold = Mth.clamp(
                            Math.max(pitchFactor * 0.85F, descentFactor * 0.80F)
                                    + physics.getDiveMomentum() * 0.45F,
                            0.0F,
                            sprintFoldCap
                    );
                } else if (physics.isAerialSprinting() && physics.getDiveMomentum() > 0.25F && pitch > 4.0F) {
                    targetFold = Mth.clamp((physics.getDiveMomentum() - 0.25F) * 0.80F, 0.0F, 0.55F);
                } else if (physics.getBoostFactor() > 0.25F && pitch > -6.0F) {
                    targetFold = physics.getBoostFactor() * 0.22F;
                }
            }

            if (!activelyClimbing && targetClimb < 0.15F && targetFlare < 0.55F && targetLanding < 0.45F
                    && (horiz > 0.52D || speed > 0.60D || inversion > 0.35F)) {
                targetGlide = Mth.clamp((float) ((speed - 0.52D) / 0.78D), 0.0F, 1.0F);
                targetGlide = Math.max(targetGlide, physics.getBoostFactor() * 0.80F);
                if (inversion > 0.35F) {
                    targetGlide = Math.max(targetGlide, inversion * 0.85F);
                }
                targetGlide *= (1.0F - targetFlare * 0.75F) * (1.0F - targetLanding * 0.85F);
            }
            targetGlide = Math.max(targetGlide, targetFold);
            targetGlide *= (1.0F - Mth.clamp(targetClimb * 1.15F, 0.0F, 1.0F));

            float slowness = 1.0F - Mth.clamp((float) ((horiz - 0.14D) / 0.48D), 0.0F, 1.0F);
            if (!holdingForward && !airBraking) {
                slowness = Math.max(slowness, 0.85F);
            }
            targetHover = Mth.clamp(slowness * (1.0F - targetFold) * (1.0F - targetFlare * 0.85F), 0.0F, 1.0F);

            float bankNorm = Mth.clamp(physics.getBankAngle() / DragonFlightPhysics.MAX_BANK_ANGLE, -1.0F, 1.0F);
            float yawRateNorm = Mth.clamp(
                    (physics.isFreeFlightActive() ? physics.getTickMouseYawRate() : physics.getLastYawDelta()) / 10.0F,
                    -1.0F,
                    1.0F
            );
            targetNeckTurn = Mth.clamp(bankNorm * 0.70F + yawRateNorm * 0.55F, -1.0F, 1.0F);
            targetTailTurn = Mth.clamp(bankNorm * 0.90F + yawRateNorm * 0.25F, -1.0F, 1.0F);

            float nonFlapSuppression = Mth.clamp(1.0F - Math.max(targetFold, targetFlare * 0.88F), 0.0F, 1.0F);
            float cruiseDamping = Mth.lerp(targetGlide, 1.0F, 0.14F);
            float activeBeatNeed = Math.max(Math.max(targetHover, targetClimb), Math.max(targetLanding * 1.05F, cruiseDamping));
            targetFlapAmp = Mth.clamp(activeBeatNeed * nonFlapSuppression, 0.0F, 1.0F);
            if (targetClimb > 0.15F) {
                float minClimbFlap = Mth.clamp(0.75F + 0.25F * targetClimb, 0.0F, 1.0F);
                targetFlapAmp = Math.max(targetFlapAmp, minClimbFlap);
            }

            float basePhaseRate = Mth.lerp(targetGlide,
                    0.30F + targetHover * 0.07F + targetClimb * 0.16F + targetLanding * 0.15F,
                    0.14F);
            wingPhaseRate = basePhaseRate * (0.30F + 0.70F * nonFlapSuppression);
            if (targetClimb > 0.15F) {
                wingPhaseRate = Math.max(wingPhaseRate, 0.36F + 0.14F * targetClimb);
            }
        } else {
            this.riderPitchInitialized = false;
            this.recentDiveTicks = 0;
            if (isAirborne) {
                double dy = physics.getRealVerticalSpeed();
                double horiz = physics.getRealHorizSpeed();
                boolean hoverPlatform = self instanceof DragonPlatformAccess p && p.draconicimpulse$isHoverPlatformMode();
                boolean orbiting = self instanceof DragonPlatformAccess p && p.draconicimpulse$isOrbitMode();
                if (rescueHandler.isAerialRescueDiving()) {
                    targetFold = 0.96F;
                    targetGlide = 1.0F;
                    targetFlapAmp = 0.08F;
                    wingPhaseRate = 0.14F;
                } else if (dy > 0.05D && !hoverPlatform) {
                    targetClimb = Mth.clamp((float) (dy / 0.35D), 0.0F, 1.0F);
                    targetFlapAmp = Math.max(0.85F, targetClimb);
                    wingPhaseRate = 0.28F + 0.14F * targetClimb;
                } else if (!hoverPlatform && (orbiting || physics.getRealSpeed() > 0.50D)) {
                    double speedRef = Math.max(physics.getRealSpeed(), orbiting ? 0.36D : 0.0D);
                    targetGlide = Mth.clamp((float) ((speedRef - 0.30D) / 0.70D), 0.0F, 0.75F);
                    targetHover = Mth.clamp(1.0F - targetGlide * 1.15F, 0.0F, 1.0F);
                    targetFlapAmp = Mth.lerp(targetGlide, 0.88F, 0.34F);
                    wingPhaseRate = Mth.lerp(targetGlide, 0.25F, 0.18F);
                } else {
                    float slowness = 1.0F - Mth.clamp((float) ((horiz - 0.12D) / 0.38D), 0.0F, 1.0F);
                    targetHover = hoverPlatform ? 1.0F : Math.max(0.82F, slowness);
                    targetFlapAmp = hoverPlatform ? 0.78F : 0.88F;
                    wingPhaseRate = hoverPlatform ? 0.22F : 0.25F;
                }
            } else {
                targetFlapAmp = 0.0F;
                wingPhaseRate = 0.0F;
            }
        }

        this.glideFactor = DragonFlightPhysics.approach(
                this.glideFactor, targetGlide,
                targetGlide > this.glideFactor ? 0.15F : 0.28F);
        this.wingFold = DragonFlightPhysics.approach(
                this.wingFold, targetFold,
                targetFold > this.wingFold ? 0.22F : 0.30F);
        this.hoverFactor = DragonFlightPhysics.approach(
                this.hoverFactor, targetHover,
                targetHover > this.hoverFactor ? 0.16F : 0.20F);
        this.flareFactor = DragonFlightPhysics.approach(
                this.flareFactor, targetFlare,
                targetFlare > this.flareFactor ? 0.28F : 0.22F);
        this.climbFactor = DragonFlightPhysics.approach(
                this.climbFactor, targetClimb,
                targetClimb > this.climbFactor ? 0.34F : 0.20F);
        this.landingFactor = DragonFlightPhysics.approach(
                this.landingFactor, targetLanding,
                targetLanding > this.landingFactor ? 0.22F : 0.18F);
        this.flapAmplitude = DragonFlightPhysics.approach(
                this.flapAmplitude, targetFlapAmp,
                targetFlapAmp > this.flapAmplitude ? 0.28F : 0.18F);
        this.pitchRate = Mth.lerp(0.28F, this.pitchRate, rawPitchRate);

        float lookLerp = this.breathFactor > 0.1F ? 0.36F : 0.24F;
        this.lookYaw = Mth.lerp(lookLerp, this.lookYaw, targetLookYaw);
        this.lookPitch = Mth.lerp(lookLerp, this.lookPitch, targetLookPitch);

        this.neckTurn = Mth.lerp(0.26F, this.neckTurn, targetNeckTurn);
        if (Math.abs(targetNeckTurn) < 0.001F && Math.abs(this.neckTurn) < 0.003F) {
            this.neckTurn = 0.0F;
        }

        float tailForce = (targetTailTurn - this.tailTurn) * 0.14F;
        this.tailTurnVel = (this.tailTurnVel + tailForce) * 0.72F;
        this.tailTurn = Mth.clamp(this.tailTurn + this.tailTurnVel, -1.25F, 1.25F);
        if (Math.abs(targetTailTurn) < 0.001F && Math.abs(this.tailTurn) < 0.003F && Math.abs(this.tailTurnVel) < 0.003F) {
            this.tailTurn = 0.0F;
            this.tailTurnVel = 0.0F;
        }

        float bodyYawDelta = 0.0F;
        if (!this.tailBodyYawInit) {
            this.lastTailBodyYaw = self.yBodyRot;
            this.tailBodyYawInit = true;
        } else {
            bodyYawDelta = Mth.clamp(Mth.wrapDegrees(self.yBodyRot - this.lastTailBodyYaw), -22.0F, 22.0F);
            this.lastTailBodyYaw = self.yBodyRot;
        }

        float baseTailYaw = 0.0F;
        float baseTailPitch = 0.0F;
        float baseTailRoll = 0.0F;
        if (isAirborne) {
            float bankNormAll = Mth.clamp(physics.getBankAngle() / DragonFlightPhysics.MAX_BANK_ANGLE, -1.0F, 1.0F);
            float yawDeltaNorm = Mth.clamp(bodyYawDelta / 7.5F, -1.0F, 1.0F);
            float dragonPitchNorm = Mth.clamp(IafCompat.dragon(self).iaf$getDragonPitch() / 55.0F, -1.0F, 1.0F);
            float dyPitchNorm = Mth.clamp((float) (-physics.getRealVerticalSpeed() / 0.55D), -1.0F, 1.0F);
            float pitchRateNorm = Mth.clamp(this.pitchRate / 10.0F, -1.0F, 1.0F);

            baseTailYaw = Mth.clamp(bankNormAll * 0.80F + yawDeltaNorm * 0.72F, -1.35F, 1.35F);
            baseTailPitch = Mth.clamp(
                    dragonPitchNorm * 0.42F + dyPitchNorm * 0.28F + pitchRateNorm * 0.42F
                            - this.climbFactor * 0.22F - this.flareFactor * 0.34F,
                    -1.15F,
                    1.15F
            );
            baseTailRoll = Mth.clamp(bankNormAll * 0.75F + yawDeltaNorm * 0.25F, -1.15F, 1.15F);
        }

        // Propagate from Tail1 -> Club using previous-tick parent values for continuous inertial lag
        this.tailSegYaw[0] = Mth.lerp(0.36F, this.prevTailSegYaw[0], baseTailYaw);
        this.tailSegPitch[0] = Mth.lerp(0.32F, this.prevTailSegPitch[0], baseTailPitch);
        this.tailSegRoll[0] = Mth.lerp(0.34F, this.prevTailSegRoll[0], baseTailRoll);
        for (int i = 1; i < TAIL_SEGMENTS; i++) {
            float follow = 0.48F - i * 0.03F;
            this.tailSegYaw[i] = Mth.lerp(follow, this.prevTailSegYaw[i], this.prevTailSegYaw[i - 1]);
            this.tailSegPitch[i] = Mth.lerp(follow, this.prevTailSegPitch[i], this.prevTailSegPitch[i - 1]);
            this.tailSegRoll[i] = Mth.lerp(follow, this.prevTailSegRoll[i], this.prevTailSegRoll[i - 1]);
        }

        this.wingPhase += wingPhaseRate * DraconicImpulseConfig.getWingFlapSpeedMultiplier();
        if (this.wingPhase > 628.3185F) {
            this.wingPhase -= 628.3185F;
            this.prevWingPhase -= 628.3185F;
        }
        if (isAirborne) {
            this.tailWindPhase += 0.19F + (float) Mth.clamp(physics.getRealSpeed() * 0.24D, 0.0D, 0.58D);
            // 100 * 2*PI keeps both sin(phase) and cos(phase * 0.78) continuous on wrap
            if (this.tailWindPhase > 628.31853F) {
                this.tailWindPhase -= 628.31853F;
                this.prevTailWindPhase -= 628.31853F;
            }
        }

        this.prevSmoothHeadYaw = this.smoothHeadYaw;
        this.prevSmoothHeadPitch = this.smoothHeadPitch;
        this.prevSmoothHeadRoll = this.smoothHeadRoll;

        float targetHeadYaw = 0.0F;
        float targetHeadPitch = 0.0F;
        float targetHeadRoll = 0.0F;
        if (!IafCompat.dragon(self).iaf$isModelDead()) {
            long gameTime = self.level() != null ? self.level().getGameTime() : 0L;
            boolean hasFreshSample = this.modelHeadSampleTime >= 0L
                    && (gameTime - this.modelHeadSampleTime) <= 4L;
            if (hasFreshSample) {
                targetHeadYaw = this.modelHeadYawDeg;
                targetHeadPitch = this.modelHeadPitchDeg;
                targetHeadRoll = this.modelHeadRollDeg;
            } else {
                float entityHeadRelYaw = Mth.wrapDegrees(self.yHeadRot - self.yBodyRot);
                float neckTurnDeg = this.neckTurn * 29.0F;
                targetHeadYaw = isAirborne
                        ? Mth.clamp(this.lookYaw * 0.68F + neckTurnDeg + entityHeadRelYaw * 0.25F, -75.0F, 75.0F)
                        : Mth.clamp(entityHeadRelYaw * 0.65F + this.lookYaw * 0.35F, -75.0F, 75.0F);
                targetHeadPitch = Mth.clamp(this.lookPitch * 0.62F, -55.0F, 55.0F);
                targetHeadRoll = Mth.clamp(this.neckTurn * 14.5F, -40.0F, 40.0F);
            }
        }

        float headSmoothAlpha = 0.42F;
        this.smoothHeadYaw = Mth.lerp(headSmoothAlpha, this.smoothHeadYaw, targetHeadYaw);
        this.smoothHeadPitch = Mth.lerp(headSmoothAlpha, this.smoothHeadPitch, targetHeadPitch);
        this.smoothHeadRoll = Mth.lerp(headSmoothAlpha, this.smoothHeadRoll, targetHeadRoll);
        if (Math.abs(targetHeadYaw) < 0.02F && Math.abs(this.smoothHeadYaw) < 0.02F) {
            this.smoothHeadYaw = 0.0F;
        }
        if (Math.abs(targetHeadPitch) < 0.02F && Math.abs(this.smoothHeadPitch) < 0.02F) {
            this.smoothHeadPitch = 0.0F;
        }
        if (Math.abs(targetHeadRoll) < 0.02F && Math.abs(this.smoothHeadRoll) < 0.02F) {
            this.smoothHeadRoll = 0.0F;
        }
    }

    public boolean shouldPlayWingFlapSound(
            TamableAnimal self,
            DragonFlightPhysics physics,
            DragonHoverRecallHandler hoverRecall,
            DragonRescueHandler rescueHandler,
            DragonDeathCrashHandler deathCrash
    ) {
        if (self.isSilent()
                || !self.isAlive()
                || self.isRemoved()
                || self.isPassenger()
                || self.onGround()
                || self.isOrderedToSit()
                || self.isInWater()
                || self.isInLava()) {
            return false;
        }
        IafDragon dragon = IafCompat.dragon(self);
        if (dragon.iaf$isModelDead() || dragon.iaf$isSleeping()) {
            return false;
        }
        if (!dragon.iaf$isFlying() && !dragon.iaf$isHovering()) {
            return false;
        }
        if (deathCrash.isFallingCrash() || rescueHandler.isAerialRescueDiving() || physics.isDiving()) {
            return false;
        }

        double dy = physics.getRealVerticalSpeed();
        double velY = self.getDeltaMovement().y;
        boolean takingOff = dragon.iaf$isGoingUp()
                || hoverRecall.isHoverPlatformMode()
                || hoverRecall.isOrbitMode()
                || hoverRecall.isWhistleRecallActive()
                || dy > 0.04D
                || velY > 0.04D;
        if (!takingOff) {
            double groundDist = DragonPlatform.findSolidGroundDistance(self, 2);
            if (groundDist >= 0.0D && groundDist <= 0.65D) {
                return false;
            }
        }

        if (self.level().isClientSide) {
            if (physics.isBarrelRolling()
                    || physics.getInversionFactor(1.0F) > 0.35F
                    || this.wingFold > 0.35F
                    || this.glideFactor > 0.65F
                    || this.flareFactor > 0.55F
                    || this.flapAmplitude < 0.25F) {
                return false;
            }
        }

        double speed = physics.getRealSpeed();
        double horiz = physics.getRealHorizSpeed();
        LivingEntity controller = self.getControllingPassenger();
        if (controller instanceof Player rider) {
            float pitch = physics.getEffectivePitchDegrees(rider);
            double ascent = Math.max(dy, velY);
            boolean climbing = dragon.iaf$isGoingUp()
                    || ascent > 0.06D
                    || (pitch < -12.0F && ascent > 0.025D);
            if (!climbing) {
                if (pitch > 14.0F && (dy < -0.05D || velY < -0.05D || dragon.iaf$isGoingDown())) {
                    return false;
                }
                if (physics.isAerialSprinting()
                        || physics.getBoostFactor() > 0.40F
                        || physics.getDiveMomentum() > 0.30F
                        || speed > 1.05D
                        || horiz > 0.98D) {
                    return false;
                }
                if (dragon.iaf$isGoingDown() && horiz > 0.35D) {
                    return false;
                }
            }
        } else {
            if (dragon.iaf$getDragonPitch() > 14.0F && dy < -0.10D) {
                return false;
            }
            if (!dragon.iaf$isHovering()
                    && !hoverRecall.isHoverPlatformMode()
                    && dy <= 0.04D
                    && speed > 0.52D) {
                return false;
            }
        }
        return true;
    }

    public static double wingSoundY(TamableAnimal self) {
        return self.getY() + Mth.clamp(IafCompat.dragon(self).iaf$getRenderSize() * 0.16D, 0.50D, 2.80D);
    }

    public static float clampWingFlapVolume(TamableAnimal self, float volume) {
        if (volume <= 0.0F) {
            return 0.0F;
        }
        int stage = Mth.clamp(IafCompat.dragon(self).iaf$getDragonStage(), 1, 5);
        return Math.min(volume, 1.10F + (stage - 1) * 0.35F);
    }

    public static float clampRoarVolume(TamableAnimal self, float volume) {
        if (volume <= 0.0F) {
            return 0.0F;
        }
        int stage = Mth.clamp(IafCompat.dragon(self).iaf$getDragonStage(), 1, 5);
        return Math.min(volume, 1.40F + (stage - 1) * 0.45F);
    }

    private static double findSolidGroundDistance(TamableAnimal self, int maxBlocks) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = Mth.floor(self.getX());
        int bz = Mth.floor(self.getZ());
        int startY = Mth.floor(self.getY());
        for (int dy = 0; dy <= maxBlocks; dy++) {
            pos.set(bx, startY - dy, bz);
            BlockState state = self.level().getBlockState(pos);
            if (!state.isAir() && state.getFluidState().isEmpty() && !state.getCollisionShape(self.level(), pos).isEmpty()) {
                return self.getY() - (pos.getY() + 1.0D);
            }
        }
        return -1.0D;
    }

    public float getWingFold() {
        return this.wingFold;
    }

    public float getInterpolatedWingFold(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevWingFold, this.wingFold);
    }

    public float getGlideFactor() {
        return this.glideFactor;
    }

    public float getInterpolatedGlideFactor(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevGlideFactor, this.glideFactor);
    }

    public float getHoverFactor() {
        return this.hoverFactor;
    }

    public float getInterpolatedHoverFactor(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevHoverFactor, this.hoverFactor);
    }

    public float getInterpolatedFlareFactor(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevFlareFactor, this.flareFactor);
    }

    public float getInterpolatedClimbFactor(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevClimbFactor, this.climbFactor);
    }

    public float getInterpolatedLandingFactor(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevLandingFactor, this.landingFactor);
    }

    public float getInterpolatedBreathFactor(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevBreathFactor, this.breathFactor);
    }

    public float getInterpolatedLookYaw(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevLookYaw, this.lookYaw);
    }

    public float getInterpolatedLookPitch(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevLookPitch, this.lookPitch);
    }

    public float getInterpolatedNeckTurn(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevNeckTurn, this.neckTurn);
    }

    public float getInterpolatedTailTurn(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevTailTurn, this.tailTurn);
    }

    public float getInterpolatedTailSegYaw(int segment, float partialTicks) {
        int idx = Mth.clamp(segment, 0, TAIL_SEGMENTS - 1);
        return Mth.lerp(partialTicks, this.prevTailSegYaw[idx], this.tailSegYaw[idx]);
    }

    public float getInterpolatedTailSegPitch(int segment, float partialTicks) {
        int idx = Mth.clamp(segment, 0, TAIL_SEGMENTS - 1);
        return Mth.lerp(partialTicks, this.prevTailSegPitch[idx], this.tailSegPitch[idx]);
    }

    public float getInterpolatedTailSegRoll(int segment, float partialTicks) {
        int idx = Mth.clamp(segment, 0, TAIL_SEGMENTS - 1);
        return Mth.lerp(partialTicks, this.prevTailSegRoll[idx], this.tailSegRoll[idx]);
    }

    public float getInterpolatedWingPhase(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevWingPhase, this.wingPhase);
    }

    public float getInterpolatedTailWindPhase(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevTailWindPhase, this.tailWindPhase);
    }

    public float getInterpolatedFlapAmplitude(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevFlapAmplitude, this.flapAmplitude);
    }

    public float getInterpolatedPitchRate(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevPitchRate, this.pitchRate);
    }

    public boolean isTouchingDown() {
        return this.touchdownTicks > 0 || this.touchdownProgress > 0.001F;
    }

    public float getInterpolatedTouchdownProgress(float partialTicks) {
        if (!this.isTouchingDown()) {
            return 0.0F;
        }
        return Mth.lerp(partialTicks, this.prevTouchdownProgress, this.touchdownProgress);
    }

    public float getTouchdownStrength() {
        return this.touchdownStrength;
    }

    public float getInterpolatedWalkWeight(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevWalkWeight, this.walkWeight);
    }

    public float getInterpolatedWalkPhase(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevWalkPhase, this.walkPhase);
    }

    private static boolean isSyncedAirborne(TamableAnimal self) {
        return self instanceof DragonPlatformAccess p
                && (p.draconicimpulse$isAirborneHovering()
                || p.draconicimpulse$isHoverPlatformMode()
                || p.draconicimpulse$isOrbitMode());
    }

    public float getInterpolatedGroundBodyBlend(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevGroundBodyBlend, this.groundBodyBlend);
    }

    public float getInterpolatedAirBlend(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevAirBlend, this.airBlend);
    }

    public boolean isGroundedWithGrace() {
        return this.groundedWithGrace;
    }

    public int getHeavyLandingSeq() {
        return this.heavyLandingSeq;
    }

    public float getLastHeavyLandingStrength() {
        return this.lastHeavyLandingStrength;
    }

    public double getLastHeavyLandingX() {
        return this.lastHeavyLandingX;
    }

    public double getLastHeavyLandingY() {
        return this.lastHeavyLandingY;
    }

    public double getLastHeavyLandingZ() {
        return this.lastHeavyLandingZ;
    }

    public void recordModelHeadOffset(float yawDeg, float pitchDeg, float rollDeg, long gameTime) {
        this.modelHeadYawDeg = yawDeg;
        this.modelHeadPitchDeg = pitchDeg;
        this.modelHeadRollDeg = rollDeg;
        this.modelHeadSampleTime = gameTime;
    }

    public float getModelHeadYawDeg() {
        return this.modelHeadYawDeg;
    }

    public float getModelHeadPitchDeg() {
        return this.modelHeadPitchDeg;
    }

    public float getModelHeadRollDeg() {
        return this.modelHeadRollDeg;
    }

    public long getModelHeadSampleTime() {
        return this.modelHeadSampleTime;
    }

    public float getInterpolatedHeadYawOffset(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevSmoothHeadYaw, this.smoothHeadYaw);
    }

    public float getInterpolatedHeadPitchOffset(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevSmoothHeadPitch, this.smoothHeadPitch);
    }

    public float getInterpolatedHeadRollOffset(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevSmoothHeadRoll, this.smoothHeadRoll);
    }
}
