package com.draconicimpulse.mixin;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonPlatform;
import com.draconicimpulse.entity.LightMounts;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Unique
    private static final double DRACONICIMPULSE_DRAGON_VEHICLE_SPEED_LIMIT_SQR = 400.0D;

    @Unique
    private static final double DRACONICIMPULSE_DRAGON_MOVED_WRONGLY_LIMIT_SQR = 16.0D;

    @Unique
    private static final double DRACONICIMPULSE_PLATFORM_MOVED_WRONGLY_LIMIT_SQR = 1.5D;

    @Shadow
    public ServerPlayer player;

    @Unique
    private LivingEntity draconicimpulse$getControlledFlyingMount() {
        if (this.player == null) {
            return null;
        }
        Entity root = this.player.getRootVehicle();
        if (IafCompat.asDragonObj(root) instanceof TamableAnimal dragon && dragon.getControllingPassenger() == this.player) {
            if (IafCompat.dragon(dragon).iaf$getDragonStage() <= 4 && dragon.maxUpStep() < 1.25F) {
                dragon.setMaxUpStep(1.25F);
            }
            return dragon;
        }
        if (root instanceof LivingEntity mount
                && LightMounts.isLightMount(mount)
                && mount.getControllingPassenger() == this.player) {
            if (mount.maxUpStep() < LightMounts.RIDDEN_STEP_HEIGHT) {
                mount.setMaxUpStep(LightMounts.RIDDEN_STEP_HEIGHT);
            }
            return mount;
        }
        return null;
    }

    @Unique
    private boolean draconicimpulse$isRidingFlyingMount() {
        return this.draconicimpulse$getControlledFlyingMount() != null;
    }

    @Unique
    private boolean draconicimpulse$isStandingOnDragonPlatform() {
        return this.player != null
                && !this.player.isPassenger()
                && DragonPlatform.findSupportingDragon(this.player) != null;
    }

    @ModifyVariable(
            method = "handleMoveVehicle",
            slice = @Slice(
                    from = @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/phys/Vec3;lengthSqr()D"
                    ),
                    to = @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;isSingleplayerOwner()Z"
                    )
            ),
            at = @At("STORE"),
            ordinal = 9
    )
    private double draconicimpulse$allowDragonDiveSpeed(double velocitySqr) {
        if (this.draconicimpulse$isRidingFlyingMount()) {
            return velocitySqr + (DRACONICIMPULSE_DRAGON_VEHICLE_SPEED_LIMIT_SQR - 100.0D);
        }
        return velocitySqr;
    }

    @ModifyVariable(
            method = "handleMoveVehicle",
            slice = @Slice(
                    from = @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/Entity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"
                    ),
                    to = @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/Entity;absMoveTo(DDDFF)V",
                            ordinal = 0
                    )
            ),
            at = @At("STORE"),
            ordinal = 10
    )
    private double draconicimpulse$allowDragonMovedWronglyTolerance(double distSqr) {
        if (distSqr <= DRACONICIMPULSE_DRAGON_MOVED_WRONGLY_LIMIT_SQR && this.draconicimpulse$isRidingFlyingMount()) {
            return 0.0D;
        }
        return distSqr;
    }

    @ModifyArg(
            method = "handleMoveVehicle",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/phys/AABB;deflate(D)Lnet/minecraft/world/phys/AABB;",
                    ordinal = 1
            ),
            index = 0
    )
    private double draconicimpulse$allowDragonPostMoveGrazeMargin(double originalDeflate) {
        LivingEntity mount = this.draconicimpulse$getControlledFlyingMount();
        if (mount != null) {
            double safeMaxDeflate = Math.min(mount.getBbWidth(), mount.getBbHeight()) * 0.35D;
            return Math.max(originalDeflate, Math.min(0.30D, safeMaxDeflate));
        }
        return originalDeflate;
    }

    @Inject(method = "noBlocksAround(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$treatDragonPlatformAsGround(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity != null && !entity.isPassenger() && DragonPlatform.findSupportingDragon(entity) != null) {
            cir.setReturnValue(false);
        }
    }

    @ModifyVariable(
            method = "handleMovePlayer",
            slice = @Slice(
                    from = @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/server/level/ServerPlayer;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"
                    ),
                    to = @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/server/level/ServerPlayerGameMode;isCreative()Z"
                    )
            ),
            at = @At("STORE"),
            ordinal = 10
    )
    private double draconicimpulse$allowDragonPlatformMoveTolerance(double distSqr) {
        if (distSqr <= DRACONICIMPULSE_PLATFORM_MOVED_WRONGLY_LIMIT_SQR && this.draconicimpulse$isStandingOnDragonPlatform()) {
            return 0.0D;
        }
        return distSqr;
    }
}
