package com.draconicimpulse.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

public final class AerialKinematics {
    public static final byte MODE_GROUND = 0;
    public static final byte MODE_TAKEOFF = 1;
    public static final byte MODE_FLAP = 2;
    public static final byte MODE_GLIDE = 3;
    public static final byte MODE_DIVE = 4;
    public static final byte MODE_LANDING = 5;

    private static final int TURN_HIST_SIZE = 6;

    public record Spec(
            float maxBankDeg,
            float bankGain,
            float maxPitchUpDeg,
            float maxPitchDownDeg,
            float glideMinHoriz,
            float diveMinFall,
            float flapRateTakeoff,
            float flapRateClimb,
            float flapRateCruise,
            float flapRateGlide,
            float flapRateFlare,
            float waveSpeedAir,
            float waveSpeedGround,
            float walkScale,
            float landingSoundPitch
    ) {
        public static final Spec HIPPOGRYPH = new Spec(
                34.0F, 3.2F, 32.0F, 38.0F,
                0.26F, -0.15F,
                0.48F, 0.40F, 0.31F, 0.09F, 0.46F,
                0.22F, 0.14F, 4.5F, 1.56F
        );

        public static final Spec AMPHITHERE = new Spec(
                36.0F, 3.4F, 34.0F, 42.0F,
                0.28F, -0.15F,
                0.50F, 0.44F, 0.34F, 0.11F, 0.46F,
                0.24F, 0.18F, 5.2F, 1.62F
        );
    }

    private final Spec spec;

    private float airBlend;
    private float prevAirBlend;
    private float sitBlend;
    private float prevSitBlend;
    private float wingPhase;
    private float prevWingPhase;
    private float flapAmp;
    private float prevFlapAmp;
    private float glideFactor;
    private float prevGlideFactor;
    private float diveFactor;
    private float prevDiveFactor;
    private float takeoffFactor;
    private float prevTakeoffFactor;
    private float landingFlare;
    private float prevLandingFlare;
    private float touchdownSettle;
    private float prevTouchdownSettle;
    private float bankAngle;
    private float prevBankAngle;
    private float pitchAngle;
    private float prevPitchAngle;
    private float turnRate;
    private float prevTurnRate;
    private float horizSpeed;
    private float prevHorizSpeed;
    private float vertSpeed;
    private float prevVertSpeed;
    private float speedIntensity;
    private float prevSpeedIntensity;
    private float gaitPhase;
    private float prevGaitPhase;
    private float walkWeight;
    private float prevWalkWeight;
    private float bodyWavePhase;
    private float prevBodyWavePhase;

    private final float[] turnHist = new float[TURN_HIST_SIZE];
    private final float[] prevTurnHist = new float[TURN_HIST_SIZE];

    private int airborneTicks;
    private int postLandingTicks;
    private int serverAirTicks;
    private int glideHoldTicks;
    private int serverIdleTicks;
    private float serverHoriz;
    private float serverVert;
    private double lastServerX;
    private double lastServerY;
    private double lastServerZ;
    private boolean hasServerPos;
    private float lastYaw;
    private boolean initialized;

    public AerialKinematics(Spec spec) {
        this.spec = spec;
    }

    public int postLandingTicks() {
        return postLandingTicks;
    }

    public byte resolveServerMode(
            LivingEntity self,
            boolean airborne,
            boolean ridden,
            boolean goingUp,
            boolean goingDown,
            boolean fallen,
            boolean dodo,
            byte aiHint
    ) {
        if (!airborne) {
            serverAirTicks = 0;
            glideHoldTicks = 0;
            serverIdleTicks = 0;
            serverHoriz = 0.0F;
            serverVert = 0.0F;
            hasServerPos = false;
            return MODE_GROUND;
        }
        serverAirTicks = Math.min(serverAirTicks + 1, 200);

        float horiz;
        float vert;
        if (ridden && !self.isControlledByLocalInstance()) {
            if (hasServerPos) {
                double dx = self.getX() - lastServerX;
                double dy = self.getY() - lastServerY;
                double dz = self.getZ() - lastServerZ;
                double distSq = dx * dx + dy * dy + dz * dz;
                if (distSq > 1.0E-6D && distSq < 100.0D) {
                    serverHoriz = Mth.lerp(0.5F, serverHoriz, (float) Math.hypot(dx, dz));
                    serverVert = Mth.lerp(0.5F, serverVert, (float) dy);
                    serverIdleTicks = 0;
                } else if (++serverIdleTicks >= 3) {
                    serverHoriz = Mth.lerp(0.45F, serverHoriz, 0.0F);
                    serverVert = Mth.lerp(0.45F, serverVert, 0.0F);
                }
            }
            lastServerX = self.getX();
            lastServerY = self.getY();
            lastServerZ = self.getZ();
            hasServerPos = true;
            horiz = serverHoriz;
            vert = serverVert;
        } else {
            hasServerPos = false;
            serverIdleTicks = 0;
            Vec3 vel = self.getDeltaMovement();
            horiz = (float) Math.hypot(vel.x, vel.z);
            vert = (float) vel.y;
            serverHoriz = horiz;
            serverVert = vert;
        }

        if (!ridden && aiHint != MODE_GROUND) {
            return dodo && aiHint == MODE_GLIDE ? MODE_FLAP : aiHint;
        }

        if (fallen) {
            glideHoldTicks = 0;
            return MODE_DIVE;
        }
        if (serverAirTicks <= 16 && (vert > 0.08F || goingUp)) {
            glideHoldTicks = 0;
            return MODE_TAKEOFF;
        }
        if (!goingUp) {
            double groundDist = LightMounts.findSolidGroundDistance(self, 5);
            if (groundDist >= 0.0D && groundDist <= 4.5D && (vert < 0.03F || goingDown || horiz > 0.14F)) {
                glideHoldTicks = 0;
                return MODE_LANDING;
            }
        }
        if (vert < spec.diveMinFall || (goingDown && horiz > 0.22F && vert < -0.08F)) {
            glideHoldTicks = 0;
            return MODE_DIVE;
        }
        boolean ascending = vert > 0.07F || goingUp;
        if (!dodo && !ascending && horiz > spec.glideMinHoriz && vert <= 0.04F) {
            glideHoldTicks = Math.min(glideHoldTicks + 1, 20);
            if (glideHoldTicks >= 4) {
                return MODE_GLIDE;
            }
        } else {
            glideHoldTicks = 0;
        }
        return MODE_FLAP;
    }

    public boolean shouldPlayWingFlap(
            LivingEntity self,
            boolean airborne,
            byte mode,
            boolean goingUp,
            boolean goingDown,
            boolean landingAi
    ) {
        if (!airborne || landingAi || self.onGround() || LightMounts.isTouchingSolidGround(self)
                || self.isInWater() || self.isInLava()) {
            return false;
        }
        if (mode != MODE_FLAP && mode != MODE_TAKEOFF) {
            return false;
        }
        if (self.level().isClientSide && (flapAmp < 0.35F || glideFactor >= 0.35F || diveFactor >= 0.35F || landingFlare >= 0.25F)) {
            return false;
        }
        if (!goingUp) {
            if (goingDown || LightMounts.isMountedPitchDescending(self, false)) {
                return false;
            }
            float vert = serverVert;
            float horiz = serverHoriz;
            if (vert < spec.diveMinFall) {
                return false;
            }
            double groundDist = LightMounts.findSolidGroundDistance(self, 5);
            if (groundDist >= 0.0D && groundDist <= 4.5D && (vert < 0.03F || horiz > 0.14F)) {
                return false;
            }
        }
        return true;
    }

    public void trackLandingState(LivingEntity self, boolean airborne) {
        if (airborne) {
            airborneTicks = Math.min(airborneTicks + 1, 80);
            postLandingTicks = 0;
        } else if (self.onGround() || LightMounts.isTouchingSolidGround(self)) {
            if (airborneTicks >= 4) {
                postLandingTicks = 6;
            } else if (postLandingTicks > 0) {
                postLandingTicks--;
            }
            airborneTicks = 0;
        } else {
            airborneTicks = 0;
            postLandingTicks = 0;
        }
    }

    public void tickClient(
            LivingEntity self,
            boolean airborne,
            boolean ridden,
            boolean sitting,
            boolean dodo,
            boolean wingBlast,
            boolean flappingFlag,
            byte syncedMode
    ) {
        boolean justLanded = !airborne && (self.onGround() || LightMounts.isTouchingSolidGround(self)) && airborneTicks >= 4;
        trackLandingState(self, airborne);

        if (!initialized) {
            lastYaw = self.yBodyRot;
            airBlend = airborne ? 1.0F : 0.0F;
            prevAirBlend = airBlend;
            sitBlend = sitting ? 1.0F : 0.0F;
            prevSitBlend = sitBlend;
            initialized = true;
        }

        prevAirBlend = airBlend;
        prevSitBlend = sitBlend;
        prevWingPhase = wingPhase;
        prevFlapAmp = flapAmp;
        prevGlideFactor = glideFactor;
        prevDiveFactor = diveFactor;
        prevTakeoffFactor = takeoffFactor;
        prevLandingFlare = landingFlare;
        prevTouchdownSettle = touchdownSettle;
        prevBankAngle = bankAngle;
        prevPitchAngle = pitchAngle;
        prevTurnRate = turnRate;
        prevHorizSpeed = horizSpeed;
        prevVertSpeed = vertSpeed;
        prevSpeedIntensity = speedIntensity;
        prevGaitPhase = gaitPhase;
        prevWalkWeight = walkWeight;
        prevBodyWavePhase = bodyWavePhase;
        System.arraycopy(turnHist, 0, prevTurnHist, 0, TURN_HIST_SIZE);

        airBlend = Mth.lerp(airborne ? 0.18F : 0.30F, airBlend, airborne ? 1.0F : 0.0F);
        sitBlend = Mth.lerp(0.18F, sitBlend, (sitting && !airborne) ? 1.0F : 0.0F);

        double dx = self.getX() - self.xo;
        double dy = self.getY() - self.yo;
        double dz = self.getZ() - self.zo;
        double distSq = dx * dx + dy * dy + dz * dz;
        float rawHoriz = distSq < 100.0D ? (float) Math.hypot(dx, dz) : 0.0F;
        float rawVert = distSq < 100.0D ? (float) dy : 0.0F;

        horizSpeed = Mth.lerp(0.24F, horizSpeed, rawHoriz);
        vertSpeed = Mth.lerp(0.24F, vertSpeed, rawVert);

        float speed3d = Mth.sqrt(horizSpeed * horizSpeed + vertSpeed * vertSpeed);
        float targetSpeedInt = airborne ? Mth.clamp((speed3d - 0.30F) / 0.56F, 0.0F, 1.0F) : 0.0F;
        speedIntensity = Mth.lerp(0.16F, speedIntensity, targetSpeedInt);

        byte mode = airborne ? syncedMode : MODE_GROUND;
        if (airborne && mode == MODE_GROUND) {
            mode = MODE_FLAP;
        }
        if (dodo && mode == MODE_GLIDE) {
            mode = MODE_FLAP;
        }

        float targetTakeoff = mode == MODE_TAKEOFF ? 1.0F : 0.0F;
        takeoffFactor = Mth.lerp(targetTakeoff > takeoffFactor ? 0.34F : 0.16F, takeoffFactor, targetTakeoff);

        float targetFlare = 0.0F;
        if (airborne && mode == MODE_LANDING) {
            double groundDist = LightMounts.findSolidGroundDistance(self, 6);
            if (groundDist >= 0.0D && groundDist <= 5.5D) {
                targetFlare = Mth.clamp((float) (1.0D - groundDist / 5.5D), 0.35F, 1.0F);
            } else {
                targetFlare = 0.52F;
            }
        }
        landingFlare = Mth.lerp(targetFlare > landingFlare ? 0.30F : 0.20F, landingFlare, targetFlare);

        if (justLanded) {
            touchdownSettle = 1.0F;
            if (spec != Spec.HIPPOGRYPH) {
                self.level().playLocalSound(self.getX(), self.getY(), self.getZ(),
                        SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 0.24F, spec.landingSoundPitch, false);
            }
        } else {
            touchdownSettle = Mth.lerp(0.28F, touchdownSettle, 0.0F);
            if (touchdownSettle < 0.01F) {
                touchdownSettle = 0.0F;
            }
        }

        float targetDive = 0.0F;
        if (mode == MODE_DIVE && landingFlare < 0.25F) {
            targetDive = Mth.clamp((-vertSpeed - 0.06F) / 0.36F, 0.50F, 1.0F);
        }
        diveFactor = Mth.lerp(targetDive > diveFactor ? 0.22F : 0.16F, diveFactor, targetDive);

        float targetGlide = 0.0F;
        if (mode == MODE_GLIDE && landingFlare < 0.25F && diveFactor < 0.35F) {
            targetGlide = Mth.clamp((horizSpeed - 0.18F) / 0.30F, 0.65F, 1.0F);
        }
        glideFactor = Mth.lerp(targetGlide > glideFactor ? 0.13F : 0.16F, glideFactor, targetGlide);

        boolean climbing = airborne && (mode == MODE_TAKEOFF || vertSpeed > 0.06F);
        float targetFlapAmp;
        if (!airborne) {
            targetFlapAmp = 0.0F;
        } else if (wingBlast) {
            targetFlapAmp = 0.14F;
        } else if (dodo) {
            targetFlapAmp = 1.16F;
        } else if (mode == MODE_TAKEOFF) {
            targetFlapAmp = 1.12F;
        } else if (landingFlare > 0.25F) {
            targetFlapAmp = 0.70F;
        } else if (diveFactor > 0.35F) {
            targetFlapAmp = 0.07F;
        } else if (mode == MODE_GLIDE) {
            targetFlapAmp = 0.09F;
        } else if (climbing || flappingFlag) {
            targetFlapAmp = 1.04F;
        } else {
            targetFlapAmp = horizSpeed < 0.18F ? 0.94F : 0.80F;
        }
        flapAmp = Mth.lerp(0.18F, flapAmp, targetFlapAmp);

        float baseRate;
        if (dodo) {
            baseRate = 0.56F;
        } else if (mode == MODE_TAKEOFF) {
            baseRate = spec.flapRateTakeoff;
        } else if (landingFlare > 0.25F) {
            baseRate = spec.flapRateFlare;
        } else if (climbing || flappingFlag || horizSpeed < 0.16F) {
            baseRate = spec.flapRateClimb;
        } else {
            baseRate = spec.flapRateCruise;
        }
        float wingRate = airborne ? Mth.lerp(glideFactor, baseRate, spec.flapRateGlide) : 0.06F;
        wingPhase += wingRate;

        float rawYawDelta = Mth.wrapDegrees(self.yBodyRot - lastYaw);
        lastYaw = self.yBodyRot;
        if (Math.abs(rawYawDelta) > 45.0F) {
            rawYawDelta = 0.0F;
        }
        turnRate = Mth.lerp(0.28F, turnRate, rawYawDelta);
        if (Math.abs(turnRate) < 0.02F) {
            turnRate = 0.0F;
        }

        for (int i = TURN_HIST_SIZE - 1; i > 0; i--) {
            turnHist[i] = turnHist[i - 1];
        }
        turnHist[0] = turnRate;

        float speedScale = Mth.clamp(horizSpeed / 0.28F, ridden ? 0.22F : 0.35F, 1.20F);
        float effTurn = Math.abs(turnRate) < 0.20F ? 0.0F : turnRate;
        float targetBank = airborne
                ? Mth.clamp(-effTurn * spec.bankGain * speedScale, -spec.maxBankDeg, spec.maxBankDeg)
                : 0.0F;
        bankAngle = Mth.lerp(airborne ? 0.16F : 0.24F, bankAngle, targetBank);

        float targetPitch = 0.0F;
        if (airborne) {
            float velPitch = (float) (-Mth.atan2(vertSpeed, Math.max(0.18F, horizSpeed)) * Mth.RAD_TO_DEG * 0.72D);
            velPitch += takeoffFactor * -10.0F;
            velPitch += diveFactor * 12.0F;
            velPitch -= landingFlare * 16.0F;
            targetPitch = Mth.clamp(velPitch, -spec.maxPitchUpDeg, spec.maxPitchDownDeg);
        }
        pitchAngle = Mth.lerp(airborne ? 0.16F : 0.24F, pitchAngle, targetPitch);

        float targetWalk = (!airborne && !sitting) ? Mth.clamp(rawHoriz * spec.walkScale, 0.0F, 1.0F) : 0.0F;
        walkWeight = Mth.lerp(0.24F, walkWeight, targetWalk);
        gaitPhase += (!airborne && targetWalk > 0.02F) ? (0.15F + walkWeight * 0.30F) : 0.03F;

        float waveRate = airborne
                ? spec.waveSpeedAir * (0.78F + 0.55F * speedIntensity + 0.20F * (1.0F - glideFactor))
                : spec.waveSpeedGround * (0.35F + 1.15F * walkWeight);
        bodyWavePhase += waveRate;
    }

    public float getAirBlend(float pt) {
        return Mth.lerp(pt, prevAirBlend, airBlend);
    }

    public float getSitBlend(float pt) {
        return Mth.lerp(pt, prevSitBlend, sitBlend);
    }

    public float getWingPhase(float pt) {
        return Mth.lerp(pt, prevWingPhase, wingPhase);
    }

    public float getFlapAmp(float pt) {
        return Mth.lerp(pt, prevFlapAmp, flapAmp);
    }

    public float getGlideFactor(float pt) {
        return Mth.lerp(pt, prevGlideFactor, glideFactor);
    }

    public float getDiveFactor(float pt) {
        return Mth.lerp(pt, prevDiveFactor, diveFactor);
    }

    public float getTakeoffFactor(float pt) {
        return Mth.lerp(pt, prevTakeoffFactor, takeoffFactor);
    }

    public float getLandingFlare(float pt) {
        return Mth.lerp(pt, prevLandingFlare, landingFlare);
    }

    public float getTouchdownSettle(float pt) {
        return Mth.lerp(pt, prevTouchdownSettle, touchdownSettle);
    }

    public float getBankAngle(float pt) {
        return Mth.lerp(pt, prevBankAngle, bankAngle);
    }

    public float getPitchAngle(float pt) {
        return Mth.lerp(pt, prevPitchAngle, pitchAngle);
    }

    public float getTurnLag(int delayTicks, float pt) {
        int idx = Mth.clamp(delayTicks, 0, TURN_HIST_SIZE - 1);
        return Mth.lerp(pt, prevTurnHist[idx], turnHist[idx]);
    }

    public float getHorizSpeed(float pt) {
        return Mth.lerp(pt, prevHorizSpeed, horizSpeed);
    }

    public float getVertSpeed(float pt) {
        return Mth.lerp(pt, prevVertSpeed, vertSpeed);
    }

    public float getSpeedIntensity(float pt) {
        return Mth.lerp(pt, prevSpeedIntensity, speedIntensity);
    }

    public float getGaitPhase(float pt) {
        return Mth.lerp(pt, prevGaitPhase, gaitPhase);
    }

    public float getWalkWeight(float pt) {
        return Mth.lerp(pt, prevWalkWeight, walkWeight);
    }

    public float getBodyWavePhase(float pt) {
        return Mth.lerp(pt, prevBodyWavePhase, bodyWavePhase);
    }

    public static Vec3 steerFlight(
            Mob mob,
            Vec3 target,
            double horizSpeed,
            double maxVertSpeed,
            float maxTurnDeg,
            double accel
    ) {
        Vec3 pos = mob.position();
        double dx = target.x - pos.x;
        double dy = target.y - pos.y;
        double dz = target.z - pos.z;
        double horizDist = Math.hypot(dx, dz);

        float curYaw = mob.getYRot();
        float desiredYaw = horizDist > 0.25D
                ? (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F
                : curYaw;
        float nextYaw = Mth.approachDegrees(curYaw, desiredYaw, maxTurnDeg);
        mob.setYRot(nextYaw);
        mob.yBodyRot = Mth.approachDegrees(mob.yBodyRot, nextYaw, maxTurnDeg + 2.0F);
        mob.yHeadRot = Mth.approachDegrees(mob.yHeadRot, nextYaw, maxTurnDeg + 4.0F);

        float yawRad = nextYaw * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(yawRad);
        double fwdZ = Mth.cos(yawRad);

        float yawErr = Math.abs(Mth.degreesDifference(nextYaw, desiredYaw));
        double turnSlow = Mth.clamp(1.0D - (yawErr / 140.0D) * 0.35D, 0.55D, 1.0D);
        double effHoriz = horizSpeed * turnSlow;

        double targetVy = Mth.clamp(dy * 0.14D, -maxVertSpeed, maxVertSpeed);
        Vec3 desiredVel = new Vec3(fwdX * effHoriz, targetVy, fwdZ * effHoriz);
        Vec3 curVel = mob.getDeltaMovement();
        Vec3 nextVel = curVel.lerp(desiredVel, accel);

        float desiredPitch = (float) (-Mth.atan2(nextVel.y, Math.max(0.15D, Math.hypot(nextVel.x, nextVel.z))) * Mth.RAD_TO_DEG);
        mob.setXRot(Mth.approachDegrees(mob.getXRot(), Mth.clamp(desiredPitch, -45.0F, 45.0F), 6.0F));
        mob.setZza(0.0F);
        mob.setXxa(0.0F);
        mob.setYya(0.0F);
        mob.setDeltaMovement(nextVel);
        return nextVel;
    }

    public static int surfaceY(Level level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    public static int groundY(Level level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    public static boolean hasHeadroom(LivingEntity entity, int blocks) {
        Level level = entity.level();
        BlockPos base = entity.blockPosition();
        for (int dy = 1; dy <= blocks; dy++) {
            BlockPos p = base.above(dy);
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && !s.getCollisionShape(level, p).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static boolean isPathClear(Level level, Vec3 from, Vec3 to, LivingEntity self) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, self))
                .getType() == HitResult.Type.MISS;
    }

    public static boolean isAirClear(Level level, BlockPos pos) {
        if (!level.isInWorldBounds(pos)) {
            return false;
        }
        for (int dy = 0; dy <= 1; dy++) {
            BlockPos p = pos.above(dy);
            BlockState state = level.getBlockState(p);
            if (!state.isAir() && !state.getCollisionShape(level, p).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static Vec3 avoidForwardObstacle(Mob mob, Vec3 target, double probeDist) {
        Level level = mob.level();
        Vec3 eye = mob.getEyePosition();
        float yawRad = mob.getYRot() * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Mth.sin(yawRad), 0.0D, Mth.cos(yawRad));

        if (!mob.horizontalCollision && isPathClear(level, eye, eye.add(fwd.scale(probeDist)), mob)) {
            return target;
        }

        Vec3 left = fwd.yRot(35.0F * Mth.DEG_TO_RAD);
        Vec3 right = fwd.yRot(-35.0F * Mth.DEG_TO_RAD);
        boolean leftClear = isPathClear(level, eye, eye.add(left.scale(probeDist)), mob);
        boolean rightClear = isPathClear(level, eye, eye.add(right.scale(probeDist)), mob);

        Vec3 steerDir;
        if (leftClear && !rightClear) {
            steerDir = left;
        } else if (rightClear && !leftClear) {
            steerDir = right;
        } else {
            steerDir = (mob.getId() & 1) == 0 ? left : right;
        }

        double lift = mob.horizontalCollision ? 5.0D : 3.5D;
        return mob.position().add(steerDir.scale(probeDist + 4.0D)).add(0.0D, lift, 0.0D);
    }

    @Nullable
    public static BlockPos findLandingPos(
            LivingEntity entity,
            BlockPos center,
            int minRadius,
            int maxRadius,
            boolean preferHigh,
            boolean avoidLeaves
    ) {
        Level level = entity.level();
        RandomSource rand = entity.getRandom();
        BlockPos best = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (int i = 0; i < 24; i++) {
            double dist = (i == 0 && minRadius == 0)
                    ? 0.0D
                    : minRadius + rand.nextDouble() * (maxRadius - minRadius);
            double angle = rand.nextDouble() * Mth.TWO_PI;
            int x = center.getX() + Mth.floor(Math.cos(angle) * dist);
            int z = center.getZ() + Mth.floor(Math.sin(angle) * dist);
            if (!WildAirspaceGuard.isTicking(level, x + 0.5D, z + 0.5D)) {
                continue;
            }
            int y = avoidLeaves ? groundY(level, x, z) : surfaceY(level, x, z);
            if (y <= level.getMinBuildHeight() + 2 || y >= level.getMaxBuildHeight() - 8) {
                continue;
            }
            BlockPos below = null;
            BlockState belowState = null;
            for (int step = 0; step < 6 && y > level.getMinBuildHeight() + 2; step++) {
                BlockPos probe = new BlockPos(x, y - 1, z);
                BlockState state = level.getBlockState(probe);
                if (!state.getFluidState().isEmpty()) {
                    below = null;
                    break;
                }
                if (state.isAir() || state.getCollisionShape(level, probe).isEmpty()) {
                    y--;
                    continue;
                }
                below = probe;
                belowState = state;
                break;
            }
            if (below == null || belowState == null) {
                continue;
            }
            if (avoidLeaves && belowState.is(BlockTags.LEAVES)) {
                continue;
            }
            BlockPos stand = below.above();
            if (!level.getFluidState(stand).isEmpty() || !isAirClear(level, stand)) {
                continue;
            }
            if (!level.canSeeSky(stand.above())) {
                continue;
            }
            int flatNeighbors = 0;
            int clearNeighbors = 0;
            for (int ox = -1; ox <= 1; ox += 2) {
                BlockPos nx = stand.offset(ox, 0, 0);
                if (isAirClear(level, nx)) {
                    flatNeighbors++;
                    clearNeighbors++;
                } else if (isAirClear(level, nx.above())) {
                    clearNeighbors++;
                }
                BlockPos nz = stand.offset(0, 0, ox);
                if (isAirClear(level, nz)) {
                    flatNeighbors++;
                    clearNeighbors++;
                } else if (isAirClear(level, nz.above())) {
                    clearNeighbors++;
                }
            }
            if (clearNeighbors < 3 || flatNeighbors < 1) {
                continue;
            }
            double marginBonus = WildAirspaceGuard.hasSafeMargin(level, x + 0.5D, z + 0.5D) ? 10.0D : 0.0D;
            double score = marginBonus + flatNeighbors * 4.0D + clearNeighbors * 1.5D
                    + (preferHigh ? stand.getY() * 0.45D : -Math.abs(stand.getY() - entity.getY()) * 0.15D)
                    - Math.abs(dist - (minRadius + maxRadius) * 0.5D) * 0.1D;
            if (score > bestScore) {
                bestScore = score;
                best = stand;
            }
        }
        return best;
    }
}
