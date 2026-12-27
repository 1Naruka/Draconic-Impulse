package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.IafCompat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

public final class DragonSeats {
    public static final int MAX_DRAGON_PASSENGERS = 3;

    private DragonSeats() {
    }

    public static boolean isOwnerPiloting(@Nullable TamableAnimal dragon) {
        if (dragon == null || !dragon.isAlive() || dragon.isRemoved() || IafCompat.dragon(dragon).iaf$isModelDead()
                || IafCompat.dragon(dragon).iaf$isSleeping() || DragonSacrificeAccess.isSacrificing(dragon)) {
            return false;
        }
        if (!dragon.isTame()) {
            return false;
        }
        LivingEntity controller = dragon.getControllingPassenger();
        return controller instanceof Player owner && dragon.isOwnedBy(owner);
    }

    public static boolean isPreyPassenger(@Nullable TamableAnimal dragon, @Nullable Entity passenger) {
        if (dragon == null || passenger == null) {
            return false;
        }
        if (!dragon.isTame()) {
            return true;
        }
        if (passenger instanceof Player player && dragon.isOwnedBy(player)) {
            return false;
        }
        if (!(passenger instanceof Player)) {
            return true;
        }
        return dragon.getTarget() == passenger || IafCompat.dragon(dragon).iaf$isShakePreyAnim();
    }

    public static boolean isPlayerSeatPassenger(@Nullable TamableAnimal dragon, @Nullable Entity entity) {
        if (dragon == null || !(entity instanceof Player player)) {
            return false;
        }
        if (!dragon.isTame() || IafCompat.dragon(dragon).iaf$isModelDead()) {
            return false;
        }
        return !isPreyPassenger(dragon, player);
    }

    public static boolean canMountAsExtraPassenger(@Nullable TamableAnimal dragon, @Nullable Player player) {
        if (dragon == null || player == null) {
            return false;
        }
        if (!player.isAlive() || player.isSpectator() || player.isPassenger() || player.isShiftKeyDown()) {
            return false;
        }
        if (!dragon.isAlive() || dragon.isRemoved() || IafCompat.dragon(dragon).iaf$isModelDead()
                || IafCompat.dragon(dragon).iaf$isSleeping() || DragonSacrificeAccess.isSacrificing(dragon)) {
            return false;
        }
        if (IafCompat.dragon(dragon).iaf$getDragonStage() < 3 || !isOwnerPiloting(dragon)) {
            return false;
        }
        if (dragon.isOwnedBy(player) || dragon.hasPassenger(player) || dragon.getTarget() == player) {
            return false;
        }
        return dragon.getPassengers().size() < MAX_DRAGON_PASSENGERS;
    }

    public static int getSeatIndex(@Nullable TamableAnimal dragon, @Nullable Entity entity) {
        if (!isPlayerSeatPassenger(dragon, entity)) {
            return -1;
        }
        Player player = (Player) entity;
        if (dragon.isOwnedBy(player)) {
            return 0;
        }
        int seat = 1;
        for (Entity p : dragon.getPassengers()) {
            if (p == entity) {
                return Math.min(seat, MAX_DRAGON_PASSENGERS - 1);
            }
            if (isPlayerSeatPassenger(dragon, p) && !dragon.isOwnedBy((Player) p)) {
                seat++;
            }
        }
        return Math.min(seat, MAX_DRAGON_PASSENGERS - 1);
    }

    public static boolean isControllingPilot(@Nullable TamableAnimal dragon, @Nullable Entity entity) {
        if (dragon == null || !(entity instanceof Player player) || !dragon.isTame()) {
            return false;
        }
        return dragon.getControllingPassenger() == player && dragon.isOwnedBy(player);
    }

    public static Boolean canAddPassenger(TamableAnimal self, Entity passenger) {
        if (DragonSacrificeAccess.isSacrificing(self)) {
            return Boolean.FALSE;
        }
        if (passenger instanceof Player player && self.isTame() && !IafCompat.dragon(self).iaf$isModelDead() && self.getTarget() != player) {
            if (self.isOwnedBy(player)) {
                return self.getPassengers().size() < MAX_DRAGON_PASSENGERS;
            }
            return IafCompat.dragon(self).iaf$getDragonStage() >= 3
                    && !IafCompat.dragon(self).iaf$isSleeping()
                    && !self.hasPassenger(player)
                    && isOwnerPiloting(self)
                    && self.getPassengers().size() < MAX_DRAGON_PASSENGERS;
        }
        return null;
    }

    public static boolean shouldRejectController(TamableAnimal self, LivingEntity controller) {
        return controller != null && (!(controller instanceof Player player) || !self.isTame() || !self.isOwnedBy(player));
    }

    public static InteractionResult tryMountExtraPassengerOnInteract(
            TamableAnimal self,
            Player player,
            InteractionHand hand
    ) {
        if (player == null || self.isOwnedBy(player) || !canMountAsExtraPassenger(self, player)) {
            return null;
        }
        ItemStack held = player.getItemInHand(hand);
        if (DragonRemount.hasPriorityRightClickAction(player, self, held, false)
                || (hand == InteractionHand.OFF_HAND
                && DragonRemount.hasPriorityRightClickAction(player, self, player.getMainHandItem(), false))) {
            return null;
        }
        if (!self.level().isClientSide) {
            if (player instanceof ServerPlayer serverPlayer && DragonRemount.performServerMount(serverPlayer, self)) {
                return InteractionResult.CONSUME;
            }
            return null;
        }
        player.swing(hand);
        return InteractionResult.SUCCESS;
    }

    public static boolean positionMultiRiderSeats(
            TamableAnimal self,
            Entity passenger,
            Entity.MoveFunction moveFunction
    ) {
        if (!self.hasPassenger(passenger)) {
            return false;
        }
        int seatIndex = getSeatIndex(self, passenger);
        if (seatIndex < 0) {
            return false;
        }

        if (IafCompat.dragon(self).iaf$isModelDead() || DragonSacrificeAccess.isSacrificing(self)) {
            passenger.stopRiding();
            return true;
        }

        boolean orbiting = self instanceof DragonPlatformAccess p && p.draconicimpulse$isOrbitMode();
        if (!orbiting && seatIndex == 0 && self.getControllingPassenger() == passenger) {
            boolean airborne = !self.onGround()
                    && (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering());
            // In flight the vehicle packet carries the body's heading independently of the pilot's aim.
            boolean freeFlight = self instanceof DragonFlightOrientationAccess orientation
                    && orientation.draconicimpulse$isFreeFlightOrientationActive();
            if (!airborne || (self.isControlledByLocalInstance() && !freeFlight)) {
                self.yRotO = Mth.wrapDegrees(self.yRotO);
                self.setYRot(self.yRotO + Mth.wrapDegrees(passenger.getYRot() - self.yRotO));
            }
            self.yHeadRotO = Mth.wrapDegrees(self.yHeadRotO);
            self.setYHeadRot(self.yHeadRotO + Mth.wrapDegrees(passenger.getYHeadRot() - self.yHeadRotO));
            self.setXRot(passenger.getXRot());
        }

        if (passenger instanceof LivingEntity living) {
            living.yBodyRotO = Mth.wrapDegrees(living.yBodyRotO);
            living.setYBodyRot(living.yBodyRotO + Mth.wrapDegrees(self.yBodyRot - living.yBodyRotO));
        }

        Vec3 riderEyePos = DragonMath.computeFirstPersonCameraPos(self, seatIndex, 1.0F);
        moveFunction.accept(passenger, riderEyePos.x, riderEyePos.y - passenger.getEyeHeight(), riderEyePos.z);
        return true;
    }

    public static boolean hasUncontrolledPassengers(TamableAnimal self) {
        if (!self.isTame() || IafCompat.dragon(self).iaf$isModelDead() || self.getControllingPassenger() != null) {
            return false;
        }
        for (Entity passenger : self.getPassengers()) {
            if (isPlayerSeatPassenger(self, passenger)) {
                return true;
            }
        }
        return false;
    }

    public static int tickWildMouthPreyDamage(TamableAnimal dragon, int grabTicks) {
        if (dragon.level().isClientSide
                || dragon.isTame()
                || !dragon.isAlive()
                || dragon.isRemoved()
                || IafCompat.dragon(dragon).iaf$isModelDead()) {
            return 0;
        }
        Player grabbed = null;
        for (Entity passenger : dragon.getPassengers()) {
            if (passenger instanceof Player player
                    && player.isAlive()
                    && !player.isCreative()
                    && !player.isSpectator()
                    && isPreyPassenger(dragon, player)) {
                grabbed = player;
                break;
            }
        }
        if (grabbed == null) {
            return 0;
        }
        int nextTicks = grabTicks + 1;
        if (nextTicks >= 15 && grabbed.invulnerableTime <= 10) {
            grabbed.hurt(dragon.damageSources().mobAttack(dragon), 2.0F);
            return 0;
        }
        return nextTicks;
    }

    public static Vec3 computePreyMouthReleasePos(TamableAnimal dragon, LivingEntity passenger) {
        Vec3 base = passenger.position();
        Vec3 head = IafCompat.dragon(dragon).iaf$getHeadPosition();
        if (head != null && head.distanceToSqr(base) < 100.0D) {
            base = new Vec3(
                    Mth.lerp(0.35D, base.x, head.x),
                    Math.max(base.y, head.y - passenger.getBbHeight() * 0.35D),
                    Mth.lerp(0.35D, base.z, head.z)
            );
        }
        Vec3 candidate = base.add(0.0D, 0.25D, 0.0D);
        if (dragon.level().noCollision(passenger, passenger.getDimensions(passenger.getPose()).makeBoundingBox(candidate))) {
            return candidate;
        }
        Vec3 raised = candidate.add(0.0D, 0.85D, 0.0D);
        if (dragon.level().noCollision(passenger, passenger.getDimensions(passenger.getPose()).makeBoundingBox(raised))) {
            return raised;
        }
        float yawRad = dragon.yBodyRot * Mth.DEG_TO_RAD;
        Vec3 forward = candidate.add(-Mth.sin(yawRad) * 1.2D, 0.5D, Mth.cos(yawRad) * 1.2D);
        if (dragon.level().noCollision(passenger, passenger.getDimensions(passenger.getPose()).makeBoundingBox(forward))) {
            return forward;
        }
        return candidate;
    }

    public static void launchReleasedPrey(TamableAnimal dragon, Player player) {
        if (dragon.level().isClientSide
                || !player.isAlive()
                || player.isSpectator()
                || player.getAbilities().flying
                || !dragon.isAlive()
                || IafCompat.dragon(dragon).iaf$isModelDead()) {
            return;
        }
        float yawRad = dragon.yBodyRot * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(yawRad);
        double fwdZ = Mth.cos(yawRad);
        double sideX = Mth.cos(yawRad);
        double sideZ = Mth.sin(yawRad);
        double sideSign = dragon.getRandom().nextBoolean() ? 1.0D : -1.0D;
        double dirX = sideX * sideSign * 0.85D + fwdX * 0.45D;
        double dirZ = sideZ * sideSign * 0.85D + fwdZ * 0.45D;
        double len = Math.hypot(dirX, dirZ);
        dirX /= len;
        dirZ /= len;

        int stage = Mth.clamp(IafCompat.dragon(dragon).iaf$getDragonStage(), 1, 5);
        double horizSpeed = 0.75D + stage * 0.16D;
        double upSpeed = 0.50D + stage * 0.08D;

        player.setOnGround(false);
        player.setDeltaMovement(dirX * horizSpeed, upSpeed, dirZ * horizSpeed);
        player.hurtMarked = true;
    }

    public static Player getPlayerRider(TamableAnimal self) {
        LivingEntity controller = self.getControllingPassenger();
        if (controller instanceof Player p && self.isTame() && self.isOwnedBy(p)) {
            return p;
        }
        return null;
    }

    public static void scrubMountedAiAndStaleInput(TamableAnimal self) {
        Player rider = getPlayerRider(self);
        if (rider == null) {
            return;
        }
        if (!self.level().isClientSide) {
            IafCompat.dragon(self).iaf$setLookingForRoost(false);
            self.xxa = 0.0F;
            self.zza = 0.0F;
            if (self.getTarget() != null) {
                self.setTarget(null);
            }
            self.getNavigation().stop();
            IafCompat.dragon(self).iaf$setFlightTarget(null);
        } else if (self.isControlledByLocalInstance()
                && Math.abs(rider.zza) < DragonFlightPhysics.ZERO_INPUT_EPSILON
                && Math.abs(rider.xxa) < DragonFlightPhysics.ZERO_INPUT_EPSILON) {
            self.xxa = 0.0F;
            self.zza = 0.0F;
        }
    }

    public static void handlePreTickUncontrolledPassengers(TamableAnimal self) {
        IafCompat.dragon(self).iaf$setHoverTicks(0);
        IafCompat.dragon(self).iaf$setFlyTicks(0);
        IafCompat.dragon(self).iaf$setTicksStill(0);
        IafCompat.dragon(self).iaf$setLookingForRoost(false);
        self.xxa = 0.0F;
        self.zza = 0.0F;
        if (self.getTarget() != null) {
            self.setTarget(null);
        }
        self.getNavigation().stop();
        IafCompat.dragon(self).iaf$setFlightTarget(null);
        if (self.onGround() || (!IafCompat.dragon(self).iaf$isFlying() && !IafCompat.dragon(self).iaf$isHovering())) {
            IafCompat.dragon(self).iaf$setFlying(false);
            IafCompat.dragon(self).iaf$setHovering(false);
        } else if (!self.isInWater() && !self.isInLava()) {
            self.fallDistance = 0.0F;
            IafCompat.dragon(self).iaf$setHovering(true);
            IafCompat.dragon(self).iaf$setFlying(false);
        }
    }

    public static void stabilizeUncontrolledPassengerState(TamableAnimal self, boolean hoverPlatformMode) {
        if (!hasUncontrolledPassengers(self)) {
            return;
        }
        Vec3 vel = self.getDeltaMovement();
        if (vel.x != 0.0D || vel.z != 0.0D) {
            double nx = vel.x * 0.25D;
            double nz = vel.z * 0.25D;
            if (nx * nx + nz * nz < 1.0E-4D) {
                nx = 0.0D;
                nz = 0.0D;
            }
            self.setDeltaMovement(nx, vel.y, nz);
        }

        self.xxa = 0.0F;
        self.zza = 0.0F;

        if (!self.level().isClientSide) {
            IafCompat.dragon(self).iaf$setLookingForRoost(false);
            IafCompat.dragon(self).iaf$setHoverTicks(0);
            IafCompat.dragon(self).iaf$setFlyTicks(0);
            IafCompat.dragon(self).iaf$setTicksStill(0);
            if (self.getTarget() != null) {
                self.setTarget(null);
            }
            self.getNavigation().stop();
            IafCompat.dragon(self).iaf$setFlightTarget(null);
            if (!hoverPlatformMode) {
                if (self.onGround() || (!IafCompat.dragon(self).iaf$isFlying() && !IafCompat.dragon(self).iaf$isHovering())) {
                    IafCompat.dragon(self).iaf$setFlying(false);
                    IafCompat.dragon(self).iaf$setHovering(false);
                } else if (!self.isInWater() && !self.isInLava()) {
                    self.fallDistance = 0.0F;
                    IafCompat.dragon(self).iaf$setHovering(true);
                    IafCompat.dragon(self).iaf$setFlying(false);
                }
            }
        }
    }

    public static boolean handleUncontrolledPassengerTravel(TamableAnimal self) {
        if (!hasUncontrolledPassengers(self)
                || self.level().isClientSide
                || self.isInWater()
                || self.isInLava()) {
            return false;
        }
        self.xxa = 0.0F;
        self.zza = 0.0F;
        Vec3 vel = self.getDeltaMovement();
        if (!self.onGround() && (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering())) {
            if (vel.lengthSqr() > 1.0E-7D) {
                self.move(MoverType.SELF, vel);
                Vec3 damped = vel.scale(0.45D);
                if (damped.lengthSqr() < 2.5E-5D) {
                    damped = Vec3.ZERO;
                }
                self.setDeltaMovement(damped);
            } else {
                self.setDeltaMovement(Vec3.ZERO);
            }
        } else {
            double nx = vel.x * 0.25D;
            double nz = vel.z * 0.25D;
            if (nx * nx + nz * nz < 1.0E-4D) {
                nx = 0.0D;
                nz = 0.0D;
            }
            double ny = self.isNoGravity() ? vel.y * 0.5D : vel.y - 0.08D;
            if (self.onGround() && ny < 0.0D && ny > -0.10D) {
                ny = -0.08D;
            }
            self.move(MoverType.SELF, new Vec3(nx, ny, nz));
            double postY = self.onGround() ? 0.0D : ny * 0.98D;
            self.setDeltaMovement(nx, postY, nz);
        }
        self.calculateEntityAnimation(false);
        return true;
    }
}
