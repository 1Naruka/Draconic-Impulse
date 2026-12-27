package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import javax.annotation.Nullable;

public final class SkyDragonBehavior {
    private static final String TAG_SKY_ROAMER = "di_sky_roamer";
    private static final String TAG_SKY_PROVOKED = "di_sky_provoked";
    private static final String TAG_SKY_HOME_Y = "di_sky_home_y";

    private static final double PROVOKE_RANGE_SQR = 36.0D * 36.0D;
    private static final double DESPAWN_RANGE_SQR = 240.0D * 240.0D;
    private static final double VALID_TARGET_RANGE_SQR = 144.0D * 144.0D;
    private static final float CRITICAL_HEALTH = 0.15F;
    private static final float LAST_STAND_HEALTH = 0.05F;
    private static final int RETREAT_TICKS = 30;
    private static final int RETREAT_COOLDOWN_TICKS = 600;
    private static final double RETREAT_RANGE_SQR = 16.0D * 16.0D;
    private static final double SAME_LAYER_DELTA_Y = 20.0D;
    private static final double RETARGET_DIST_SQR = 16.0D * 16.0D;
    private static final double MAX_TARGET_DIST_SQR = 120.0D * 120.0D;
    private static final double HOME_SOFT_RADIUS_SQR = 96.0D * 96.0D;
    private static final double STALL_SPEED = 0.14D;
    private static final int NUDGE_TRIGGER_TICKS = 3;
    private static final int STALL_RETARGET_TICKS = 16;
    private static final int NET_PROGRESS_WINDOW_TICKS = 6;
    private static final double NET_PROGRESS_MIN_DIST = 0.95D;
    private static final int RETARGET_COOLDOWN_TICKS = 24;
    private static final int BORDER_RETARGET_COOLDOWN_TICKS = 16;

    private boolean skyRoamer;
    private boolean skyProvoked;
    private double skyHomeY = Double.NaN;
    private int calmTicks;
    private boolean returningToHomeY;

    @Nullable
    private Vec3 retreatPoint;
    private int retreatTargetId;
    private int retreatStartTick = -RETREAT_COOLDOWN_TICKS;
    private boolean retreatSpent;

    @Nullable
    private Vec3 cruiseTarget;
    private int stallTicks;
    private double anchorX = Double.NaN;
    private double anchorZ = Double.NaN;
    private int anchorTicks;
    private int lowProgressTicks;
    private int retargetCooldown;
    private int borderRetargetCooldown;

    public boolean isSkyRoamer() {
        return this.skyRoamer;
    }

    public boolean isSkyProvoked() {
        return this.skyProvoked;
    }

    public void setSkyRoamer(boolean roamer, boolean provoked) {
        setSkyRoamer(roamer, provoked, Double.NaN);
    }

    public void setSkyRoamer(boolean roamer, boolean provoked, double homeY) {
        this.skyRoamer = roamer;
        this.skyProvoked = provoked;
        if (roamer && Double.isFinite(homeY)) {
            this.skyHomeY = homeY;
        }
        this.calmTicks = 0;
        this.returningToHomeY = false;
        resetCruiseState();
    }

    public void markProvoked() {
        if (this.skyRoamer) {
            this.skyProvoked = true;
            this.calmTicks = 0;
            this.returningToHomeY = false;
        }
    }

    public void saveData(CompoundTag tag) {
        if (this.skyRoamer || this.skyProvoked) {
            tag.putBoolean(TAG_SKY_ROAMER, this.skyRoamer);
            tag.putBoolean(TAG_SKY_PROVOKED, this.skyProvoked);
            if (!Double.isNaN(this.skyHomeY)) {
                tag.putDouble(TAG_SKY_HOME_Y, this.skyHomeY);
            }
        }
    }

    public void loadData(CompoundTag tag) {
        this.skyRoamer = tag.getBoolean(TAG_SKY_ROAMER);
        this.skyProvoked = tag.getBoolean(TAG_SKY_PROVOKED);
        this.skyHomeY = tag.contains(TAG_SKY_HOME_Y) ? tag.getDouble(TAG_SKY_HOME_Y) : Double.NaN;
        this.calmTicks = 0;
        this.returningToHomeY = false;
        resetCruiseState();
    }

    public boolean isUnprovokedRoamer(TamableAnimal self) {
        return this.skyRoamer && !this.skyProvoked && !self.isTame();
    }

    public boolean shouldBlockTarget(TamableAnimal self, @Nullable LivingEntity target) {
        if (target == null || self.isTame()) {
            return false;
        }
        if (this.isUnprovokedRoamer(self)) {
            return !isValidAirFightRival(self, target);
        }
        if (isFightingAirborneDragon(self)) {
            if (isPriorityPlayer(target) || isValidAirFightRival(self, target)) {
                return false;
            }
            return true;
        }
        return false;
    }

    public boolean shouldPreventLanding(TamableAnimal self) {
        if (self.isTame()) {
            return false;
        }
        if (this.isUnprovokedRoamer(self) || isFightingAirborneDragon(self) || isFightingAirborneOrSameLayerTarget(self)) {
            return true;
        }
        IafDragon dragon = IafCompat.dragon(self);
        if (!self.isAlive()
                || dragon.iaf$isModelDead()
                || self.isVehicle()
                || self.isPassenger()
                || self.getTarget() != null
                || dragon.iaf$isSleeping()
                || self.isOrderedToSit()
                || dragon.iaf$isChained()
                || self.onGround()
                || self.isInWater()
                || self.isInLava()
                || dragon.iaf$isLookingForRoost()) {
            return false;
        }
        if (!dragon.iaf$isFlying() && !dragon.iaf$isHovering()) {
            return false;
        }
        int surfaceY = self.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, self.getBlockX(), self.getBlockZ());
        if (!self.level().canSeeSky(self.blockPosition()) && self.getY() < surfaceY - 4.0D) {
            return false;
        }
        return self.getY() >= surfaceY + 10.0D;
    }

    public boolean shouldBlockHovering(TamableAnimal self) {
        if (self.level().isClientSide || self.isTame()) {
            return false;
        }
        return canFreeCruise(self, IafCompat.dragon(self), this.isUnprovokedRoamer(self));
    }

    public boolean shouldIgnoreMaxFlightHeight(TamableAnimal self) {
        if (self.isTame()) {
            return false;
        }
        return this.isUnprovokedRoamer(self) || isFightingAirborneDragon(self) || isFightingAirborneOrSameLayerTarget(self);
    }

    public static boolean shouldAllowAirFightAttack(TamableAnimal self, @Nullable LivingEntity target) {
        if (target == null || self.isTame() || !DraconicImpulseConfig.isSkyDragonAirFightsEnabled()) {
            return false;
        }
        return isValidAirFightRival(self, target) && isAirborneDragon(self);
    }

    public void onDamaged(TamableAnimal self, DamageSource source) {
        if (self.isTame() || !this.skyRoamer) {
            return;
        }
        Entity attacker = source.getEntity();
        Entity direct = source.getDirectEntity();
        if (attacker == null && direct == null) {
            return;
        }
        if (this.skyProvoked) {
            this.calmTicks = 0;
            this.returningToHomeY = false;
            return;
        }
        if (attacker instanceof LivingEntity living && isValidAirFightRival(self, living)) {
            return;
        }
        this.skyProvoked = true;
        this.calmTicks = 0;
        this.returningToHomeY = false;
        if (attacker instanceof LivingEntity living && living.isAlive() && isAttackableAttacker(living)) {
            self.setTarget(living);
        }
    }

    public void preTickServer(TamableAnimal self) {
        if (self.level().isClientSide) {
            return;
        }
        IafDragon dragon = IafCompat.dragon(self);
        boolean unprovokedRoamer = this.isUnprovokedRoamer(self);
        if (!self.isTame() && self.isAlive() && !dragon.iaf$isModelDead()) {
            boolean activeAirCombat = isFightingAirborneDragon(self)
                    || isFightingAirborneOrSameLayerTarget(self)
                    || (this.skyRoamer && this.skyProvoked);
            boolean wildAirborne = !self.isVehicle()
                    && !self.isPassenger()
                    && !dragon.iaf$isSleeping()
                    && !self.isOrderedToSit()
                    && !dragon.iaf$isChained()
                    && (dragon.iaf$isFlying() || dragon.iaf$isHovering() || unprovokedRoamer);
            if (activeAirCombat || wildAirborne) {
                self.setNoActionTime(0);
            }
            if (!unprovokedRoamer && wildAirborne && dragon.iaf$isLookingForRoost()) {
                BlockPos home = dragon.iaf$getHomePos();
                if (home == null || !WildAirspaceGuard.isTicking(self.level(), home.getX() + 0.5D, home.getZ() + 0.5D)) {
                    dragon.iaf$setLookingForRoost(false);
                }
            }
        }
        if (!canFreeCruise(self, dragon, unprovokedRoamer)) {
            return;
        }
        self.setNoActionTime(0);
        dragon.iaf$setTicksStill(0);
        if (dragon.iaf$isHovering()) {
            dragon.iaf$setHovering(false);
            dragon.iaf$setHoverTicks(0);
        }
        if (!dragon.iaf$isFlying()) {
            dragon.iaf$setFlying(true);
        }
        if (dragon.iaf$getFlyProgress() < 1.0F) {
            dragon.iaf$setFlyProgress(1.0F);
        }
        if (dragon.iaf$getFlyTicks() > 5400) {
            dragon.iaf$setFlyTicks(200);
        }
        dragon.iaf$ensureFlightNavigator();
        if (this.cruiseTarget == null || needsNewCruiseTarget(self, this.cruiseTarget, unprovokedRoamer)) {
            double stepX = self.getX() - self.xo;
            double stepZ = self.getZ() - self.zo;
            boolean borderReturn = WildAirspaceGuard.isHeadingIntoBorder(self, WildAirspaceGuard.DRAGON_LOOKAHEAD);
            this.cruiseTarget = pickCruiseTarget(self, dragon, unprovokedRoamer, false, borderReturn, stepX, stepZ, Math.hypot(stepX, stepZ));
            if (borderReturn) {
                this.borderRetargetCooldown = BORDER_RETARGET_COOLDOWN_TICKS;
            }
        }
        dragon.iaf$setFlightTarget(this.cruiseTarget);
    }

    public void tickServer(TamableAnimal self) {
        if (self.level().isClientSide) {
            return;
        }
        IafDragon dragon = IafCompat.dragon(self);
        if (self.isTame() || dragon.iaf$isModelDead() || self.isVehicle() || self.isPassenger()) {
            this.retreatPoint = null;
            resetCruiseState();
            return;
        }

        maintainAirFight(self, dragon);

        if (this.skyRoamer && this.skyProvoked) {
            tickProvokedCalmReturn(self, dragon);
        }

        if (isFightingAirborneOrSameLayerTarget(self)) {
            maintainAirTargetCombat(self, dragon);
        }
        tickCriticalFlight(self, dragon);

        if (DraconicImpulseConfig.isSkyDragonAirFightsEnabled()
                && ((self.tickCount + self.getId()) % 25 == 0)) {
            tryStartAirFight(self, dragon);
        }

        boolean unprovokedRoamer = this.isUnprovokedRoamer(self);
        if (unprovokedRoamer) {
            LivingEntity currentTarget = self.getTarget();
            if (currentTarget != null && !isValidAirFightRival(self, currentTarget)) {
                self.setTarget(null);
            }

            if ((self.tickCount & 7) == 0 && checkPlayerProvocation(self)) {
                resetCruiseState();
                return;
            }

            if ((self.tickCount % 40 == 0) && checkDespawn(self)) {
                return;
            }

            dragon.iaf$setLookingForRoost(false);
            dragon.iaf$setInSittingPose(false);
            dragon.iaf$clearHomePosition();
        }

        if (canFreeCruise(self, dragon, unprovokedRoamer)) {
            tickFreeCruise(self, dragon, unprovokedRoamer);
        } else {
            resetCruiseState();
        }
    }

    private boolean checkPlayerProvocation(TamableAnimal self) {
        if (!(self.level() instanceof ServerLevel level)) {
            return false;
        }
        int minY = DraconicImpulseConfig.getSkyDragonMinY();
        for (ServerPlayer player : level.players()) {
            if (!isPriorityPlayer(player)) {
                continue;
            }
            if (self.distanceToSqr(player) > PROVOKE_RANGE_SQR) {
                continue;
            }
            boolean flyingOrHigh = !player.onGround()
                    || player.isFallFlying()
                    || player.getAbilities().flying
                    || player.isPassenger()
                    || player.getY() >= minY - 32;
            if (flyingOrHigh) {
                this.skyProvoked = true;
                this.calmTicks = 0;
                this.returningToHomeY = false;
                self.setTarget(player);
                return true;
            }
        }
        return false;
    }

    private boolean checkDespawn(TamableAnimal self) {
        if (self.hasCustomName() || self.isPersistenceRequired()) {
            return false;
        }
        if (!(self.level() instanceof ServerLevel level)) {
            return false;
        }
        for (ServerPlayer player : level.players()) {
            if (player.isAlive() && self.distanceToSqr(player) <= DESPAWN_RANGE_SQR) {
                return false;
            }
        }
        self.discard();
        return true;
    }

    private void resetCruiseState() {
        this.cruiseTarget = null;
        this.stallTicks = 0;
        this.anchorX = Double.NaN;
        this.anchorZ = Double.NaN;
        this.anchorTicks = 0;
        this.lowProgressTicks = 0;
        this.retargetCooldown = 0;
        this.borderRetargetCooldown = 0;
    }

    private boolean canFreeCruise(TamableAnimal self, IafDragon dragon, boolean unprovokedRoamer) {
        if (!self.isAlive()
                || self.isTame()
                || dragon.iaf$isModelDead()
                || self.isVehicle()
                || self.isPassenger()
                || self.getTarget() != null
                || dragon.iaf$isSleeping()
                || self.isOrderedToSit()
                || dragon.iaf$isChained()) {
            return false;
        }
        if (unprovokedRoamer) {
            return true;
        }
        if (self.onGround()
                || self.isInWater()
                || self.isInLava()
                || dragon.iaf$isLookingForRoost()) {
            return false;
        }
        boolean flying = dragon.iaf$isFlying();
        boolean hovering = dragon.iaf$isHovering();
        if (!flying && !hovering) {
            return false;
        }
        int surfaceY = self.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, self.getBlockX(), self.getBlockZ());
        if (!self.level().canSeeSky(self.blockPosition()) && self.getY() < surfaceY - 4.0D) {
            return false;
        }
        if (dragon.iaf$doesWantToLand() && self.getY() < surfaceY + 10.0D) {
            return false;
        }
        return flying || dragon.iaf$getHoverTicks() >= 12 || self.getY() >= surfaceY + 5.0D;
    }

    private void tickFreeCruise(TamableAnimal self, IafDragon dragon, boolean skyLayer) {
        self.setNoActionTime(0);
        dragon.iaf$setTicksStill(0);
        if (dragon.iaf$isHovering()) {
            dragon.iaf$setHovering(false);
            dragon.iaf$setHoverTicks(0);
        }
        if (!dragon.iaf$isFlying()) {
            dragon.iaf$setFlying(true);
        }
        if (dragon.iaf$getFlyProgress() < 1.0F) {
            dragon.iaf$setFlyProgress(1.0F);
        }
        if (dragon.iaf$getFlyTicks() > 5400) {
            dragon.iaf$setFlyTicks(200);
        }
        dragon.iaf$ensureFlightNavigator();

        if (this.retargetCooldown > 0) {
            this.retargetCooldown--;
        }
        if (this.borderRetargetCooldown > 0) {
            this.borderRetargetCooldown--;
        }

        double stepX = self.getX() - self.xo;
        double stepZ = self.getZ() - self.zo;
        double realHorizSpeed = Math.hypot(stepX, stepZ);
        if (self.horizontalCollision) {
            this.stallTicks = STALL_RETARGET_TICKS;
        } else if (realHorizSpeed < STALL_SPEED) {
            this.stallTicks++;
        } else {
            this.stallTicks = Math.max(0, this.stallTicks - 2);
        }

        if (Double.isNaN(this.anchorX)) {
            this.anchorX = self.getX();
            this.anchorZ = self.getZ();
            this.anchorTicks = 0;
        } else if (++this.anchorTicks >= NET_PROGRESS_WINDOW_TICKS) {
            double netHoriz = Math.hypot(self.getX() - this.anchorX, self.getZ() - this.anchorZ);
            if (netHoriz < NET_PROGRESS_MIN_DIST) {
                this.lowProgressTicks += NET_PROGRESS_WINDOW_TICKS;
            } else {
                this.lowProgressTicks = Math.max(0, this.lowProgressTicks - 4);
            }
            this.anchorX = self.getX();
            this.anchorZ = self.getZ();
            this.anchorTicks = 0;
        }

        boolean outsideMargin = !WildAirspaceGuard.hasSafeMargin(self.level(), self.getX(), self.getZ());
        boolean borderTurn = WildAirspaceGuard.shouldCheckThisTick(self)
                && WildAirspaceGuard.isHeadingIntoBorder(self, WildAirspaceGuard.DRAGON_LOOKAHEAD)
                && !WildAirspaceGuard.isTargetSafeInward(self, this.cruiseTarget, WildAirspaceGuard.DRAGON_LOOKAHEAD);

        boolean stuck = (this.stallTicks >= STALL_RETARGET_TICKS || this.lowProgressTicks >= 18) && this.retargetCooldown <= 0;
        if (borderTurn || stuck || needsNewCruiseTarget(self, this.cruiseTarget, skyLayer)) {
            boolean curveInward = borderTurn || outsideMargin;
            this.cruiseTarget = pickCruiseTarget(self, dragon, skyLayer, stuck, curveInward, stepX, stepZ, realHorizSpeed);
            if (curveInward) {
                this.borderRetargetCooldown = BORDER_RETARGET_COOLDOWN_TICKS;
            }
            if (stuck) {
                this.stallTicks = 0;
                this.lowProgressTicks = 0;
                this.retargetCooldown = RETARGET_COOLDOWN_TICKS;
            }
        }

        dragon.iaf$setFlightTarget(this.cruiseTarget);

        if (outsideMargin || stuck || this.stallTicks >= NUDGE_TRIGGER_TICKS || this.lowProgressTicks >= NET_PROGRESS_WINDOW_TICKS) {
            applyCruiseNudge(self, this.cruiseTarget, skyLayer);
        } else if (skyLayer) {
            applySkyLayerLift(self, this.cruiseTarget.y);
        }
    }

    private boolean needsNewCruiseTarget(TamableAnimal self, @Nullable Vec3 target, boolean skyLayer) {
        if (target == null || target.lengthSqr() < 1.0E-4D) {
            return true;
        }
        double dx = target.x - self.getX();
        double dz = target.z - self.getZ();
        double horizSq = dx * dx + dz * dz;
        if (horizSq < RETARGET_DIST_SQR || horizSq > MAX_TARGET_DIST_SQR) {
            return true;
        }
        double horizDist = Math.sqrt(horizSq);
        // Keep vertical/horizontal slope below 0.55 so IaF FlightMoveHelper's yDistMod stays positive.
        if (Math.abs(target.y - self.getY()) > Math.max(10.0D, horizDist * 0.55D)) {
            return true;
        }
        if (skyLayer) {
            int minY = DraconicImpulseConfig.getSkyDragonMinY();
            int maxY = DraconicImpulseConfig.getSkyDragonMaxY();
            if (this.returningToHomeY && !Double.isNaN(this.skyHomeY) && Math.abs(self.getY() - this.skyHomeY) <= 8.0D) {
                this.returningToHomeY = false;
            }
            if (!this.returningToHomeY && (target.y < minY || target.y > maxY)) {
                return true;
            }
        }
        if (!WildAirspaceGuard.isTicking(self.level(), target.x, target.z)) {
            return true;
        }
        if (this.borderRetargetCooldown <= 0 && !WildAirspaceGuard.hasSafeMargin(self.level(), target.x, target.z)) {
            return true;
        }
        BlockPos pos = BlockPos.containing(target.x, target.y, target.z);
        return !self.level().getBlockState(pos).isAir();
    }

    private Vec3 pickCruiseTarget(
            TamableAnimal self,
            IafDragon dragon,
            boolean skyLayer,
            boolean stalled,
            boolean borderReturn,
            double stepX,
            double stepZ,
            double realHorizSpeed
    ) {
        RandomSource random = self.getRandom();
        double heading = realHorizSpeed > 0.12D
                ? Math.atan2(stepZ, stepX)
                : Math.toRadians(self.getYRot() + 90.0F);

        double baseAngle;
        if (borderReturn) {
            baseAngle = WildAirspaceGuard.computeInteriorCurveHeading(self, heading);
        } else {
            double turn;
            if (stalled) {
                double sign = random.nextBoolean() ? 1.0D : -1.0D;
                turn = sign * (Math.toRadians(40.0D) + random.nextDouble() * Math.toRadians(28.0D));
            } else {
                turn = (random.nextDouble() - 0.5D) * Math.toRadians(64.0D);
                if (!skyLayer) {
                    BlockPos home = dragon.iaf$getHomePos();
                    if (home != null && WildAirspaceGuard.hasSafeMargin(self.level(), home.getX() + 0.5D, home.getZ() + 0.5D)) {
                        double hdx = home.getX() + 0.5D - self.getX();
                        double hdz = home.getZ() + 0.5D - self.getZ();
                        if (hdx * hdx + hdz * hdz > HOME_SOFT_RADIUS_SQR) {
                            double diff = DragonMath.wrapRadians(Math.atan2(hdz, hdx) - heading);
                            turn = Mth.clamp(diff, -Math.toRadians(38.0D), Math.toRadians(38.0D))
                                    + (random.nextDouble() - 0.5D) * Math.toRadians(12.0D);
                        }
                    }
                }
            }
            baseAngle = heading + turn;
        }

        int localGround = self.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, self.getBlockX(), self.getBlockZ());
        double[] distances = borderReturn
                ? new double[]{
                        40.0D + random.nextDouble() * 16.0D,
                        28.0D + random.nextDouble() * 10.0D,
                        20.0D + random.nextDouble() * 6.0D
                }
                : new double[]{
                        52.0D + random.nextDouble() * 22.0D,
                        32.0D + random.nextDouble() * 12.0D,
                        20.0D + random.nextDouble() * 6.0D
                };

        Vec3 picked = WildAirspaceGuard.pickSafeAirPoint(
                self,
                baseAngle,
                distances,
                borderReturn,
                (tx, tz, ticking) -> {
                    double ty = computeCruiseTargetY(self, tx, tz, localGround, ticking, skyLayer, random);
                    double horiz = Math.hypot(tx - self.getX(), tz - self.getZ());
                    double maxDeltaY = Math.max(8.0D, horiz * 0.50D);
                    return Mth.clamp(ty, self.getY() - maxDeltaY, self.getY() + maxDeltaY);
                }
        );
        if (picked != null) {
            return picked;
        }

        double fx = self.getX() + Math.cos(baseAngle) * 24.0D;
        double fz = self.getZ() + Math.sin(baseAngle) * 24.0D;
        double fy = computeCruiseTargetY(self, fx, fz, localGround, false, skyLayer, random);
        return new Vec3(fx, fy, fz);
    }

    private double computeCruiseTargetY(
            TamableAnimal self,
            double tx,
            double tz,
            int localGround,
            boolean loaded,
            boolean skyLayer,
            RandomSource random
    ) {
        if (skyLayer) {
            int minY = DraconicImpulseConfig.getSkyDragonMinY();
            int maxY = DraconicImpulseConfig.getSkyDragonMaxY();
            double lo = minY + 4.0D;
            double hi = Math.max(lo, maxY - 4.0D);
            if (Double.isNaN(this.skyHomeY)) {
                this.skyHomeY = Mth.clamp(self.getY(), lo, hi);
            }
            double homeY = Mth.clamp(this.skyHomeY, lo, hi);
            if (this.returningToHomeY) {
                if (Math.abs(self.getY() - homeY) <= 8.0D) {
                    this.returningToHomeY = false;
                    return homeY;
                }
                return Mth.clamp(homeY, self.getY() - 14.0D, self.getY() + 18.0D);
            }
            double span = Math.min(28.0D, Math.max(8.0D, hi - lo));
            double desired = Mth.clamp(homeY + (random.nextDouble() - 0.5D) * span, lo, hi);
            return Mth.clamp(Mth.clamp(desired, self.getY() - 14.0D, self.getY() + 14.0D), lo, hi);
        }

        int targetGround = loaded
                ? self.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(tx), Mth.floor(tz))
                : localGround;
        int ground = Math.max(localGround, targetGround);
        double minSafeY = ground + 18.0D;
        double maxSafeY = Math.min(Math.max(minSafeY + 28.0D, 122.0D), self.level().getMaxBuildHeight() - 16.0D);
        double desired = Mth.clamp(
                self.getY() + (random.nextDouble() - 0.5D) * 14.0D,
                minSafeY,
                Math.max(minSafeY + 6.0D, maxSafeY)
        );
        if (self.getY() >= minSafeY) {
            return Mth.clamp(desired, self.getY() - 14.0D, self.getY() + 14.0D);
        }
        return Math.min(desired, self.getY() + 18.0D);
    }

    private void applyCruiseNudge(TamableAnimal self, Vec3 target, boolean skyLayer) {
        double dx = target.x - self.getX();
        double dz = target.z - self.getZ();
        double horizDist = Math.hypot(dx, dz);
        if (horizDist < 1.0E-4D) {
            return;
        }
        double dirX = dx / horizDist;
        double dirZ = dz / horizDist;
        Vec3 vel = self.getDeltaMovement();
        double vx = Mth.lerp(0.45D, vel.x, dirX * 0.36D);
        double vz = Mth.lerp(0.45D, vel.z, dirZ * 0.36D);
        double desiredVy = Mth.clamp((target.y - self.getY()) * 0.025D, -0.10D, 0.14D);
        if (skyLayer) {
            int minY = DraconicImpulseConfig.getSkyDragonMinY();
            int maxY = DraconicImpulseConfig.getSkyDragonMaxY();
            if (self.getY() < minY) {
                desiredVy = Math.max(desiredVy, 0.12D);
            } else if (self.getY() > maxY) {
                desiredVy = Math.min(desiredVy, -0.06D);
            }
        }
        double vy = Mth.lerp(0.45D, vel.y, desiredVy);
        self.setDeltaMovement(vx, vy, vz);
        self.hasImpulse = true;
        float targetYaw = (float) (Mth.atan2(dirZ, dirX) * Mth.RAD_TO_DEG) - 90.0F;
        float nextYaw = Mth.approachDegrees(self.getYRot(), targetYaw, 10.0F);
        self.setYRot(nextYaw);
        self.yBodyRot = nextYaw;
        self.yHeadRot = nextYaw;
    }

    private void applySkyLayerLift(TamableAnimal self, double targetY) {
        int minY = DraconicImpulseConfig.getSkyDragonMinY();
        int maxY = DraconicImpulseConfig.getSkyDragonMaxY();
        Vec3 vel = self.getDeltaMovement();
        double yAdjust;
        if (this.returningToHomeY && self.getY() < targetY - 2.0D) {
            yAdjust = 0.085D;
        } else if (self.getY() < minY) {
            yAdjust = 0.065D;
        } else if (self.getY() > maxY) {
            yAdjust = -0.045D;
        } else {
            yAdjust = Mth.clamp((targetY - self.getY()) * 0.014D, -0.035D, 0.055D);
        }
        double nextVy = Math.max(vel.y + yAdjust, -0.18D);
        self.setDeltaMovement(vel.x, nextVy, vel.z);
    }

    private void tickProvokedCalmReturn(TamableAnimal self, IafDragon dragon) {
        LivingEntity target = self.getTarget();
        boolean validTarget = target != null
                && target.isAlive()
                && !target.isRemoved()
                && isAttackableAttacker(target)
                && self.distanceToSqr(target) <= VALID_TARGET_RANGE_SQR;
        boolean recentCombat = (self.tickCount - self.getLastHurtMobTimestamp() <= 20)
                || (self.tickCount - self.getLastHurtByMobTimestamp() <= 20);
        if (validTarget && recentCombat) {
            this.calmTicks = 0;
            return;
        }
        this.calmTicks++;
        int limitTicks = Math.max(10, DraconicImpulseConfig.getSkyDragonCalmReturnSeconds()) * 20;
        if (this.calmTicks >= limitTicks) {
            self.setTarget(null);
            self.setLastHurtByMob(null);
            this.skyProvoked = false;
            this.calmTicks = 0;
            this.returningToHomeY = true;
            resetCruiseState();
            dragon.iaf$setLookingForRoost(false);
            dragon.iaf$forceAirAttackState();
        }
    }

    private void maintainAirTargetCombat(TamableAnimal self, IafDragon dragon) {
        LivingEntity target = self.getTarget();
        if (target == null) {
            return;
        }
        dragon.iaf$forceAirAttackState();
        dragon.iaf$setLookingForRoost(false);
        double desiredY = target.getY() + 3.0D;
        Vec3 ft = dragon.iaf$getFlightTarget();
        if (ft == null || ft.y < desiredY - 6.0D) {
            double tx = ft != null ? ft.x : target.getX();
            double tz = ft != null ? ft.z : target.getZ();
            dragon.iaf$setFlightTarget(new Vec3(tx, desiredY, tz));
        }
        Vec3 vel = self.getDeltaMovement();
        if (vel.y < -0.15D && self.getY() < target.getY() - 2.0D) {
            self.setDeltaMovement(vel.x, Math.max(vel.y + 0.09D, 0.04D), vel.z);
        }
    }

    private void tickCriticalFlight(TamableAnimal self, IafDragon dragon) {
        float health = self.getHealth() / self.getMaxHealth();
        if (health > 0.20F) {
            this.retreatSpent = false;
        }
        if (health > CRITICAL_HEALTH || !self.isAlive() || self.onGround()
                || (!dragon.iaf$isFlying() && !dragon.iaf$isHovering())
                || dragon.iaf$isSleeping() || dragon.iaf$isChained() || self.isOrderedToSit()) {
            this.retreatPoint = null;
            return;
        }

        int sinceHit = self.tickCount - self.getLastHurtByMobTimestamp();
        LivingEntity attacker = self.getLastHurtByMob();
        if (self.getTarget() == null && sinceHit <= 80 && isPriorityPlayer(attacker)
                && self.distanceToSqr(attacker) <= PROVOKE_RANGE_SQR
                && self.canAttack(attacker) && self.hasLineOfSight(attacker)) {
            self.setTarget(attacker);
        }
        LivingEntity target = self.getTarget();
        if (!isPriorityPlayer(target) || self.distanceToSqr(target) > VALID_TARGET_RANGE_SQR) {
            this.retreatPoint = null;
            return;
        }

        // IaF's scorch pass can extend by the full distance at first contact.
        Vec3 flightTarget = dragon.iaf$getFlightTarget();
        if (flightTarget != null && target.distanceToSqr(flightTarget) <= 6.0D * 6.0D) {
            this.retreatPoint = null;
            return;
        }
        if (!this.retreatSpent && self.tickCount - this.retreatStartTick >= RETREAT_COOLDOWN_TICKS
                && health > LAST_STAND_HEALTH && attacker == target && sinceHit <= 10
                && self.distanceToSqr(target) <= 8.0D * 8.0D) {
            Vec3 away = new Vec3(self.getX() - target.getX(), 0.0D, self.getZ() - target.getZ());
            double step = Mth.lerp(DragonMath.smoothstep(LAST_STAND_HEALTH, CRITICAL_HEALTH, health), 4.0D, 8.0D);
            Vec3 point = self.position().add(away.normalize().scale(step));
            if (away.lengthSqr() > 0.01D
                    && WildAirspaceGuard.isSafeSegment(self.level(), self.getX(), self.getZ(), point.x, point.z)
                    && self.level().getBlockState(BlockPos.containing(point)).isAir()) {
                this.retreatPoint = point;
                this.retreatTargetId = target.getId();
                this.retreatStartTick = self.tickCount;
                this.retreatSpent = true;
            }
        }
        if (this.retreatPoint != null && this.retreatTargetId == target.getId()
                && health > LAST_STAND_HEALTH && self.tickCount - this.retreatStartTick < RETREAT_TICKS
                && self.distanceToSqr(this.retreatPoint) > 2.0D * 2.0D
                && self.distanceToSqr(target) < RETREAT_RANGE_SQR
                && target.distanceToSqr(this.retreatPoint) <= RETREAT_RANGE_SQR) {
            dragon.iaf$setFlightTarget(this.retreatPoint);
        } else {
            this.retreatPoint = null;
            dragon.iaf$setFlightTarget(target.getEyePosition());
        }
    }

    private boolean isFightingAirborneOrSameLayerTarget(TamableAnimal self) {
        if (self.isTame() || !isAirborneDragon(self)) {
            return false;
        }
        LivingEntity target = self.getTarget();
        if (target == null || !target.isAlive() || target.isRemoved()) {
            return false;
        }
        if (isTargetAirborne(target)) {
            return true;
        }
        return this.skyProvoked && Math.abs(target.getY() - self.getY()) <= SAME_LAYER_DELTA_Y;
    }

    private static boolean isTargetAirborne(LivingEntity target) {
        if (!target.onGround() || target.isFallFlying()) {
            return true;
        }
        if (target instanceof Player player && player.getAbilities().flying) {
            return true;
        }
        Entity vehicle = target.getVehicle();
        return vehicle != null && !vehicle.onGround();
    }

    private static void maintainAirFight(TamableAnimal self, IafDragon dragon) {
        LivingEntity target = self.getTarget();
        TamableAnimal rival = IafCompat.asDragon(target);
        if (rival == null) {
            return;
        }
        int range = DraconicImpulseConfig.getSkyDragonFightRange();
        double maxDist = Math.max(range * 1.6D, 120.0D);
        if (!rival.isAlive()
                || rival.isRemoved()
                || rival.isTame()
                || IafCompat.dragon(rival).iaf$isModelDead()
                || self.distanceToSqr(rival) > maxDist * maxDist) {
            self.setTarget(null);
            return;
        }
        if (!rival.onGround()) {
            dragon.iaf$forceAirAttackState();
            Vec3 ft = dragon.iaf$getFlightTarget();
            double desiredY = rival.getY() + 4.0D;
            if (ft != null && rival.getY() > 115.0D && ft.y < desiredY - 8.0D) {
                // Keep IaF's maxFlight clamp from pulling high-altitude dogfights down to Y=128.
                dragon.iaf$setFlightTarget(new Vec3(ft.x, desiredY, ft.z));
            }
            Vec3 vel = self.getDeltaMovement();
            if (vel.y < -0.18D && self.getY() < rival.getY() - 5.0D) {
                self.setDeltaMovement(vel.x, vel.y + 0.08D, vel.z);
            }
        }
    }

    private static void tryStartAirFight(TamableAnimal self, IafDragon dragon) {
        if (!isAirborneDragon(self)) {
            return;
        }
        LivingEntity current = self.getTarget();
        if (isPriorityPlayer(current) || isFightingAirborneDragon(self)) {
            return;
        }
        int range = DraconicImpulseConfig.getSkyDragonFightRange();
        double rangeSqr = (double) range * (double) range;
        boolean allowSame = DraconicImpulseConfig.isSkyDragonFightSameTypeEnabled();
        DragonKind myKind = dragon.iaf$getDragonKind();

        List<TamableAnimal> nearby = IafCompat.getDragons(
                self.level(),
                self.getBoundingBox().inflate(range),
                other -> other != self
                        && other.isAlive()
                        && !other.isRemoved()
                        && !other.isTame()
                        && !other.isVehicle()
                        && !other.isPassenger()
                        && !IafCompat.dragon(other).iaf$isModelDead()
                        && isAirborneDragon(other)
                        && (allowSame || IafCompat.dragon(other).iaf$getDragonKind() != myKind)
                        && !isPriorityPlayer(other.getTarget())
        );

        TamableAnimal best = null;
        double bestDistSqr = rangeSqr;
        for (TamableAnimal candidate : nearby) {
            double d2 = self.distanceToSqr(candidate);
            if (d2 <= bestDistSqr) {
                bestDistSqr = d2;
                best = candidate;
            }
        }
        if (best == null) {
            return;
        }

        self.setTarget(best);
        dragon.iaf$forceAirAttackState();

        LivingEntity bestTarget = best.getTarget();
        if (!isPriorityPlayer(bestTarget) && (bestTarget == null || !bestTarget.isAlive() || bestTarget == self)) {
            best.setTarget(self);
            IafCompat.dragon(best).iaf$forceAirAttackState();
        }
    }

    private static boolean isFightingAirborneDragon(TamableAnimal self) {
        TamableAnimal rival = IafCompat.asDragon(self.getTarget());
        return rival != null && rival.isAlive() && !rival.isTame() && !IafCompat.dragon(rival).iaf$isModelDead() && !rival.onGround();
    }

    private static boolean isValidAirFightRival(TamableAnimal self, LivingEntity target) {
        TamableAnimal other = IafCompat.asDragon(target);
        if (other == null || other == self || !other.isAlive() || other.isTame()) {
            return false;
        }
        IafDragon otherDragon = IafCompat.dragon(other);
        if (otherDragon.iaf$isModelDead() || !isAirborneDragon(other)) {
            return false;
        }
        return DraconicImpulseConfig.isSkyDragonFightSameTypeEnabled()
                || IafCompat.dragon(self).iaf$getDragonKind() != otherDragon.iaf$getDragonKind();
    }

    private static boolean isAirborneDragon(TamableAnimal entity) {
        IafDragon d = IafCompat.dragon(entity);
        return d.iaf$isFlying() || d.iaf$isHovering() || !entity.onGround();
    }

    private static boolean isPriorityPlayer(@Nullable LivingEntity entity) {
        return entity instanceof Player player
                && player.isAlive()
                && !player.isCreative()
                && !player.isSpectator();
    }

    private static boolean isAttackableAttacker(LivingEntity entity) {
        if (entity instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        return true;
    }
}
