package com.draconicimpulse.mixin;

import com.draconicimpulse.compat.iaf.IafCompat;
import net.minecraft.world.entity.TamableAnimal;
import com.draconicimpulse.entity.DragonPlatform;
import com.draconicimpulse.entity.LightMounts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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

    @ModifyConstant(
            method = "handleMoveVehicle",
            constant = @Constant(doubleValue = 100.0D, ordinal = 0)
    )
    private double draconicimpulse$allowDragonDiveSpeed(double originalLimit) {
        if (this.draconicimpulse$isRidingFlyingMount()) {
            return Math.max(originalLimit, DRACONICIMPULSE_DRAGON_VEHICLE_SPEED_LIMIT_SQR);
        }
        return originalLimit;
    }

    @ModifyConstant(
            method = "handleMoveVehicle",
            constant = @Constant(doubleValue = 0.0625D, ordinal = 1)
    )
    private double draconicimpulse$allowDragonMovedWronglyTolerance(double originalLimit) {
        if (this.draconicimpulse$isRidingFlyingMount()) {
            return Math.max(originalLimit, DRACONICIMPULSE_DRAGON_MOVED_WRONGLY_LIMIT_SQR);
        }
        return originalLimit;
    }

    @ModifyConstant(
            method = "handleMoveVehicle",
            constant = @Constant(doubleValue = 0.0625D, ordinal = 2)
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

    @ModifyConstant(
            method = "handleMovePlayer",
            constant = @Constant(doubleValue = 0.0625D, ordinal = 0)
    )
    private double draconicimpulse$allowDragonPlatformMoveTolerance(double originalLimit) {
        if (this.draconicimpulse$isStandingOnDragonPlatform()) {
            return Math.max(originalLimit, DRACONICIMPULSE_PLATFORM_MOVED_WRONGLY_LIMIT_SQR);
        }
        return originalLimit;
    }
}
