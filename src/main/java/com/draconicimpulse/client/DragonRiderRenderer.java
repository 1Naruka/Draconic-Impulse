package com.draconicimpulse.client;

import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;
import com.draconicimpulse.compat.iaf.TabulaModelAccess;
import com.draconicimpulse.entity.DragonRescueAccess;
import com.draconicimpulse.entity.DragonSeats;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HorseModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;

import javax.annotation.Nullable;
import java.util.List;

public final class DragonRiderRenderer {
    public interface LayerHooks {
        void translateToBody(PoseStack stack);
        void translateToHead(PoseStack stack);
        void postRenderBox(ModelBoxAccess box, PoseStack stack);
        void renderPassenger(Entity passenger, float partialTicks, PoseStack stack, MultiBufferSource buffer, int packedLight);
        void beginRiderRender(Entity passenger);
        void endRiderRender(Entity passenger);
    }

    private static final float SEAT_DROP_Y = 0.62F;

    private DragonRiderRenderer() {
    }

    public static boolean renderMultiRiderSeats(
            PoseStack matrixStackIn,
            MultiBufferSource bufferIn,
            int packedLightIn,
            TamableAnimal dragon,
            float partialTicks,
            @Nullable TabulaModelAccess tabulaModel,
            boolean excludeDreadQueenMob,
            LayerHooks hooks
    ) {
        if (dragon == null || !dragon.isTame() || dragon.getPassengers().isEmpty() || !IafCompat.isDragon(dragon)) {
            return false;
        }

        List<Entity> passengers = dragon.getPassengers();
        boolean hasSeatedPlayer = false;
        for (Entity passenger : passengers) {
            if (DragonSeats.getSeatIndex(dragon, passenger) >= 0) {
                hasSeatedPlayer = true;
                break;
            }
        }
        if (!hasSeatedPlayer) {
            return false;
        }

        IafDragon dragonData = IafCompat.dragon(dragon);
        float dragonSize = Math.max(0.05F, dragonData.iaf$getRenderSize() / 3.0F);
        int shakeTick = dragonData.iaf$isShakePreyAnim() ? dragonData.iaf$getAnimationTick() : 0;

        for (Entity passenger : passengers) {
            if (passenger == null) {
                continue;
            }
            int seatIndex = DragonSeats.getSeatIndex(dragon, passenger);
            boolean isPrey = seatIndex < 0 && !(excludeDreadQueenMob && IafCompat.isDreadQueen(passenger));

            hooks.beginRiderRender(passenger);
            matrixStackIn.pushPose();
            try {
                if (!isPrey) {
                    positionSeatedRiderInModelSpace(matrixStackIn, tabulaModel, seatIndex, hooks);

                    float dragonBodyYaw = Mth.rotLerp(partialTicks, dragon.yBodyRotO, dragon.yBodyRot);
                    // ZP(180) flips Tabula +Y (down) back to world +Y (up); scale(1/dragonSize) restores 1:1 player scale
                    matrixStackIn.mulPose(Axis.ZP.rotationDegrees(180.0F));
                    matrixStackIn.mulPose(Axis.YP.rotationDegrees(dragonBodyYaw + 180.0F));
                    matrixStackIn.scale(1.0F / dragonSize, 1.0F / dragonSize, 1.0F / dragonSize);
                    // Player hips sit ~0.703b above feet; -0.62b puts pelvis flush on the dorsal anchor across all tiers
                    matrixStackIn.translate(0.0F, -SEAT_DROP_Y, 0.0F);

                    if (passenger instanceof LivingEntity living) {
                        float savedYRot = living.getYRot();
                        float savedYRotO = living.yRotO;
                        float savedYBodyRot = living.yBodyRot;
                        float savedYBodyRotO = living.yBodyRotO;
                        float savedYHeadRot = living.yHeadRot;
                        float savedYHeadRotO = living.yHeadRotO;
                        float savedXRot = living.getXRot();
                        float savedXRotO = living.xRotO;
                        try {
                            living.setYRot(dragon.yBodyRot);
                            living.yRotO = dragon.yBodyRotO;
                            living.yBodyRot = dragon.yBodyRot;
                            living.yBodyRotO = dragon.yBodyRotO;
                            living.yHeadRot = dragon.yBodyRot;
                            living.yHeadRotO = dragon.yBodyRotO;
                            living.setXRot(0.0F);
                            living.xRotO = 0.0F;
                            hooks.renderPassenger(passenger, partialTicks, matrixStackIn, bufferIn, packedLightIn);
                        } finally {
                            living.setYRot(savedYRot);
                            living.yRotO = savedYRotO;
                            living.yBodyRot = savedYBodyRot;
                            living.yBodyRotO = savedYBodyRotO;
                            living.yHeadRot = savedYHeadRot;
                            living.yHeadRotO = savedYHeadRotO;
                            living.setXRot(savedXRot);
                            living.xRotO = savedXRotO;
                        }
                    } else {
                        hooks.renderPassenger(passenger, partialTicks, matrixStackIn, bufferIn, packedLightIn);
                    }
                } else {
                    if (shakeTick == 0 || shakeTick >= 15) {
                        hooks.translateToBody(matrixStackIn);
                    }
                    if ((shakeTick == 0 || shakeTick >= 15) || dragonData.iaf$isFlying()) {
                        hooks.translateToHead(matrixStackIn);
                        if (dragonData.iaf$getDragonKind() == DragonKind.LIGHTNING) {
                            matrixStackIn.translate(0.1F, -0.2F, -0.1F);
                        }
                        EntityRenderer<?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(passenger);
                        EntityModel<?> model = (renderer instanceof MobRenderer<?, ?> mobRenderer)
                                ? mobRenderer.getModel()
                                : null;
                        if ((passenger.getBbHeight() > passenger.getBbWidth() || model instanceof HumanoidModel)
                                && !(model instanceof QuadrupedModel)
                                && !(model instanceof HorseModel)) {
                            matrixStackIn.translate(
                                    -0.15F * passenger.getBbHeight(),
                                    0.1F * dragonSize - 0.1F * passenger.getBbHeight(),
                                    -0.1F * dragonSize - 0.1F * passenger.getBbWidth()
                            );
                            matrixStackIn.mulPose(Axis.ZP.rotationDegrees(90.0F));
                            matrixStackIn.mulPose(Axis.YP.rotationDegrees(45.0F));
                        } else {
                            boolean horse = model instanceof HorseModel;
                            matrixStackIn.translate(
                                    (horse ? -0.08F : -0.15F) * passenger.getBbWidth(),
                                    0.1F * dragonSize - 0.15F * passenger.getBbWidth(),
                                    -0.1F * dragonSize - 0.1F * passenger.getBbWidth()
                            );
                            matrixStackIn.mulPose(Axis.XN.rotationDegrees(90.0F));
                        }
                    } else {
                        matrixStackIn.translate(0.0F, 0.555F * dragonSize, -0.5F * dragonSize);
                    }

                    float preyYaw = Mth.lerp(partialTicks, passenger.yRotO, passenger.getYRot());
                    matrixStackIn.mulPose(Axis.ZP.rotationDegrees(180.0F));
                    matrixStackIn.mulPose(Axis.YP.rotationDegrees(preyYaw + 180.0F));
                    matrixStackIn.scale(1.0F / dragonSize, 1.0F / dragonSize, 1.0F / dragonSize);
                    matrixStackIn.translate(0.0F, -0.25F, 0.0F);
                    hooks.renderPassenger(passenger, partialTicks, matrixStackIn, bufferIn, packedLightIn);
                }
            } finally {
                matrixStackIn.popPose();
                hooks.endRiderRender(passenger);
            }
        }
        return true;
    }

    private static void positionSeatedRiderInModelSpace(
            PoseStack matrixStackIn,
            @Nullable TabulaModelAccess tabulaModel,
            int seatIndex,
            LayerHooks hooks
    ) {
        // Tabula model space is scaled by dragonSize (-Y = up); anchor flush on dorsal cube tops (-2.0/-1.8/-1.5 px + armor clearance)
        if (seatIndex <= 0) {
            hooks.translateToBody(matrixStackIn);
            matrixStackIn.translate(0.0F, -0.135F, -0.06F);
            return;
        }

        if (seatIndex == 1) {
            ModelBoxAccess bodyUpper = tabulaModel != null ? tabulaModel.di$getCube("BodyUpper") : null;
            if (bodyUpper != null) {
                hooks.postRenderBox(bodyUpper, matrixStackIn);
                matrixStackIn.translate(0.0F, -0.120F, 0.34F);
            } else {
                hooks.translateToBody(matrixStackIn);
                matrixStackIn.translate(0.0F, -0.135F, 0.28F);
            }
            return;
        }

        ModelBoxAccess bodyUpper = tabulaModel != null ? tabulaModel.di$getCube("BodyUpper") : null;
        ModelBoxAccess bodyLower = tabulaModel != null ? tabulaModel.di$getCube("BodyLower") : null;
        if (bodyUpper != null && bodyLower != null) {
            hooks.postRenderBox(bodyUpper, matrixStackIn);
            hooks.postRenderBox(bodyLower, matrixStackIn);
            matrixStackIn.translate(0.0F, -0.100F, 0.30F);
        } else {
            hooks.translateToBody(matrixStackIn);
            matrixStackIn.translate(0.0F, -0.135F, 0.62F);
        }
    }

    // Returns: -1 = cancel render, 0 = continue without push, 1 = pushed rescue seat pose
    public static int prepareRenderEntity(Entity entityIn, PoseStack matrixStack) {
        if (DragonClientEffects.isRenderingScreen()) {
            return 0;
        }
        Minecraft mc = Minecraft.getInstance();
        if (entityIn == mc.player && mc.options.getCameraType().isFirstPerson()) {
            return -1;
        }
        if (entityIn != null) {
            TamableAnimal dragon = IafCompat.asDragon(entityIn.getVehicle());
            if (dragon != null
                    && dragon.getControllingPassenger() == entityIn
                    && dragon instanceof DragonRescueAccess rescue
                    && rescue.draconicimpulse$isRescueSeatingActive()) {
                float seatOffsetY = rescue.draconicimpulse$getInterpolatedRescueSeatOffsetY(mc.getPartialTick());
                if (Math.abs(seatOffsetY) > 0.002F) {
                    matrixStack.pushPose();
                    matrixStack.translate(0.0D, seatOffsetY, 0.0D);
                    return 1;
                }
            }
        }
        return 0;
    }
}
