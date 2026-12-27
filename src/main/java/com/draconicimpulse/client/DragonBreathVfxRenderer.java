package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.client.DragonMagicCircleRenderer.LightningCircle;
import com.draconicimpulse.client.particle.ModParticleProviders;
import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.entity.DragonBreathMath;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonSeats;
import com.draconicimpulse.network.S2CLightningChainPacket;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, value = Dist.CLIENT)
public final class DragonBreathVfxRenderer {
    private static final ResourceLocation TEX_BOLT = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/snow.png");

    private static final float SHADER_BLOOM_OUTER = 0.34F;
    private static final float SHADER_BLOOM_CORE = 0.60F;
    private static final float CIRCLE_CLEARANCE = 0.45F;
    private static final double PARTICLE_CULL_DIST_SQR = 224.0D * 224.0D;

    private static final Map<Integer, ActiveBreath> ACTIVE_BREATHS = new HashMap<>();
    private static final List<ChainArc> CHAIN_ARCS = new ArrayList<>();
    private static ClientLevel lastLevel = null;

    private static final class ActiveBreath {
        final int dragonId;
        DragonKind kind;
        Vec3 start;
        Vec3 end;
        Vec3 dir;
        float renderSize;
        boolean playerMounted;
        boolean hitBlock;
        Vec3 hitNormal;
        int fadeTicks;
        boolean activeThisTick;
        LightningCircle circle;

        ActiveBreath(int dragonId, DragonKind kind, DragonBreathMath.BreathRay ray, float renderSize, boolean playerMounted) {
            this.dragonId = dragonId;
            update(kind, ray, renderSize, playerMounted);
        }

        void update(DragonKind kind, DragonBreathMath.BreathRay ray, float renderSize, boolean playerMounted) {
            this.kind = kind;
            this.start = ray.start();
            this.end = ray.end();
            this.dir = ray.dir();
            this.renderSize = renderSize;
            this.playerMounted = playerMounted;
            this.hitBlock = ray.hitBlock();
            this.hitNormal = ray.hitNormal();
            this.fadeTicks = 3;
            this.activeThisTick = true;
        }
    }

    private static final class ChainArc {
        final Vec3 from;
        final Vec3 to;
        final int seed;
        int age;
        final int maxAge;

        ChainArc(Vec3 from, Vec3 to, int seed, int maxAge) {
            this.from = from;
            this.to = to;
            this.seed = seed;
            this.maxAge = maxAge;
        }
    }

    private DragonBreathVfxRenderer() {
    }

    public static void pushIceSpikeTransform(Fireball entity, PoseStack poseStack) {
        float scale = 2.9F;
        Entity owner = entity.getOwner();
        if (owner instanceof TamableAnimal dragon && IafCompat.isDragon(dragon)) {
            float size = Mth.clamp(IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F, 0.35F, 2.4F);
            scale = Mth.clamp(2.45F + size * 0.45F, 2.6F, 3.2F);
        }
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.5D, 0.0D);
        Vec3 vel = entity.getDeltaMovement();
        if (vel.lengthSqr() > 1.0E-5D) {
            float yaw = (float) (Mth.atan2(vel.x, vel.z) * Mth.RAD_TO_DEG);
            float horiz = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
            float pitch = (float) (Mth.atan2(vel.y, horiz) * Mth.RAD_TO_DEG);
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
        }
        poseStack.scale(scale, scale, scale);
        poseStack.translate(0.0D, -0.5D, 0.0D);
    }

    public static void addChainArcs(List<S2CLightningChainPacket.Arc> arcs) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || arcs.isEmpty()) {
            return;
        }
        RandomSource rng = level.random;
        for (S2CLightningChainPacket.Arc a : arcs) {
            if (CHAIN_ARCS.size() >= 48) {
                CHAIN_ARCS.remove(0);
            }
            Vec3 from = new Vec3(a.x1(), a.y1(), a.z1());
            Vec3 to = new Vec3(a.x2(), a.y2(), a.z2());
            CHAIN_ARCS.add(new ChainArc(from, to, rng.nextInt(1_000_000), 8));
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ACTIVE_BREATHS.clear();
        CHAIN_ARCS.clear();
        DragonClientEffects.stopWildBreathSounds();
        lastLevel = null;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            ACTIVE_BREATHS.clear();
            CHAIN_ARCS.clear();
            DragonClientEffects.stopWildBreathSounds();
            lastLevel = null;
            return;
        }
        if (level != lastLevel) {
            ACTIVE_BREATHS.clear();
            CHAIN_ARCS.clear();
            DragonClientEffects.stopWildBreathSounds();
            lastLevel = level;
        }
        if (mc.isPaused()) {
            return;
        }

        for (ActiveBreath b : ACTIVE_BREATHS.values()) {
            b.activeThisTick = false;
        }
        DragonClientEffects.beginWildBreathAudioTick();

        Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
        RandomSource rng = level.random;

        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof TamableAnimal dragon && IafCompat.isDragon(dragon)) {
                IafDragon iaf = IafCompat.dragon(dragon);
                if (!iaf.iaf$isModelDead()) {
                    DragonKind kind = iaf.iaf$getDragonKind();
                    boolean breathing = iaf.iaf$isBreathingFire()
                            || (kind == DragonKind.LIGHTNING && iaf.iaf$getLightningTarget() != null);
                    if (breathing) {
                        boolean playerMounted = DragonSeats.isOwnerPiloting(dragon);
                        DragonBreathMath.BreathRay ray = DragonBreathMath.traceBreath(dragon, 1.0F);
                        if (!playerMounted) {
                            DragonClientEffects.trackWildDragonBreath(dragon, kind, ray.start(), camPos);
                        }
                        if (kind == DragonKind.LIGHTNING) {
                            float renderSize = iaf.iaf$getRenderSize();
                            ActiveBreath state = ACTIVE_BREATHS.get(dragon.getId());
                            if (state == null) {
                                ACTIVE_BREATHS.put(dragon.getId(), new ActiveBreath(dragon.getId(), kind, ray, renderSize, playerMounted));
                            } else {
                                state.update(kind, ray, renderSize, playerMounted);
                            }
                        } else if (dragon.distanceToSqr(camPos) < PARTICLE_CULL_DIST_SQR) {
                            spawnBreathParticles(level, kind, ray, rng, playerMounted);
                        }
                    }
                }
            } else if (entity.distanceToSqr(camPos) < PARTICLE_CULL_DIST_SQR) {
                String simpleName = entity.getClass().getSimpleName();
                if (simpleName.contains("DragonFireCharge")) {
                    spawnFireChargeParticles(level, entity, rng);
                } else if (simpleName.contains("DragonIceCharge")) {
                    spawnIceChargeParticles(level, entity, rng);
                }
            }
        }

        DragonClientEffects.finishWildBreathAudioTick(mc);

        Iterator<ActiveBreath> it = ACTIVE_BREATHS.values().iterator();
        while (it.hasNext()) {
            ActiveBreath b = it.next();
            if (!b.activeThisTick) {
                b.fadeTicks--;
                if (b.fadeTicks <= 0) {
                    it.remove();
                }
            }
        }

        Iterator<ChainArc> arcIt = CHAIN_ARCS.iterator();
        while (arcIt.hasNext()) {
            ChainArc arc = arcIt.next();
            arc.age++;
            if (arc.age >= arc.maxAge) {
                arcIt.remove();
            }
        }
    }

    private static void spawnFireChargeParticles(ClientLevel level, Entity charge, RandomSource rng) {
        double x = charge.getX();
        double y = charge.getY() + charge.getBbHeight() * 0.5D;
        double z = charge.getZ();
        for (int i = 0; i < 2; i++) {
            ModParticleProviders.spawnFireSpark(level,
                    x + (rng.nextDouble() - 0.5D) * 0.5D,
                    y + (rng.nextDouble() - 0.5D) * 0.5D,
                    z + (rng.nextDouble() - 0.5D) * 0.5D,
                    (rng.nextDouble() - 0.5D) * 0.14D,
                    (rng.nextDouble() - 0.5D) * 0.14D,
                    (rng.nextDouble() - 0.5D) * 0.14D,
                    0.85F, false);
        }
    }

    private static void spawnIceChargeParticles(ClientLevel level, Entity charge, RandomSource rng) {
        double x = charge.getX();
        double y = charge.getY() + charge.getBbHeight() * 0.5D;
        double z = charge.getZ();
        for (int i = 0; i < 2; i++) {
            ModParticleProviders.spawnIceSpark(level,
                    x + (rng.nextDouble() - 0.5D) * 0.45D,
                    y + (rng.nextDouble() - 0.5D) * 0.45D,
                    z + (rng.nextDouble() - 0.5D) * 0.45D,
                    (rng.nextDouble() - 0.5D) * 0.11D,
                    (rng.nextDouble() - 0.5D) * 0.09D,
                    (rng.nextDouble() - 0.5D) * 0.11D,
                    0.80F + rng.nextFloat() * 0.30F);
        }
    }

    private static void spawnBreathParticles(
            ClientLevel level,
            DragonKind kind,
            DragonBreathMath.BreathRay ray,
            RandomSource rng,
            boolean playerMounted
    ) {
        Vec3 start = ray.start();
        Vec3 end = ray.end();
        Vec3 dir = ray.dir();
        float scale = ray.scale();
        double len = Math.max(1.0D, ray.length());
        Vec3 right = perpendicular(dir);
        Vec3 up = dir.cross(right).normalize();
        double spreadMult = playerMounted ? 1.0D : 0.78D;

        if (kind == DragonKind.FIRE) {
            float particleScale = playerMounted ? scale : scale * 0.68F;
            int mouthCount = Mth.clamp((int) (6 + scale * 6.0F), 6, 18);
            if (!playerMounted) {
                mouthCount = Math.max(3, Math.round(mouthCount * 0.45F));
            }
            for (int i = 0; i < mouthCount; i++) {
                double t = rng.nextDouble() * 0.25D;
                double coneSpread = (0.08D + t * 0.35D) * scale * spreadMult;
                double angle = rng.nextDouble() * Mth.TWO_PI;
                double r = Math.sqrt(rng.nextDouble()) * coneSpread;
                Vec3 origin = start.lerp(end, t)
                        .add(right.scale(Math.cos(angle) * r))
                        .add(up.scale(Math.sin(angle) * r));

                double speed = (1.05D + rng.nextDouble() * 0.75D) * Mth.clamp(0.85F + scale * 0.25F, 0.90F, 1.55F);
                double jitter = 0.065D * particleScale;
                double vx = dir.x * speed + (rng.nextDouble() - 0.5D) * jitter;
                double vy = dir.y * speed + (rng.nextDouble() - 0.5D) * jitter;
                double vz = dir.z * speed + (rng.nextDouble() - 0.5D) * jitter;

                boolean triggerFlare = playerMounted || rng.nextFloat() < 0.35F;
                ModParticleProviders.setNextMaxLifetime(maxBreathParticleTicks(len, t, speed));
                ModParticleProviders.spawnFireSpark(level, origin.x, origin.y, origin.z, vx, vy, vz, particleScale, triggerFlare);
            }

            int streamCount = Mth.clamp((int) (len * 0.44D * Math.max(0.75F, scale * 0.7F)), 6, 34);
            if (!playerMounted) {
                streamCount = Math.max(3, Math.round(streamCount * 0.42F));
            }
            for (int i = 0; i < streamCount; i++) {
                double t = 0.20D + rng.nextDouble() * 0.78D;
                double coneSpread = (0.14D + t * 0.85D) * scale * spreadMult;
                double angle = rng.nextDouble() * Mth.TWO_PI;
                double r = Math.sqrt(rng.nextDouble()) * coneSpread;
                Vec3 pos = start.lerp(end, t)
                        .add(right.scale(Math.cos(angle) * r))
                        .add(up.scale(Math.sin(angle) * r));

                double speed = 0.78D + rng.nextDouble() * 0.58D;
                double jitter = 0.08D * particleScale;
                boolean triggerFlare = playerMounted || rng.nextFloat() < 0.35F;
                ModParticleProviders.setNextMaxLifetime(maxBreathParticleTicks(len, t, speed));
                ModParticleProviders.spawnFireSpark(level, pos.x, pos.y, pos.z,
                        dir.x * speed + (rng.nextDouble() - 0.5D) * jitter,
                        dir.y * speed + (rng.nextDouble() - 0.5D) * jitter,
                        dir.z * speed + (rng.nextDouble() - 0.5D) * jitter,
                        particleScale, triggerFlare);
            }

            if (ray.hitBlock() && (playerMounted || (level.getGameTime() & 1L) == 0L)) {
                Vec3 impact = end.add(ray.hitNormal().scale(0.18D));
                ModParticleProviders.spawnFireFlareBurst(level, impact.x, impact.y, impact.z,
                        playerMounted ? scale : particleScale * 0.85F);
            }
        } else if (kind == DragonKind.ICE) {
            float particleScale = playerMounted ? scale : scale * 0.68F;
            float sparkAlpha = ShaderCompat.isShaderPackActive()
                    ? (playerMounted ? 0.86F : 0.66F)
                    : (playerMounted ? 0.94F : 0.72F);

            int mouthSparks = Mth.clamp((int) (4 + scale * 3.2F), 4, 10);
            if (!playerMounted) {
                mouthSparks = Math.max(2, Math.round(mouthSparks * 0.45F));
            }
            for (int i = 0; i < mouthSparks; i++) {
                double t = rng.nextDouble() * 0.24D;
                double coneSpread = (0.08D + t * 0.34D) * scale * spreadMult;
                double angle = rng.nextDouble() * Mth.TWO_PI;
                double r = Math.sqrt(rng.nextDouble()) * coneSpread;
                Vec3 origin = start.lerp(end, t)
                        .add(right.scale(Math.cos(angle) * r))
                        .add(up.scale(Math.sin(angle) * r));

                double speed = (0.86D + rng.nextDouble() * 0.60D) * Mth.clamp(0.85F + scale * 0.22F, 0.90F, 1.48F);
                double spreadVel = 0.075D * particleScale;
                float sizeJitter = 0.78F + rng.nextFloat() * 0.40F;
                ModParticleProviders.setNextMaxLifetime(maxBreathParticleTicks(len, t, speed));
                ModParticleProviders.setNextAlpha(sparkAlpha * (0.86F + rng.nextFloat() * 0.14F));
                ModParticleProviders.spawnIceSpark(level, origin.x, origin.y, origin.z,
                        dir.x * speed + (rng.nextDouble() - 0.5D) * spreadVel,
                        dir.y * speed + (rng.nextDouble() - 0.5D) * spreadVel,
                        dir.z * speed + (rng.nextDouble() - 0.5D) * spreadVel,
                        particleScale * sizeJitter);
            }

            int streamSparks = Mth.clamp((int) (len * 0.32D * Math.max(0.72F, scale * 0.62F)), 5, 22);
            if (!playerMounted) {
                streamSparks = Math.max(3, Math.round(streamSparks * 0.42F));
            }
            for (int i = 0; i < streamSparks; i++) {
                double t = 0.16D + rng.nextDouble() * 0.80D;
                double coneSpread = (0.14D + t * 0.88D) * scale * spreadMult;
                double angle = rng.nextDouble() * Mth.TWO_PI;
                double r = Math.sqrt(rng.nextDouble()) * coneSpread;
                Vec3 pos = start.lerp(end, t)
                        .add(right.scale(Math.cos(angle) * r))
                        .add(up.scale(Math.sin(angle) * r));

                double speed = 0.58D + rng.nextDouble() * 0.46D;
                float sizeJitter = (0.82F + rng.nextFloat() * 0.44F) * (0.90F + (float) t * 0.24F);
                ModParticleProviders.setNextMaxLifetime(maxBreathParticleTicks(len, t, speed));
                ModParticleProviders.setNextAlpha(sparkAlpha * (0.84F + rng.nextFloat() * 0.16F));
                ModParticleProviders.spawnIceSpark(level, pos.x, pos.y, pos.z,
                        dir.x * speed + (rng.nextDouble() - 0.5D) * 0.095D,
                        dir.y * speed - 0.012D + (rng.nextDouble() - 0.5D) * 0.065D,
                        dir.z * speed + (rng.nextDouble() - 0.5D) * 0.095D,
                        particleScale * sizeJitter);
            }

            if (ray.hitBlock()) {
                int impactSparks = Mth.clamp((int) (3 + scale * 2.4F), 3, 8);
                if (!playerMounted) {
                    impactSparks = Math.max(2, Math.round(impactSparks * 0.42F));
                }
                Vec3 n = ray.hitNormal();
                Vec3 tangentA = perpendicular(n.lengthSqr() > 0.01D ? n.normalize() : dir.scale(-1.0D));
                Vec3 tangentB = (n.lengthSqr() > 0.01D ? n.normalize() : dir.scale(-1.0D)).cross(tangentA).normalize();
                for (int i = 0; i < impactSparks; i++) {
                    double angle = rng.nextDouble() * Mth.TWO_PI;
                    double dist = rng.nextDouble() * 0.72D * scale * spreadMult;
                    double speed = (0.14D + rng.nextDouble() * 0.20D) * Math.max(0.75F, particleScale * 0.85F);
                    Vec3 radial = tangentA.scale(Math.cos(angle)).add(tangentB.scale(Math.sin(angle)));
                    ModParticleProviders.setNextAlpha(sparkAlpha);
                    ModParticleProviders.spawnIceSpark(level,
                            end.x + radial.x * dist + n.x * 0.12D,
                            end.y + radial.y * dist + n.y * 0.12D + 0.06D,
                            end.z + radial.z * dist + n.z * 0.12D,
                            radial.x * speed + n.x * (0.08D + rng.nextDouble() * 0.08D),
                            radial.y * speed + n.y * (0.08D + rng.nextDouble() * 0.08D) + 0.03D,
                            radial.z * speed + n.z * (0.08D + rng.nextDouble() * 0.08D),
                            particleScale * (0.80F + rng.nextFloat() * 0.42F));
                }
            }
        }
    }

    static boolean deferLightningCircle(int dragonId, LightningCircle circle) {
        ActiveBreath breath = ACTIVE_BREATHS.get(dragonId);
        if (breath == null || breath.kind != DragonKind.LIGHTNING || breath.circle != null) {
            return false;
        }
        breath.circle = circle;
        return true;
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (ShaderCompat.isRenderingShadowPass()) {
            return;
        }
        if (ACTIVE_BREATHS.isEmpty() && CHAIN_ARCS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }

        float partialTick = event.getPartialTick();
        Vec3 camPos = event.getCamera().getPosition();
        long gameTime = level.getGameTime();
        int boltStep = (int) (gameTime / 2L);

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        RenderSystem.depthMask(false);
        try {
            PoseStack.Pose pose = poseStack.last();
            Matrix4f mat = pose.pose();
            Matrix3f norm = pose.normal();

            RenderType outerRt = DraconicRenderTypes.translucentVfx(TEX_BOLT);
            RenderType coreRt = DraconicRenderTypes.emissiveVfx(TEX_BOLT);

            VertexConsumer outerBuf = bufferSource.getBuffer(outerRt);
            for (ActiveBreath b : ACTIVE_BREATHS.values()) {
                renderBreathPass(outerBuf, mat, norm, level, b, camPos, partialTick, gameTime, boltStep, false);
            }
            for (ChainArc arc : CHAIN_ARCS) {
                renderChainArcPass(outerBuf, mat, norm, arc, camPos, partialTick, boltStep, false);
            }

            VertexConsumer coreBuf = bufferSource.getBuffer(coreRt);
            for (ActiveBreath b : ACTIVE_BREATHS.values()) {
                renderBreathPass(coreBuf, mat, norm, level, b, camPos, partialTick, gameTime, boltStep, true);
            }
            for (ChainArc arc : CHAIN_ARCS) {
                renderChainArcPass(coreBuf, mat, norm, arc, camPos, partialTick, boltStep, true);
            }

            bufferSource.endBatch(outerRt);
            if (coreRt != outerRt) {
                bufferSource.endBatch(coreRt);
            }
            for (ActiveBreath breath : ACTIVE_BREATHS.values()) {
                if (breath.circle != null) {
                    breath.circle.render(poseStack, bufferSource, camPos);
                    breath.circle = null;
                }
            }
        } finally {
            poseStack.popPose();
            RenderSystem.depthMask(true);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static void renderBreathPass(
            VertexConsumer buf,
            Matrix4f mat,
            Matrix3f norm,
            ClientLevel level,
            ActiveBreath b,
            Vec3 camPos,
            float partialTick,
            long gameTime,
            int boltStep,
            boolean corePass
    ) {
        if (b.kind != DragonKind.LIGHTNING) {
            return;
        }
        Vec3 start = b.start;
        Vec3 end = b.end;
        Vec3 dir = b.dir;
        float renderSize = b.renderSize;
        boolean playerMounted = b.playerMounted;
        boolean hitSurface = b.hitBlock;
        Vec3 hitNormal = b.hitNormal;

        Entity e = level.getEntity(b.dragonId);
        if (b.activeThisTick && e instanceof TamableAnimal dragon && IafCompat.isDragon(dragon)) {
            DragonBreathMath.BreathRay live = DragonBreathMath.traceBreath(dragon, partialTick);
            start = live.start();
            end = live.end();
            dir = live.dir();
            renderSize = IafCompat.dragon(dragon).iaf$getRenderSize();
            playerMounted = DragonSeats.isOwnerPiloting(dragon);
            hitSurface = live.hitBlock();
            hitNormal = live.hitNormal();
        }

        float fade = Mth.clamp(b.fadeTicks / 3.0F, 0.0F, 1.0F);
        double len = start.distanceTo(end);
        if (len < 0.35D || fade <= 0.01F) {
            return;
        }

        if (b.circle != null) {
            Vec3 toImpact = end.subtract(b.circle.center());
            if (toImpact.dot(b.circle.aim()) <= CIRCLE_CLEARANCE) {
                return;
            }
            dir = toImpact.normalize();
            start = b.circle.center().add(dir.scale(CIRCLE_CLEARANCE));
        }

        renderLightningBreath(buf, mat, norm, start, end, dir, len, renderSize, fade, hitSurface, hitNormal, camPos, gameTime, boltStep, b.dragonId, corePass, playerMounted);
    }

    private static void renderLightningBreath(
            VertexConsumer buf,
            Matrix4f mat,
            Matrix3f norm,
            Vec3 start,
            Vec3 end,
            Vec3 dir,
            double len,
            float renderSize,
            float fade,
            boolean hitSurface,
            Vec3 hitNormal,
            Vec3 camPos,
            long gameTime,
            int boltStep,
            int seed,
            boolean corePass,
            boolean playerMounted
    ) {
        float sizeFactor = Mth.clamp(renderSize / 3.0F, 0.30F, 2.50F);
        float widthMult = playerMounted ? 1.0F : 0.66F;
        float alphaMult = playerMounted ? 1.0F : 0.62F;
        float bloomMult = playerMounted ? 1.0F : 0.72F;
        float wScale = Mth.clamp(0.58F + sizeFactor * 0.60F, 0.68F, 2.05F) * widthMult;
        float startW = (corePass ? 0.068F : 0.165F) * wScale;
        float endW = (corePass ? 0.036F : 0.092F) * wScale;
        float bloom = (corePass ? SHADER_BLOOM_CORE : SHADER_BLOOM_OUTER) * bloomMult;
        float cr = corePass ? 0.90F : 0.56F;
        float cg = corePass ? 0.96F : 0.18F;
        float cb = corePass ? 1.00F : 0.98F;
        float alpha = fade * (corePass ? 0.98F : 0.62F) * alphaMult;

        int depth = len < 6.0D ? 3 : (len < 20.0D ? 4 : 5);
        float maxDisp = Mth.clamp((float) (len * 0.044D), 0.18F, 0.92F) * Mth.clamp(0.75F + sizeFactor * 0.22F, 0.75F, 1.25F);
        int stepSeed = seed * 97 + boltStep * 53;

        Vec3[] mainPts = buildMidpointBolt(start, end, dir, depth, maxDisp, stepSeed);
        emitConnectedBolt(buf, mat, norm, mainPts, startW, endW, camPos, cr, cg, cb, alpha, bloom);

        Vec3 right = perpendicular(dir);
        Vec3 up = dir.cross(right).normalize();

        int secondaryCount = renderSize >= 4.2F ? 4 : (renderSize >= 2.2F ? 3 : 2);
        if (!playerMounted) {
            secondaryCount = Math.max(1, secondaryCount - 2);
        }
        float orbitRadius = Mth.clamp((float) (0.20D + len * 0.020D), 0.22F, 0.74F) * Mth.clamp(0.68F + sizeFactor * 0.32F, 0.68F, 1.40F) * (playerMounted ? 1.0F : 0.78F);
        float twistTurns = Mth.clamp((float) (len * 0.045D), 0.65F, 1.85F);
        int secDepth = len < 8.0D ? 3 : 4;
        float secAlpha = alpha * (corePass ? 0.88F : 0.80F);

        for (int a = 0; a < secondaryCount; a++) {
            int arcStep = (int) ((gameTime + a) / 2L);
            int arcSeed = seed * 131 + arcStep * 59 + a * 271;
            double baseAng = (Mth.TWO_PI * a) / secondaryCount + DragonMath.hash01(arcSeed + 3, 1) * 0.85D;
            double mouthR = (0.07D + DragonMath.hash01(arcSeed + 7, 1) * 0.09D) * wScale;
            Vec3 arcStart = start
                    .add(right.scale(Math.cos(baseAng) * mouthR))
                    .add(up.scale(Math.sin(baseAng) * mouthR));
            double endR = 0.05D * wScale;
            double endAng = baseAng + twistTurns * Mth.TWO_PI;
            Vec3 arcEnd = end
                    .add(right.scale(Math.cos(endAng) * endR))
                    .add(up.scale(Math.sin(endAng) * endR));

            Vec3[] secPts = buildSecondaryArc(arcStart, arcEnd, dir, right, up, secDepth,
                    orbitRadius, maxDisp * 0.58F, twistTurns, baseAng, arcSeed);
            float secStartW = startW * (0.44F + 0.14F * DragonMath.hash01(arcSeed + 11, 1));
            float secEndW = endW * (0.38F + 0.14F * DragonMath.hash01(arcSeed + 17, 1));
            emitConnectedBolt(buf, mat, norm, secPts, secStartW, secEndW, camPos, cr, cg, cb, secAlpha, bloom);
        }

        int branches = Mth.clamp((int) (2 + len * 0.11D + sizeFactor * 1.4F), 3, 9);
        if (!playerMounted) {
            branches = Math.max(2, branches / 2);
        }
        for (int i = 0; i < branches; i++) {
            int bSeed = stepSeed + (i + 1) * 191;
            float baseFrac = 0.14F + (i + 0.5F) * (0.74F / branches);
            float frac = Mth.clamp(baseFrac + (DragonMath.hash01(bSeed + 3, 1) - 0.5F) * 0.08F, 0.12F, 0.90F);
            int idx = Mth.clamp((int) (frac * (mainPts.length - 1)), 1, mainPts.length - 2);
            Vec3 anchor = mainPts[idx];
            double ang = DragonMath.hash01(bSeed + 17, 1) * Mth.TWO_PI;
            double spread = 0.50D + DragonMath.hash01(bSeed + 23, 1) * 0.35D;
            double branchLen = Mth.clamp((float) (len * (0.08D + DragonMath.hash01(bSeed + 29, 1) * 0.06D)), 0.95F, 2.55F) * wScale;
            Vec3 branchDir = dir.scale(0.76D)
                    .add(right.scale(Math.cos(ang) * spread))
                    .add(up.scale(Math.sin(ang) * spread))
                    .normalize();
            Vec3 branchEnd = anchor.add(branchDir.scale(branchLen));
            Vec3[] branchPts = buildMidpointBolt(anchor, branchEnd, branchDir, 2, (float) (branchLen * 0.14D), bSeed + 41);
            emitConnectedBolt(buf, mat, norm, branchPts, startW * 0.42F, startW * 0.08F, camPos, cr, cg, cb, alpha * 0.84F, bloom);
        }

        emitMouthCrackles(buf, mat, norm, start, dir, right, up, sizeFactor, wScale, startW, cr, cg, cb, alpha, bloom, camPos, stepSeed + 211, corePass, playerMounted);

        if (hitSurface) {
            emitImpactCrackles(buf, mat, norm, end, hitNormal, dir, sizeFactor, wScale, startW, cr, cg, cb, alpha, bloom, camPos, stepSeed + 313, corePass, playerMounted);
        }
    }

    private static Vec3[] buildSecondaryArc(
            Vec3 start,
            Vec3 end,
            Vec3 dir,
            Vec3 right,
            Vec3 up,
            int depth,
            float orbitRadius,
            float jitterDisp,
            float twistTurns,
            double baseAngle,
            int seed
    ) {
        Vec3[] pts = buildMidpointBolt(start, end, dir, depth, jitterDisp, seed);
        int last = pts.length - 1;
        for (int i = 1; i < last; i++) {
            float t = i / (float) last;
            float env = Mth.sin(t * Mth.PI);
            double ang = baseAngle + t * twistTurns * Mth.TWO_PI + (DragonMath.hash01(seed + i * 43, 1) - 0.5D) * 0.90D;
            double r = orbitRadius * env * (0.55D + DragonMath.hash01(seed + i * 89 + 5, 1) * 0.75D);
            pts[i] = pts[i]
                    .add(right.scale(Math.cos(ang) * r))
                    .add(up.scale(Math.sin(ang) * r));
        }
        return pts;
    }

    private static void emitMouthCrackles(
            VertexConsumer buf,
            Matrix4f mat,
            Matrix3f norm,
            Vec3 mouth,
            Vec3 dir,
            Vec3 right,
            Vec3 up,
            float sizeFactor,
            float wScale,
            float baseWidth,
            float cr, float cg, float cb, float alpha,
            float bloom,
            Vec3 camPos,
            int seed,
            boolean corePass,
            boolean playerMounted
    ) {
        int count = Mth.clamp((int) (3 + sizeFactor * 2.4F), 3, 7);
        if (!playerMounted) {
            count = Math.max(2, count / 2);
        }
        for (int i = 0; i < count; i++) {
            float h1 = DragonMath.hash01(seed + i * 29, 1);
            float h2 = DragonMath.hash01(seed + i * 61 + 7, 1);
            double ang = (Mth.TWO_PI * i) / count + (h1 - 0.5D) * 0.85D;
            double len = (0.55D + h2 * 0.80D) * wScale;
            double radial = 0.55D + h1 * 0.40D;
            Vec3 cDir = dir.scale(0.68D + h2 * 0.25D)
                    .add(right.scale(Math.cos(ang) * radial))
                    .add(up.scale(Math.sin(ang) * radial))
                    .normalize();
            Vec3 cEnd = mouth.add(cDir.scale(len));
            Vec3[] pts = buildMidpointBolt(mouth, cEnd, cDir, 2, 0.14F * wScale, seed + i * 83);
            emitConnectedBolt(buf, mat, norm, pts, baseWidth * 0.38F, baseWidth * 0.06F, camPos, cr, cg, cb, alpha * 0.88F, bloom);
        }

        float flashSize = (corePass ? 0.14F : 0.28F) * wScale * (playerMounted ? 1.0F : 0.72F);
        emitBillboardDiamond(buf, mat, norm, mouth, camPos, flashSize, cr, cg, cb, alpha * 0.86F, bloom);
    }

    private static void emitImpactCrackles(
            VertexConsumer buf,
            Matrix4f mat,
            Matrix3f norm,
            Vec3 impact,
            Vec3 hitNormal,
            Vec3 dir,
            float sizeFactor,
            float wScale,
            float baseWidth,
            float cr, float cg, float cb, float alpha,
            float bloom,
            Vec3 camPos,
            int seed,
            boolean corePass,
            boolean playerMounted
    ) {
        Vec3 axis = hitNormal.lengthSqr() > 0.01D ? hitNormal.normalize() : dir.scale(-1.0D);
        Vec3 tangentA = perpendicular(axis);
        Vec3 tangentB = axis.cross(tangentA).normalize();

        int count = Mth.clamp((int) (4 + sizeFactor * 3.0F), 5, 10);
        if (!playerMounted) {
            count = Math.max(2, count / 2);
        }
        for (int i = 0; i < count; i++) {
            float h1 = DragonMath.hash01(seed + i * 31, 1);
            float h2 = DragonMath.hash01(seed + i * 67 + 13, 1);
            double ang = (Mth.TWO_PI * i) / count + (h1 - 0.5D) * 0.85D;
            double len = (0.55D + h2 * 0.80D) * wScale;
            Vec3 cDir = tangentA.scale(Math.cos(ang) * 0.86D)
                    .add(tangentB.scale(Math.sin(ang) * 0.86D))
                    .add(axis.scale(0.28D + h1 * 0.42D))
                    .normalize();
            Vec3 cEnd = impact.add(cDir.scale(len));
            Vec3[] pts = buildMidpointBolt(impact, cEnd, cDir, 2, 0.16F * wScale, seed + i * 97);
            emitConnectedBolt(buf, mat, norm, pts, baseWidth * 0.42F, baseWidth * 0.07F, camPos, cr, cg, cb, alpha * 0.90F, bloom);
        }

        float flashSize = (corePass ? 0.22F : 0.42F) * wScale * (playerMounted ? 1.0F : 0.65F);
        emitBillboardDiamond(buf, mat, norm, impact, camPos, flashSize, cr, cg, cb, alpha * 0.90F, bloom);
    }

    private static void renderChainArcPass(
            VertexConsumer buf,
            Matrix4f mat,
            Matrix3f norm,
            ChainArc arc,
            Vec3 camPos,
            float partialTick,
            int boltStep,
            boolean corePass
    ) {
        float life = 1.0F - Mth.clamp((arc.age + partialTick) / arc.maxAge, 0.0F, 1.0F);
        if (life <= 0.02F) {
            return;
        }
        Vec3 delta = arc.to.subtract(arc.from);
        double len = delta.length();
        if (len < 0.15D) {
            return;
        }
        Vec3 dir = delta.scale(1.0D / len);
        float bloom = corePass ? SHADER_BLOOM_CORE : SHADER_BLOOM_OUTER;
        float startW = corePass ? 0.044F : 0.105F;
        float endW = corePass ? 0.024F : 0.056F;
        float cr = corePass ? 0.90F : 0.56F;
        float cg = corePass ? 0.96F : 0.18F;
        float cb = corePass ? 1.00F : 0.98F;
        float alpha = life * (corePass ? 0.98F : 0.68F);

        int depth = len < 3.5D ? 2 : 3;
        float maxDisp = Mth.clamp((float) (len * 0.095D), 0.16F, 0.48F);
        int stepSeed = arc.seed + boltStep * 41;

        Vec3[] pts = buildMidpointBolt(arc.from, arc.to, dir, depth, maxDisp, stepSeed);
        emitConnectedBolt(buf, mat, norm, pts, startW, endW, camPos, cr, cg, cb, alpha, bloom);

        Vec3 right = perpendicular(dir);
        Vec3 up = dir.cross(right).normalize();

        if (len > 0.8D) {
            double ang = DragonMath.hash01(stepSeed + 19, 1) * Mth.TWO_PI;
            float orbit = Mth.clamp((float) (len * 0.055D), 0.12F, 0.34F);
            Vec3[] twinPts = buildSecondaryArc(arc.from, arc.to, dir, right, up, depth, orbit, maxDisp * 0.55F, 0.85F, ang, stepSeed + 113);
            emitConnectedBolt(buf, mat, norm, twinPts, startW * 0.46F, endW * 0.38F, camPos, cr, cg, cb, alpha * 0.78F, bloom);
        }

        for (int i = 0; i < 2; i++) {
            float h = DragonMath.hash01(stepSeed + 53 + i * 37, 1);
            double ang = h * Mth.TWO_PI + i * Mth.PI;
            Vec3 cDir = right.scale(Math.cos(ang)).add(up.scale(Math.sin(ang))).add(dir.scale(0.32D)).normalize();
            Vec3 cEnd = arc.to.add(cDir.scale(0.45D + h * 0.42D));
            Vec3[] cPts = buildMidpointBolt(arc.to, cEnd, cDir, 2, 0.12F, stepSeed + 71 + i * 29);
            emitConnectedBolt(buf, mat, norm, cPts, startW * 0.44F, startW * 0.09F, camPos, cr, cg, cb, alpha * 0.86F, bloom);
        }

        emitBillboardDiamond(buf, mat, norm, arc.to, camPos, corePass ? 0.16F : 0.32F, cr, cg, cb, alpha * 0.88F, bloom);
    }

    private static Vec3[] buildMidpointBolt(Vec3 start, Vec3 end, Vec3 dir, int depth, float maxDisp, int seed) {
        int count = 1 << depth;
        Vec3[] pts = new Vec3[count + 1];
        pts[0] = start;
        pts[count] = end;

        Vec3 right = perpendicular(dir);
        Vec3 up = dir.cross(right).normalize();

        float amp = maxDisp;
        int salt = seed;
        for (int step = count >> 1; step >= 1; step >>= 1) {
            for (int i = step; i < count; i += step << 1) {
                Vec3 a = pts[i - step];
                Vec3 b = pts[i + step];
                float t = i / (float) count;
                float env = Mth.sin(t * Mth.PI);
                float fade = 0.25F + 0.75F * env;
                float dx = DragonMath.hashSigned(salt + i * 37, 1) * amp * fade;
                float dy = DragonMath.hashSigned(salt + i * 73 + 11, 1) * amp * fade;
                pts[i] = new Vec3(
                        (a.x + b.x) * 0.5D + right.x * dx + up.x * dy,
                        (a.y + b.y) * 0.5D + right.y * dx + up.y * dy,
                        (a.z + b.z) * 0.5D + right.z * dx + up.z * dy
                );
            }
            amp *= 0.54F;
            salt = salt * 31 + 17;
        }
        return pts;
    }

    private static void emitConnectedBolt(
            VertexConsumer buf,
            Matrix4f mat,
            Matrix3f norm,
            Vec3[] pts,
            float startWidth,
            float endWidth,
            Vec3 camPos,
            float r, float g, float b, float alpha,
            float bloom
    ) {
        int last = pts.length - 1;
        if (last < 1) {
            return;
        }

        Vec3[] sides = new Vec3[pts.length];
        for (int i = 0; i <= last; i++) {
            Vec3 tangent;
            if (i == 0) {
                tangent = pts[1].subtract(pts[0]);
            } else if (i == last) {
                tangent = pts[last].subtract(pts[last - 1]);
            } else {
                tangent = pts[i + 1].subtract(pts[i - 1]);
            }
            if (tangent.lengthSqr() < 1.0E-7D) {
                tangent = pts[last].subtract(pts[0]);
            }
            Vec3 toCam = camPos.subtract(pts[i]);
            Vec3 side = tangent.cross(toCam);
            if (side.lengthSqr() < 1.0E-7D) {
                side = perpendicular(tangent.normalize());
            } else {
                side = side.normalize();
            }
            sides[i] = side;
        }

        for (int i = 0; i < last; i++) {
            Vec3 a = pts[i];
            Vec3 bp = pts[i + 1];
            float t0 = i / (float) last;
            float t1 = (i + 1) / (float) last;
            float w0 = Mth.lerp(t0, startWidth, endWidth);
            float w1 = Mth.lerp(t1, startWidth, endWidth);

            float ax = (float) (a.x - camPos.x);
            float ay = (float) (a.y - camPos.y);
            float az = (float) (a.z - camPos.z);
            float bx = (float) (bp.x - camPos.x);
            float by = (float) (bp.y - camPos.y);
            float bz = (float) (bp.z - camPos.z);

            float sax = (float) sides[i].x * w0;
            float say = (float) sides[i].y * w0;
            float saz = (float) sides[i].z * w0;
            float sbx = (float) sides[i + 1].x * w1;
            float sby = (float) sides[i + 1].y * w1;
            float sbz = (float) sides[i + 1].z * w1;

            DraconicRenderTypes.emitVfxVertex(buf, mat, norm, ax - sax, ay - say, az - saz, r, g, b, alpha, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, bloom);
            DraconicRenderTypes.emitVfxVertex(buf, mat, norm, ax + sax, ay + say, az + saz, r, g, b, alpha, 1.0F, 0.0F, 0.0F, 1.0F, 0.0F, bloom);
            DraconicRenderTypes.emitVfxVertex(buf, mat, norm, bx + sbx, by + sby, bz + sbz, r, g, b, alpha, 1.0F, 1.0F, 0.0F, 1.0F, 0.0F, bloom);
            DraconicRenderTypes.emitVfxVertex(buf, mat, norm, bx - sbx, by - sby, bz - sbz, r, g, b, alpha, 0.0F, 1.0F, 0.0F, 1.0F, 0.0F, bloom);
        }
    }

    private static void emitBillboardDiamond(
            VertexConsumer buf,
            Matrix4f mat,
            Matrix3f norm,
            Vec3 center,
            Vec3 camPos,
            float size,
            float r, float g, float b, float alpha,
            float bloom
    ) {
        Vec3 toCam = camPos.subtract(center);
        if (toCam.lengthSqr() < 1.0E-6D) {
            return;
        }
        Vec3 fwd = toCam.normalize();
        Vec3 right = perpendicular(fwd).scale(size);
        Vec3 up = fwd.cross(right.normalize()).normalize().scale(size);

        float cx = (float) (center.x - camPos.x);
        float cy = (float) (center.y - camPos.y);
        float cz = (float) (center.z - camPos.z);

        DraconicRenderTypes.emitVfxVertex(buf, mat, norm, cx + (float) up.x, cy + (float) up.y, cz + (float) up.z, r, g, b, alpha, 0.5F, 0.0F, 0.0F, 1.0F, 0.0F, bloom);
        DraconicRenderTypes.emitVfxVertex(buf, mat, norm, cx + (float) right.x, cy + (float) right.y, cz + (float) right.z, r, g, b, alpha, 1.0F, 0.5F, 0.0F, 1.0F, 0.0F, bloom);
        DraconicRenderTypes.emitVfxVertex(buf, mat, norm, cx - (float) up.x, cy - (float) up.y, cz - (float) up.z, r, g, b, alpha, 0.5F, 1.0F, 0.0F, 1.0F, 0.0F, bloom);
        DraconicRenderTypes.emitVfxVertex(buf, mat, norm, cx - (float) right.x, cy - (float) right.y, cz - (float) right.z, r, g, b, alpha, 0.0F, 0.5F, 0.0F, 1.0F, 0.0F, bloom);
    }

    private static int maxBreathParticleTicks(double len, double t, double speed) {
        double remaining = Math.max(0.75D, len * (1.0D - t));
        return Math.max(3, (int) Math.ceil(remaining / Math.max(0.25D, speed)));
    }

    private static Vec3 perpendicular(Vec3 v) {
        Vec3 axis = Math.abs(v.y) < 0.92D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D);
        return v.cross(axis).normalize();
    }
}
