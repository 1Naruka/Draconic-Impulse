package com.draconicimpulse.mixin;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonPlatform;
import com.draconicimpulse.entity.DragonPlatformAccess;
import com.draconicimpulse.entity.DragonSeats;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

@Mixin(Entity.class)
public abstract class EntityCollisionMixin {
    @Inject(
            method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN"),
            cancellable = true
    )
    private void draconicimpulse$applyDragonPlatformCollisions(
            Vec3 movement,
            CallbackInfoReturnable<Vec3> cir
    ) {
        if (!((Object) this instanceof Player self)) {
            return;
        }
        if (!DraconicImpulseConfig.isWalkableDragonBackEnabled()
                || self.isPassenger()
                || self.noPhysics
                || self.isSpectator()) {
            return;
        }
        Vec3 resolved = cir.getReturnValue();
        if (resolved == null || (movement.lengthSqr() < 1.0E-9D && resolved.lengthSqr() < 1.0E-9D)) {
            return;
        }

        Level level = self.level();
        if (level == null || !DragonPlatform.hasActivePlatforms(level)) {
            return;
        }

        AABB entityBox = self.getBoundingBox();
        AABB searchBox = entityBox.expandTowards(movement);
        List<VoxelShape> platformShapes = DragonPlatform.collectDragonPlatformShapes(self, searchBox, level);
        if (platformShapes.isEmpty()) {
            return;
        }

        Vec3 constrained = draconicimpulse$collideWithShapes(resolved, entityBox, platformShapes);
        if (constrained == resolved) {
            return;
        }

        if (movement.x == 0.0D && movement.z == 0.0D && resolved.x == 0.0D && resolved.z == 0.0D) {
            cir.setReturnValue(constrained);
            return;
        }

        // Use Entity.collideBoundingBox (no @Redirect) to stay compatible with Radium/Lithium.
        List<VoxelShape> vanillaEntityCollisions = level.getEntityCollisions(self, searchBox);
        WorldBorder worldBorder = level.getWorldBorder();
        boolean includeWorldBorder = worldBorder.isInsideCloseToBorder(self, searchBox);

        List<VoxelShape> extraShapes = new ArrayList<>(
                platformShapes.size() + vanillaEntityCollisions.size() + (includeWorldBorder ? 1 : 0)
        );
        extraShapes.addAll(vanillaEntityCollisions);
        if (includeWorldBorder) {
            extraShapes.add(worldBorder.getCollisionShape());
        }
        extraShapes.addAll(platformShapes);

        Vec3 combined = movement.lengthSqr() == 0.0D
                ? movement
                : Entity.collideBoundingBox(self, movement, entityBox, level, extraShapes);

        boolean collidedX = movement.x != combined.x;
        boolean collidedY = movement.y != combined.y;
        boolean collidedZ = movement.z != combined.z;
        boolean onGroundOrLanded = self.onGround() || (collidedY && movement.y < 0.0D);
        float stepHeight = self.getStepHeight();

        if (stepHeight > 0.0F && onGroundOrLanded && (collidedX || collidedZ)) {
            Vec3 stepUp = Entity.collideBoundingBox(
                    self,
                    new Vec3(movement.x, stepHeight, movement.z),
                    entityBox,
                    level,
                    extraShapes
            );
            Vec3 liftOnly = Entity.collideBoundingBox(
                    self,
                    new Vec3(0.0D, stepHeight, 0.0D),
                    entityBox.expandTowards(movement.x, 0.0D, movement.z),
                    level,
                    extraShapes
            );
            if (liftOnly.y < (double) stepHeight) {
                Vec3 liftThenHoriz = Entity.collideBoundingBox(
                        self,
                        new Vec3(movement.x, 0.0D, movement.z),
                        entityBox.move(liftOnly),
                        level,
                        extraShapes
                ).add(liftOnly);
                if (liftThenHoriz.horizontalDistanceSqr() > stepUp.horizontalDistanceSqr()) {
                    stepUp = liftThenHoriz;
                }
            }
            if (stepUp.horizontalDistanceSqr() > combined.horizontalDistanceSqr()) {
                combined = stepUp.add(Entity.collideBoundingBox(
                        self,
                        new Vec3(0.0D, -stepUp.y + movement.y, 0.0D),
                        entityBox.move(stepUp),
                        level,
                        extraShapes
                ));
            }
        }

        cir.setReturnValue(combined);
    }

    @Unique
    private static Vec3 draconicimpulse$collideWithShapes(Vec3 movement, AABB entityBox, List<VoxelShape> shapes) {
        if (shapes.isEmpty()) {
            return movement;
        }
        double x = movement.x;
        double y = movement.y;
        double z = movement.z;
        if (y != 0.0D) {
            y = Shapes.collide(Direction.Axis.Y, entityBox, shapes, y);
            if (y != 0.0D) {
                entityBox = entityBox.move(0.0D, y, 0.0D);
            }
        }
        boolean zFirst = Math.abs(x) < Math.abs(z);
        if (zFirst && z != 0.0D) {
            z = Shapes.collide(Direction.Axis.Z, entityBox, shapes, z);
            if (z != 0.0D) {
                entityBox = entityBox.move(0.0D, 0.0D, z);
            }
        }
        if (x != 0.0D) {
            x = Shapes.collide(Direction.Axis.X, entityBox, shapes, x);
            if (!zFirst && x != 0.0D) {
                entityBox = entityBox.move(x, 0.0D, 0.0D);
            }
        }
        if (!zFirst && z != 0.0D) {
            z = Shapes.collide(Direction.Axis.Z, entityBox, shapes, z);
        }
        if (x == movement.x && y == movement.y && z == movement.z) {
            return movement;
        }
        return new Vec3(x, y, z);
    }

    @Inject(method = "removePassenger(Lnet/minecraft/world/entity/Entity;)V", at = @At("TAIL"))
    private void draconicimpulse$onDragonPassengerDismount(Entity passenger, CallbackInfo ci) {
        if (!(passenger instanceof Player player)) {
            return;
        }
        Entity self = (Entity) (Object) this;
        if (!(IafCompat.asDragonObj(self) instanceof TamableAnimal dragon)) {
            return;
        }
        if (DragonSeats.isPreyPassenger(dragon, player)) {
            DragonSeats.launchReleasedPrey(dragon, player);
            return;
        }
        boolean activatedHover = dragon instanceof DragonPlatformAccess platform
                && platform.draconicimpulse$tryActivateHoverPlatformOnDismount(player);
        boolean orbitAirborneDismount = !activatedHover
                && dragon instanceof DragonPlatformAccess platform
                && platform.draconicimpulse$isOrbitMode()
                && DragonPlatform.hasWalkablePlatform(dragon);
        boolean extraRiderAirborneDismount = !activatedHover
                && !orbitAirborneDismount
                && DragonSeats.isOwnerPiloting(dragon)
                && DragonPlatform.hasWalkablePlatform(dragon)
                && DragonPlatform.isAirborneForHoverPlatform(dragon);

        if (activatedHover || orbitAirborneDismount || extraRiderAirborneDismount) {
            player.resetFallDistance();
            player.fallDistance = 0.0F;
            player.setDeltaMovement(Vec3.ZERO);
            player.setOnGround(true);

            Vec3 standPos = DragonPlatform.computeDismountStandPos(dragon);
            if (dragon.level().isClientSide) {
                if (player.isLocalPlayer()) {
                    player.setPos(standPos.x, standPos.y, standPos.z);
                    player.xo = standPos.x;
                    player.yo = standPos.y;
                    player.zo = standPos.z;
                    player.setDeltaMovement(Vec3.ZERO);
                    player.setOnGround(true);
                }
            } else {
                player.setPos(standPos.x, standPos.y, standPos.z);
                player.hurtMarked = true;
            }
        }
    }

    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$preventDragonPushingStandingEntity(Entity other, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!DragonPlatform.isPushRelevant(self) && !DragonPlatform.isPushRelevant(other)) {
            return;
        }
        if (DragonPlatform.handlePushCollision(self, other)) {
            ci.cancel();
        }
    }
}
